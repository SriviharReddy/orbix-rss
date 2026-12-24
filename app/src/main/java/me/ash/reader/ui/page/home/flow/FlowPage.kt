package me.ash.reader.ui.page.home.flow

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import me.ash.reader.R
import me.ash.reader.domain.data.PagerData
import me.ash.reader.domain.model.article.ArticleWithFeed
import me.ash.reader.infrastructure.preference.LocalOpenLink
import me.ash.reader.infrastructure.preference.LocalOpenLinkSpecificBrowser
import me.ash.reader.infrastructure.preference.LocalSharedContent
import me.ash.reader.infrastructure.preference.LocalSortUnreadArticles
import me.ash.reader.infrastructure.preference.SortUnreadArticlesPreference
import me.ash.reader.ui.component.base.RYExtensibleVisibility
import me.ash.reader.ui.ext.collectAsStateValue
import me.ash.reader.ui.ext.openURL
import me.ash.reader.ui.page.adaptive.ArticleListReaderViewModel
import me.ash.reader.ui.page.adaptive.FlowScrollPosition
import me.ash.reader.ui.page.home.feeds.subscribe.SubscribeViewModel
import me.ash.reader.ui.page.nav3.key.Route

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalSharedTransitionApi::class,
)
@Composable
fun FlowPage(
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    isTwoPane: Boolean,
    viewModel: ArticleListReaderViewModel,
    subscribeViewModel: SubscribeViewModel,
    onNavigateUp: () -> Unit,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToAccounts: () -> Unit = {},
    onOpenInBrowser: (Route.WebBrowser) -> Unit = {},
    onOpenDrawer: () -> Unit = {},
    selectedArticleId: String? = null,
    navigateToArticle: (String, Int, Boolean) -> Unit,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val sharedContent = LocalSharedContent.current
    val context = LocalContext.current
    val density = LocalDensity.current

    val openLink = LocalOpenLink.current
    val openLinkSpecificBrowser = LocalOpenLinkSpecificBrowser.current
    val sortPreference = LocalSortUnreadArticles.current

    val flowUiState = viewModel.flowUiState.collectAsStateValue() ?: return
    val pagerData: PagerData = flowUiState.pagerData
    val filterUiState = pagerData.filterState

    val groupWithFeedList = viewModel.groupWithFeedsListFlow.collectAsStateValue()
    val groups = remember(groupWithFeedList) { groupWithFeedList.map { it.group } }
    val hasFeeds = remember(groupWithFeedList) { groupWithFeedList.any { it.feeds.isNotEmpty() } }
    val isSyncing = viewModel.isSyncingFlow.collectAsStateValue()

    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    var markAsRead by remember { mutableStateOf(false) }
    var onSearch by rememberSaveable { mutableStateOf(false) }

    val pageListStates = remember { mutableMapOf<Int, LazyListState>() }

    // Collapsing top bar offset (collapses M3 TopBar while keeping CategoryTabs pinned)
    val topBarHeightPx = with(density) { 54.dp.toPx() }
    var topBarOffsetPx by remember { mutableFloatStateOf(0f) }

    val nestedScrollConnection = remember(topBarHeightPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (onSearch || markAsRead) {
                    topBarOffsetPx = 0f
                    return Offset.Zero
                }
                val delta = available.y
                val newOffset = (topBarOffsetPx + delta).coerceIn(-topBarHeightPx, 0f)
                val consumed = newOffset - topBarOffsetPx
                topBarOffsetPx = newOffset
                return Offset(0f, consumed)
            }
        }
    }

    LaunchedEffect(filterUiState.group?.id, filterUiState.feed?.id, filterUiState.filter.index) {
        topBarOffsetPx = 0f
    }

    LaunchedEffect(onSearch) {
        if (!onSearch) {
            keyboardController?.hide()
            viewModel.inputSearchContent(null)
        }
    }

    val sortByEarliest =
        filterUiState.filter.isUnread() &&
            sortPreference == SortUnreadArticlesPreference.Earliest

    val onToggleStarred: (ArticleWithFeed) -> Unit = remember {
        { article ->
            viewModel.updateStarredStatus(
                articleId = article.article.id,
                isStarred = !article.article.isStarred,
            )
        }
    }

    val onToggleRead: (ArticleWithFeed) -> Unit = remember {
        { articleWithFeed -> viewModel.diffMapHolder.updateDiff(articleWithFeed) }
    }

    val onMarkAboveAsRead: (ArticleWithFeed) -> Unit = remember(sortByEarliest) {
        {
            viewModel.markAsReadFromListByDate(
                date = it.article.date,
                isBefore = sortByEarliest,
            )
        }
    }

    val onMarkBelowAsRead: (ArticleWithFeed) -> Unit = remember(sortByEarliest) {
        {
            viewModel.markAsReadFromListByDate(
                date = it.article.date,
                isBefore = !sortByEarliest,
            )
        }
    }

    val onShare: (ArticleWithFeed) -> Unit = remember {
        { articleWithFeed ->
            with(articleWithFeed.article) { sharedContent.share(context, title, link) }
        }
    }

    val selectedTabIndex = remember(groups, filterUiState.group?.id, filterUiState.feed?.id) {
        if (filterUiState.feed != null || filterUiState.group == null) {
            0
        } else {
            val idx = groups.indexOfFirst { it.id == filterUiState.group.id }
            if (idx >= 0) idx + 1 else 0
        }
    }

    val pagerState = rememberPagerState(
        initialPage = selectedTabIndex,
        pageCount = { groups.size + 1 },
    )

    val latestFilterState by rememberUpdatedState(filterUiState)
    val latestGroups by rememberUpdatedState(groups)

    // Sync pager -> filter when the user swipes horizontally between categories.
    // Because each category page has its own cached pager flow, content is already loaded during the drag;
    // syncing on settledPage commits the filter for ReadingPage / sync / mark-as-read with zero flicker.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect {
                topBarOffsetPx = 0f
            }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settledPage ->
                val currentFilter = latestFilterState
                if (currentFilter.feed != null) return@collect
                val targetGroup = if (settledPage == 0) null else latestGroups.getOrNull(settledPage - 1)
                if (settledPage != 0 && targetGroup == null) return@collect
                if (currentFilter.group?.id != targetGroup?.id) {
                    viewModel.changeFilter(currentFilter.copy(group = targetGroup, feed = null))
                }
            }
    }

    // Sync filter -> pager when the user selects a tab or drawer category
    LaunchedEffect(selectedTabIndex, groups.size) {
        if (selectedTabIndex in 0..groups.size &&
            pagerState.currentPage != selectedTabIndex &&
            !pagerState.isScrollInProgress
        ) {
            pagerState.animateScrollToPage(selectedTabIndex)
        }
    }

    val pullToRefreshState = rememberPullToRefreshState()
    val useCategoryPaging = filterUiState.feed == null && filterUiState.searchContent.isNullOrBlank()
    val activeAccountId = viewModel.accountFlow.collectAsStateValue()?.id

    val onArticleClick: (ArticleWithFeed, Int) -> Unit = remember(openLink, openLinkSpecificBrowser) {
        { articleWithFeed, index ->
            if (articleWithFeed.feed.isBrowser) {
                viewModel.diffMapHolder.updateDiff(
                    articleWithFeed,
                    isUnread = false,
                )
                context.openURL(
                    articleWithFeed.article.link,
                    openLink,
                    openLinkSpecificBrowser,
                )
            } else {
                navigateToArticle(articleWithFeed.article.id, index, false)
            }
        }
    }

    val onArticleLongClick: (ArticleWithFeed, Int) -> Unit = remember(onOpenInBrowser) {
        { articleWithFeed, index ->
            viewModel.diffMapHolder.updateDiff(
                articleWithFeed,
                isUnread = false,
            )
            onOpenInBrowser(
                Route.WebBrowser(
                    url = articleWithFeed.article.link,
                    title = articleWithFeed.article.title,
                    articleId = articleWithFeed.article.id,
                    listIndex = index,
                    feedName = articleWithFeed.feed.name,
                    feedIcon = articleWithFeed.feed.icon,
                    author = articleWithFeed.article.author,
                    publishedMillis = articleWithFeed.article.date.time,
                    isStarred = articleWithFeed.article.isStarred,
                )
            )
        }
    }

    val onAddFeedAction: () -> Unit = remember(subscribeViewModel) {
        { subscribeViewModel.showDrawer() }
    }
    val onRefreshAction: () -> Unit = remember(viewModel) {
        { viewModel.sync() }
    }
    val onLoadSampleFeedsAction: () -> Unit = remember(subscribeViewModel) {
        { subscribeViewModel.loadSampleFeeds() }
    }

    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background),
    ) {
            // Seamless Material 3 status bar surface matching the top bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colorScheme.surfaceContainerLow)
                    .zIndex(4f),
            ) {
                Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
            }

            // Collapsing M3 header + pinned pill category strip + feed content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .nestedScroll(nestedScrollConnection),
            ) {
                // Feed body — constant padding avoids relayout/recomposition of the list on every scroll pixel
                val topBarHeightDp = 54.dp
                PullToRefreshBox(
                    state = pullToRefreshState,
                    isRefreshing = isSyncing,
                    onRefresh = { viewModel.sync() },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 46.dp),
                    indicator = {
                        PullToRefreshDefaults.Indicator(
                            state = pullToRefreshState,
                            isRefreshing = isSyncing,
                            containerColor = colorScheme.surfaceContainerHigh,
                            color = colorScheme.primary,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .graphicsLayer {
                                    translationY = topBarHeightPx + topBarOffsetPx
                                },
                        )
                    },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = if (onSearch || markAsRead) topBarHeightDp else 0.dp),
                    ) {
                        RYExtensibleVisibility(modifier = Modifier.zIndex(1f), visible = onSearch) {
                            BackHandler(onSearch) { onSearch = false }
                            SearchBar(
                                value = filterUiState.searchContent ?: "",
                                placeholder = when {
                                    filterUiState.group != null -> stringResource(
                                        R.string.search_for_in,
                                        filterUiState.filter.toName(),
                                        filterUiState.group.name,
                                    )
                                    filterUiState.feed != null -> stringResource(
                                        R.string.search_for_in,
                                        filterUiState.filter.toName(),
                                        filterUiState.feed.name,
                                    )
                                    else -> stringResource(
                                        R.string.search_for,
                                        filterUiState.filter.toName(),
                                    )
                                },
                                focusRequester = focusRequester,
                                onValueChange = { viewModel.inputSearchContent(it) },
                                onClose = {
                                    onSearch = false
                                    viewModel.inputSearchContent(null)
                                },
                            )
                        }

                        RYExtensibleVisibility(visible = markAsRead) {
                            BackHandler(markAsRead) { markAsRead = false }
                            MarkAsReadBar {
                                markAsRead = false
                                viewModel.updateReadStatus(
                                    groupId = filterUiState.group?.id,
                                    feedId = filterUiState.feed?.id,
                                    articleId = null,
                                    conditions = it,
                                    isUnread = false,
                                )
                            }
                        }

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            beyondViewportPageCount = 1,
                            userScrollEnabled = groups.isNotEmpty() && !onSearch && filterUiState.feed == null,
                            key = { page ->
                                if (page == 0) "__all__" else groups.getOrNull(page - 1)?.id ?: "__page_$page"
                            },
                        ) { page ->
                            val pageGroupId = if (page == 0) null else groups.getOrNull(page - 1)?.id
                            val pageKey = pageGroupId ?: "__all__"
                            val pageFlow = remember(
                                useCategoryPaging,
                                pageGroupId,
                                activeAccountId,
                                filterUiState.filter.index,
                                sortPreference.value,
                                if (useCategoryPaging) null else pagerData.pager,
                            ) {
                                if (useCategoryPaging) {
                                    viewModel.categoryPagerFlow(pageGroupId, filterUiState)
                                } else {
                                    pagerData.pager
                                }
                            }
                            val scrollStoreKey = if (useCategoryPaging) {
                                "${activeAccountId}_${filterUiState.filter.index}_${sortPreference.value}_$pageKey"
                            } else {
                                "active_${activeAccountId}_${filterUiState.feed?.id}_${filterUiState.searchContent}"
                            }
                            CategoryPagerPage(
                                page = page,
                                scrollStoreKey = scrollStoreKey,
                                pageFlow = pageFlow,
                                diffMap = viewModel.diffMapHolder.diffMap,
                                getSavedScrollPosition = viewModel::getFlowScrollPosition,
                                onSaveScrollPosition = viewModel::saveFlowScrollPosition,
                                pageListStates = pageListStates,
                                singleColumn = isTwoPane,
                                selectedArticleId = if (isTwoPane) selectedArticleId else null,
                                topContentPadding = if (onSearch || markAsRead) 0.dp else topBarHeightDp,
                                hasFeeds = hasFeeds,
                                isStarredFilter = filterUiState.filter.isStarred(),
                                onAddFeed = onAddFeedAction,
                                onRefresh = onRefreshAction,
                                onLoadSampleFeeds = onLoadSampleFeedsAction,
                                onClick = onArticleClick,
                                onLongClick = onArticleLongClick,
                                onToggleStarred = onToggleStarred,
                                onToggleRead = onToggleRead,
                                onMarkAboveAsRead = onMarkAboveAsRead,
                                onMarkBelowAsRead = onMarkBelowAsRead,
                                onShare = onShare,
                            )
                        }
                    }
                }

                // Overlaid collapsing teal toolbar + pinned category tabs
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(0, topBarOffsetPx.roundToInt()) }
                        .zIndex(3f),
                ) {
                    OrbixTopBar(
                        appName = stringResource(R.string.read_you),
                        currentFilter = filterUiState.filter,
                        sortOldestFirst = sortPreference == SortUnreadArticlesPreference.Earliest,
                        isSearchActive = onSearch,
                        isMarkAsReadActive = markAsRead,
                        onOpenDrawer = onOpenDrawer,
                        onSelectFilter = { filter ->
                            val currentPageKey =
                                if (pagerState.currentPage == 0) "__all__"
                                else groups.getOrNull(pagerState.currentPage - 1)?.id ?: "__all__"
                            val targetKey = if (filterUiState.feed == null && filterUiState.searchContent.isNullOrBlank()) {
                                "${activeAccountId}_${filter.index}_${sortPreference.value}_$currentPageKey"
                            } else {
                                "active_${activeAccountId}_${filterUiState.feed?.id}_${filterUiState.searchContent}"
                            }
                            viewModel.clearFlowScrollPosition(targetKey)
                            viewModel.changeFilter(filterUiState.copy(filter = filter))
                            scope.launch { pageListStates[pagerState.currentPage]?.scrollToItem(0) }
                        },
                        onToggleSearch = {
                            if (onSearch) {
                                onSearch = false
                            } else {
                                topBarOffsetPx = 0f
                                onSearch = true
                                markAsRead = false
                                scope.launch {
                                    delay(100)
                                    focusRequester.requestFocus()
                                }
                            }
                        },
                        onToggleMarkAllRead = {
                            topBarOffsetPx = 0f
                            markAsRead = !markAsRead
                            onSearch = false
                        },
                        onRefresh = { viewModel.sync() },
                        onToggleSortOrder = {
                            val next = if (sortPreference == SortUnreadArticlesPreference.Earliest) {
                                SortUnreadArticlesPreference.Latest
                            } else {
                                SortUnreadArticlesPreference.Earliest
                            }
                            next.put(context, scope)
                            viewModel.refreshFilterAfterSortChange()
                        },
                        onOpenManageFeeds = onNavigateUp,
                        onLoadSampleFeeds = { subscribeViewModel.loadSampleFeeds() },
                        onOpenSettings = onNavigateToSettings,
                        onTitleClick = {
                            scope.launch {
                                val activeList = pageListStates[pagerState.currentPage]
                                if (activeList != null && activeList.firstVisibleItemIndex != 0) {
                                    activeList.animateScrollToItem(0)
                                }
                            }
                        },
                    )
                    SyncedOrbixCategoryTabs(
                        pagerState = pagerState,
                        groups = groups,
                        isSingleFeedFilter = filterUiState.feed != null,
                        onSelectGroup = { group ->
                            val targetPage = if (group == null) 0 else {
                                val idx = groups.indexOfFirst { it.id == group.id }
                                if (idx >= 0) idx + 1 else 0
                            }
                            val targetPageKey = group?.id ?: "__all__"
                            val targetKey = "${activeAccountId}_${filterUiState.filter.index}_${sortPreference.value}_$targetPageKey"
                            viewModel.clearFlowScrollPosition(targetKey)
                            viewModel.changeFilter(
                                filterUiState.copy(group = group, feed = null)
                            )
                            scope.launch { pageListStates[targetPage]?.scrollToItem(0) }
                        },
                    )
                }
            }
        }
}

