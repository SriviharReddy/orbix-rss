package me.ash.reader.ui.page.adaptive

import android.os.Parcelable
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.LocalBackgroundTextMeasurementExecutor
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.layout.PaneExpansionAnchor
import androidx.compose.material3.adaptive.layout.PaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.rememberPaneExpansionState
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.ThreePaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.util.concurrent.Executors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.parcelize.Parcelize
import me.ash.reader.ui.component.reader.ExpandedContentWidth
import me.ash.reader.ui.component.reader.LocalTextContentWidth
import me.ash.reader.ui.component.reader.MediumContentWidth
import me.ash.reader.ui.ext.collectAsStateValue
import me.ash.reader.ui.page.home.feeds.subscribe.SubscribeDialog
import me.ash.reader.ui.page.home.feeds.subscribe.SubscribeViewModel
import me.ash.reader.ui.page.home.flow.FlowPage
import me.ash.reader.ui.page.home.flow.OrbixDrawerContent
import me.ash.reader.ui.page.home.reading.ReadingPage
import me.ash.reader.ui.page.nav3.key.Route
import timber.log.Timber

@Parcelize
data class ArticleData(
    val articleId: String,
    val listIndex: Int? = null,
    val openInReaderMode: Boolean = false,
) : Parcelable

@OptIn(ExperimentalMaterial3AdaptiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun ArticleListReaderPage(
    modifier: Modifier = Modifier,
    scaffoldDirective: PaneScaffoldDirective,
    navigator: ThreePaneScaffoldNavigator<ArticleData>,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    viewModel: ArticleListReaderViewModel,
    subscribeViewModel: SubscribeViewModel,
    onBack: () -> Unit,
    onNavigateToStylePage: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToAccounts: () -> Unit = {},
    onOpenInBrowser: (Route.WebBrowser) -> Unit = {},
) {

    val scope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val flowUiState = viewModel.flowUiState.collectAsStateValue()
    val groupWithFeedList = viewModel.groupWithFeedsListFlow.collectAsStateValue()
    val totalCount = remember(groupWithFeedList) {
        groupWithFeedList.sumOf { gwf -> gwf.feeds.sumOf { it.important ?: 0 } }
    }
    val account = viewModel.accountFlow.collectAsStateValue()

    val backBehavior = BackNavigationBehavior.PopUntilScaffoldValueChange

    val hiddenAnchor = remember(scaffoldDirective) { PaneExpansionAnchor.Offset.fromStart(0.dp) }

    val expandedAnchor =
        remember(scaffoldDirective) {
            PaneExpansionAnchor.Offset.fromStart(scaffoldDirective.defaultPanePreferredWidth)
        }

    val paneExpansionState =
        rememberPaneExpansionState(
            initialAnchoredIndex = 1,
            anchors = listOf(hiddenAnchor, expandedAnchor),
            anchoringAnimationSpec =
                spring(dampingRatio = 1f, stiffness = 380f, visibilityThreshold = 1f),
        )

    val isTwoPane =
        navigator.scaffoldValue.run {
            get(ListDetailPaneScaffoldRole.List) == PaneAdaptedValue.Expanded &&
                get(ListDetailPaneScaffoldRole.Detail) == PaneAdaptedValue.Expanded
        }

    val navigationAction =
        if (isTwoPane) {
            val currentAnchor = paneExpansionState.currentAnchor
            if (currentAnchor == null || currentAnchor == expandedAnchor) {
                NavigationAction.HideList
            } else {
                NavigationAction.ExpandList
            }
        } else {
            NavigationAction.Close
        }

    var listAlpha by rememberSaveable { mutableFloatStateOf(1f) }

    LaunchedEffect(isTwoPane) {
        Timber.d("isTwoPane: $isTwoPane")
        if (!isTwoPane) {
            listAlpha = 1f
            paneExpansionState.animateTo(expandedAnchor)
        }
    }

    val contentWidth =
        when (navigationAction) {
            NavigationAction.HideList,
            NavigationAction.Close -> MediumContentWidth
            NavigationAction.ExpandList -> ExpandedContentWidth
        }

    val animatedContentWidth by animateDpAsState(contentWidth)
    val animatedListAlpha by animateFloatAsState(listAlpha)

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = flowUiState != null,
        scrimColor = Color.Black.copy(alpha = 0.56f),
        drawerContent = {
            val filterUiState = flowUiState?.pagerData?.filterState
            if (filterUiState != null) {
                OrbixDrawerContent(
                    accountName = account?.name ?: "Local RSS",
                    currentFilter = filterUiState.filter,
                    selectedGroupId = filterUiState.group?.id,
                    selectedFeedId = filterUiState.feed?.id,
                    groupWithFeedList = groupWithFeedList,
                    totalCount = totalCount,
                    onSelectAllArticles = { filter ->
                        scope.launch { drawerState.close() }
                        viewModel.changeFilter(
                            filterUiState.copy(group = null, feed = null, filter = filter)
                        )
                    },
                    onSelectGroup = { group ->
                        scope.launch { drawerState.close() }
                        viewModel.changeFilter(
                            filterUiState.copy(group = group, feed = null)
                        )
                    },
                    onSelectFeed = { feed ->
                        scope.launch { drawerState.close() }
                        viewModel.changeFilter(
                            filterUiState.copy(group = null, feed = feed)
                        )
                    },
                    onOpenSubscribe = {
                        scope.launch { drawerState.close() }
                        subscribeViewModel.showDrawer()
                    },
                    onOpenManageFeeds = {
                        scope.launch { drawerState.close() }
                        onBack()
                    },
                    onOpenAccounts = {
                        scope.launch { drawerState.close() }
                        onNavigateToAccounts()
                    },
                    onOpenSettings = {
                        scope.launch { drawerState.close() }
                        onNavigateToSettings()
                    },
                )
            }
        },
    ) {
        NavigableListDetailPaneScaffold(
            navigator = navigator,
            modifier = modifier,
            defaultBackBehavior = backBehavior,
            paneExpansionDragHandle = {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(colorScheme.outlineVariant.copy(alpha = 0.5f))
                )
            },
            paneExpansionState = paneExpansionState,
            listPane = {
                if (navigationAction == NavigationAction.ExpandList) {
                    BackHandler {
                        listAlpha = 1f
                        scope.launch { paneExpansionState.animateTo(expandedAnchor) }
                    }
                }
                AnimatedPane(
                    enterTransition = motionDataProvider.calculateEnterTransition(paneRole),
                    exitTransition = motionDataProvider.calculateExitTransition(paneRole),
                ) {
                    val textMeasurementExecutor = remember {
                        Executors.newSingleThreadExecutor()
                    }
                    DisposableEffect(textMeasurementExecutor) {
                        onDispose { textMeasurementExecutor.shutdown() }
                    }
                    CompositionLocalProvider(
                        LocalBackgroundTextMeasurementExecutor provides textMeasurementExecutor
                    ) {
                        Box(modifier = Modifier.alpha(animatedListAlpha)) {
                            FlowPage(
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                viewModel = viewModel,
                                subscribeViewModel = subscribeViewModel,
                                onNavigateUp = onBack,
                                onNavigateToSettings = onNavigateToSettings,
                                onNavigateToAccounts = onNavigateToAccounts,
                                onOpenInBrowser = onOpenInBrowser,
                                onOpenDrawer = { scope.launch { drawerState.open() } },
                                selectedArticleId = navigator.currentDestination?.contentKey?.articleId,
                                isTwoPane = isTwoPane,
                                navigateToArticle = { id, index, openInReaderMode ->
                                    scope.launch {
                                        navigator.navigateTo(
                                            pane = ListDetailPaneScaffoldRole.Detail,
                                            contentKey = ArticleData(
                                                articleId = id,
                                                listIndex = index,
                                                openInReaderMode = openInReaderMode,
                                            ),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            },
            detailPane = {
                AnimatedPane(
                    enterTransition = motionDataProvider.calculateEnterTransition(paneRole),
                    exitTransition = motionDataProvider.calculateExitTransition(paneRole),
                ) {
                    val contentKey = navigator.currentDestination?.contentKey
                    LaunchedEffect(contentKey) {
                        if (contentKey == null) {
                            delay(100L)
                            viewModel.clearReadingData()
                        } else {
                            viewModel.initData(
                                articleId = contentKey.articleId,
                                listIndex = contentKey.listIndex,
                                forceFullContent = contentKey.openInReaderMode,
                            )
                        }
                    }

                    CompositionLocalProvider(LocalTextContentWidth provides animatedContentWidth) {
                        ReadingPage(
                            viewModel = viewModel,
                            navigationAction = navigationAction,
                            isTwoPane = isTwoPane,
                            onLoadArticle = { id, index ->
                                scope.launch {
                                    navigator.navigateTo(
                                        pane = ListDetailPaneScaffoldRole.Detail,
                                        contentKey = ArticleData(articleId = id, listIndex = index),
                                    )
                                }
                            },
                            onNavAction = {
                                when (it) {
                                    NavigationAction.Close -> {
                                        if (navigator.canNavigateBack(backBehavior)) {
                                            scope
                                                .launch { navigator.navigateBack(backBehavior) }
                                                .invokeOnCompletion { viewModel.clearReadingData() }
                                        } else {
                                            onBack()
                                        }
                                    }
                                    NavigationAction.HideList -> {
                                        scope.launch {
                                            listAlpha = 0f
                                            paneExpansionState.animateTo(hiddenAnchor)
                                        }
                                    }
                                    NavigationAction.ExpandList -> {
                                        listAlpha = 1f
                                        scope.launch { paneExpansionState.animateTo(expandedAnchor) }
                                    }
                                }
                            },
                            onNavigateToStylePage = onNavigateToStylePage,
                        )
                    }
                }
            },
        )
    }

    SubscribeDialog(subscribeViewModel = subscribeViewModel)
}