@Composable
private fun SyncedOrbixCategoryTabs(
    pagerState: androidx.compose.foundation.pager.PagerState,
    groups: List<me.ash.reader.domain.model.group.Group>,
    isSingleFeedFilter: Boolean,
    onSelectGroup: (me.ash.reader.domain.model.group.Group?) -> Unit,
) {
    val currentPage = pagerState.currentPage
    val selectedGroupId = if (isSingleFeedFilter || currentPage == 0) {
        null
    } else {
        groups.getOrNull(currentPage - 1)?.id
    }
    OrbixCategoryTabs(
        groups = groups,
        selectedGroupId = selectedGroupId,
        onSelectGroup = onSelectGroup,
    )
}

@Composable
private fun CategoryPagerPage(
    page: Int,
    scrollStoreKey: String,
    pageFlow: kotlinx.coroutines.flow.Flow<androidx.paging.PagingData<me.ash.reader.domain.model.article.ArticleFlowItem>>,
    diffMap: Map<String, me.ash.reader.domain.data.Diff>,
    getSavedScrollPosition: (String) -> FlowScrollPosition?,
    onSaveScrollPosition: (String, FlowScrollPosition) -> Unit,
    pageListStates: MutableMap<Int, LazyListState>,
    singleColumn: Boolean,
    selectedArticleId: String?,
    topContentPadding: androidx.compose.ui.unit.Dp,
    hasFeeds: Boolean,
    isStarredFilter: Boolean,
    onAddFeed: () -> Unit,
    onRefresh: () -> Unit,
    onLoadSampleFeeds: () -> Unit,
    onClick: (ArticleWithFeed, Int) -> Unit,
    onLongClick: (ArticleWithFeed, Int) -> Unit,
    onToggleStarred: (ArticleWithFeed) -> Unit,
    onToggleRead: (ArticleWithFeed) -> Unit,
    onMarkAboveAsRead: (ArticleWithFeed) -> Unit,
    onMarkBelowAsRead: (ArticleWithFeed) -> Unit,
    onShare: (ArticleWithFeed) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pagePagingItems = pageFlow.collectAsLazyPagingItems()
    val pageSnapshot = pagePagingItems.itemSnapshotList
    val pageIndexedArticles = remember(pageSnapshot) {
        collectIndexedArticles(
            itemCount = pageSnapshot.size,
            peek = { idx -> pageSnapshot[idx] },
        )
    }
    val pageMagazineRows = remember(pageIndexedArticles, singleColumn) {
        buildMagazineRows(pageIndexedArticles, singleColumn = singleColumn)
    }
    val initialScrollPosition = remember(scrollStoreKey) {
        getSavedScrollPosition(scrollStoreKey)
    }
    val pageListState = remember(scrollStoreKey) {
        LazyListState(
            firstVisibleItemIndex = initialScrollPosition?.firstVisibleItemIndex ?: 0,
            firstVisibleItemScrollOffset = initialScrollPosition?.firstVisibleItemScrollOffset ?: 0,
        )
    }
    val latestRows by rememberUpdatedState(pageMagazineRows)
    var hasRestoredAnchor by remember(scrollStoreKey) { mutableStateOf(false) }

    LaunchedEffect(scrollStoreKey, pageMagazineRows.isNotEmpty()) {
        if (hasRestoredAnchor || pageMagazineRows.isEmpty()) return@LaunchedEffect
        val target = resolveFlowScrollTarget(
            saved = initialScrollPosition,
            rows = pageMagazineRows,
            headerItemCount = FLOW_TOP_GUTTER_ITEM_COUNT,
        )
        if (target != null) {
            pageListState.scrollToItem(target.first, target.second)
        }
        hasRestoredAnchor = true
    }

    DisposableEffect(page, scrollStoreKey, pageListState) {
        pageListStates[page] = pageListState
        onDispose {
            if (latestRows.isNotEmpty()) {
                onSaveScrollPosition(
                    scrollStoreKey,
                    captureFlowScrollPosition(
                        firstVisibleItemIndex = pageListState.firstVisibleItemIndex,
                        firstVisibleItemScrollOffset = pageListState.firstVisibleItemScrollOffset,
                        rows = latestRows,
                        headerItemCount = FLOW_TOP_GUTTER_ITEM_COUNT,
                    ),
                )
            }
            if (pageListStates[page] === pageListState) {
                pageListStates.remove(page)
            }
        }
    }

    val isInitialLoading = pagePagingItems.loadState.refresh is LoadState.Loading
    var settledEmpty by remember(scrollStoreKey) { mutableStateOf(false) }
    LaunchedEffect(scrollStoreKey, pageIndexedArticles.isEmpty(), isInitialLoading) {
        if (pageIndexedArticles.isEmpty() && !isInitialLoading) {
            delay(150L)
            settledEmpty = true
        } else {
            settledEmpty = false
        }
    }
    when {
        pageIndexedArticles.isEmpty() && isInitialLoading -> {
            OrbixMagazineSkeleton()
        }
        pageIndexedArticles.isEmpty() && !settledEmpty -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colorScheme.background),
            )
        }
        pageIndexedArticles.isEmpty() -> {
            OrbixEmptyState(
                hasFeeds = hasFeeds,
                isStarredFilter = isStarredFilter,
                onAddFeed = onAddFeed,
                onRefresh = onRefresh,
                onLoadSampleFeeds = onLoadSampleFeeds,
            )
        }
        else -> {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colorScheme.background),
                state = pageListState,
                contentPadding = PaddingValues(top = topContentPadding),
            ) {
                item(key = "top_gutter") {
                    Spacer(modifier = Modifier.height(8.dp))
                }

                orbixMagazineList(
                    rows = pageMagazineRows,
                    diffMap = diffMap,
                    selectedArticleId = selectedArticleId,
                    onTriggerLoad = { pagingIndex ->
                        if (pagingIndex in 0 until pagePagingItems.itemCount) {
                            pagePagingItems[pagingIndex]
                        }
                    },
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onToggleStarred = onToggleStarred,
                    onToggleRead = onToggleRead,
                    onMarkAboveAsRead = onMarkAboveAsRead,
                    onMarkBelowAsRead = onMarkBelowAsRead,
                    onShare = onShare,
                )

                item(key = "bottom_gutter") {
                    Spacer(modifier = Modifier.height(24.dp))
                    Spacer(
                        modifier = Modifier.windowInsetsBottomHeight(
                            WindowInsets.navigationBars
                        )
                    )
                }
            }
        }
    }
}

private const val FLOW_TOP_GUTTER_ITEM_COUNT = 1

internal fun captureFlowScrollPosition(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
    rows: List<MagazineRow>,
    headerItemCount: Int = FLOW_TOP_GUTTER_ITEM_COUNT,
): FlowScrollPosition {
    val anchorArticleId = rows.getOrNull(firstVisibleItemIndex - headerItemCount)?.primaryArticleId()
    return FlowScrollPosition(
        firstVisibleItemIndex = firstVisibleItemIndex,
        firstVisibleItemScrollOffset = firstVisibleItemScrollOffset,
        anchorArticleId = anchorArticleId,
    )
}

internal fun resolveFlowScrollTarget(
    saved: FlowScrollPosition?,
    rows: List<MagazineRow>,
    headerItemCount: Int = FLOW_TOP_GUTTER_ITEM_COUNT,
): Pair<Int, Int>? {
    val anchorId = saved?.anchorArticleId ?: return null
    val expectedRow = rows.getOrNull(saved.firstVisibleItemIndex - headerItemCount)
    if (expectedRow != null && expectedRow.containsArticle(anchorId)) {
        return null
    }
    val matchedRowIndex = rows.indexOfFirst { it.containsArticle(anchorId) }
    if (matchedRowIndex < 0) return null
    return (matchedRowIndex + headerItemCount) to saved.firstVisibleItemScrollOffset
}
