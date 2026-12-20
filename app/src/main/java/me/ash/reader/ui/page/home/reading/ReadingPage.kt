package me.ash.reader.ui.page.home.reading

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlinx.coroutines.launch
import me.ash.reader.R
import me.ash.reader.infrastructure.android.TextToSpeechManager
import me.ash.reader.infrastructure.preference.LocalPullToSwitchArticle
import me.ash.reader.infrastructure.preference.LocalReadingTextLineHeight
import me.ash.reader.infrastructure.preference.LocalSharedContent
import me.ash.reader.ui.ext.collectAsStateValue
import me.ash.reader.ui.ext.showToast
import me.ash.reader.ui.page.adaptive.ArticleListReaderViewModel
import me.ash.reader.ui.page.adaptive.NavigationAction
import me.ash.reader.ui.page.adaptive.ReaderState

private const val UPWARD = 1
private const val DOWNWARD = -1

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterialApi::class)
@Composable
fun ReadingPage(
    viewModel: ArticleListReaderViewModel,
    navigationAction: NavigationAction,
    isTwoPane: Boolean = false,
    onLoadArticle: (String, Int) -> Unit,
    onNavAction: (NavigationAction) -> Unit,
    onNavigateToStylePage: () -> Unit,
) {
    val context = LocalContext.current
    val sharedContent = LocalSharedContent.current
    val isPullToSwitchArticleEnabled = LocalPullToSwitchArticle.current.value
    val readingUiState = viewModel.readingUiState.collectAsStateValue()
    val readerState = viewModel.readerStateStateFlow.collectAsStateValue()
    val ttsState = viewModel.textToSpeechManager.stateFlow.collectAsStateValue()

    var showFullScreenImageViewer by remember { mutableStateOf(false) }
    var currentImageData by remember { mutableStateOf(ImageData()) }
    var showTopBarSolid by remember { mutableStateOf(false) }
    var bringToTop by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.fullContentFallbackFlow.collect {
            context.showToast("Couldn't load full article — showing RSS preview")
        }
    }

    val onShareArticle: () -> Unit = {
        sharedContent.share(context, readerState.title, readerState.link)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        content = { paddings ->
            Box(modifier = Modifier.fillMaxSize()) {
                val isNextArticleAvailable = readerState.nextArticle != null
                val isPreviousArticleAvailable = readerState.previousArticle != null

                if (readerState.articleId != null) {
                    AnimatedContent(
                        targetState = readerState,
                        transitionSpec = {
                            val direction = when {
                                initialState.nextArticle?.articleId == targetState.articleId -> UPWARD
                                initialState.previousArticle?.articleId == targetState.articleId -> DOWNWARD
                                initialState.articleId == targetState.articleId -> {
                                    when (targetState.content) {
                                        is ReaderState.Description -> DOWNWARD
                                        else -> UPWARD
                                    }
                                }
                                else -> UPWARD
                            }
                            val exit = 100
                            val enter = exit * 2
                            (slideInVertically(
                                initialOffsetY = { (it * 0.2f * direction).toInt() },
                                animationSpec = spring(
                                    dampingRatio = .9f,
                                    stiffness = Spring.StiffnessLow,
                                    visibilityThreshold = IntOffset.VisibilityThreshold,
                                ),
                            ) + fadeIn(
                                tween(
                                    delayMillis = exit,
                                    durationMillis = enter,
                                    easing = LinearOutSlowInEasing,
                                )
                            )) togetherWith (slideOutVertically(
                                targetOffsetY = { (it * -0.2f * direction).toInt() },
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessLow,
                                    visibilityThreshold = IntOffset.VisibilityThreshold,
                                ),
                            ) + fadeOut(
                                tween(durationMillis = exit, easing = FastOutLinearInEasing)
                            ))
                        },
                        label = "articleTransition",
                    ) {
                        remember { it }.run {
                            val state = rememberPullToLoadState(
                                key = content,
                                onLoadNext = if (isNextArticleAvailable) {
                                    {
                                        val (id, index) = readerState.nextArticle
                                        onLoadArticle(id, index)
                                    }
                                } else null,
                                onLoadPrevious = if (isPreviousArticleAvailable) {
                                    {
                                        val (id, index) = readerState.previousArticle
                                        onLoadArticle(id, index)
                                    }
                                } else null,
                            )

                            val listState = rememberSaveable(
                                inputs = arrayOf(content),
                                saver = LazyListState.Saver,
                            ) {
                                LazyListState()
                            }

                            val scrollState = rememberScrollState()
                            val scope = rememberCoroutineScope()

                            LaunchedEffect(bringToTop) {
                                if (bringToTop) {
                                    scope.launch {
                                        if (scrollState.value != 0) {
                                            scrollState.animateScrollTo(0)
                                        } else if (listState.firstVisibleItemIndex != 0) {
                                            listState.animateScrollToItem(0)
                                        }
                                    }.invokeOnCompletion { bringToTop = false }
                                }
                            }

                            LaunchedEffect(scrollState, listState) {
                                snapshotFlow {
                                    scrollState.value >= 380 ||
                                        listState.firstVisibleItemIndex > 0 ||
                                        listState.firstVisibleItemScrollOffset >= 380
                                }.collect { solid ->
                                    if (showTopBarSolid != solid) {
                                        showTopBarSolid = solid
                                    }
                                }
                            }

                            CompositionLocalProvider(
                                LocalTextStyle provides LocalTextStyle.current.run {
                                    merge(
                                        lineHeight = if (lineHeight.isSpecified) {
                                            (lineHeight.value * LocalReadingTextLineHeight.current).sp
                                        } else {
                                            TextUnit.Unspecified
                                        }
                                    )
                                }
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val isFullContent =
                                        readerState.content is ReaderState.FullContent ||
                                            readerState.content is ReaderState.Error

                                    Content(
                                        modifier = Modifier.pullToLoad(
                                            state = state,
                                            onScroll = { _ -> },
                                            enabled = isPullToSwitchArticleEnabled,
                                        ),
                                        contentPadding = paddings,
                                        content = content.text ?: "",
                                        feedName = feedName,
                                        feedIconUrl = feedIcon,
                                        imgUrl = imgUrl,
                                        title = title.toString(),
                                        author = author,
                                        link = link,
                                        publishedDate = publishedDate,
                                        isLoading = content is ReaderState.Loading,
                                        isFullContent = isFullContent,
                                        isUnread = readingUiState.isUnread,
                                        similarArticles = similarArticles,
                                        scrollState = scrollState,
                                        listState = listState,
                                        onImageClick = { imgUrl, altText ->
                                            currentImageData = ImageData(imgUrl, altText)
                                            showFullScreenImageViewer = true
                                        },
                                        onShare = onShareArticle,
                                        onToggleReadability = {
                                            if (isFullContent) viewModel.renderDescriptionContent()
                                            else viewModel.renderFullContent()
                                        },
                                        onToggleUnread = {
                                            viewModel.updateReadStatus(!readingUiState.isUnread)
                                        },
                                        onOpenSimilar = { similar ->
                                            onLoadArticle(similar.article.id, 0)
                                        },
                                    )
                                    PullToLoadIndicator(
                                        state = state,
                                        canLoadPrevious = isPreviousArticleAvailable,
                                        canLoadNext = isNextArticleAvailable,
                                    )
                                }
                            }
                        }
                    }

                    // Translucent overlay top bar -> turns solid tonal surface on scroll
                    Box(modifier = Modifier.fillMaxWidth().zIndex(2f)) {
                        OrbixReadingTopBar(
                            isScrolled = showTopBarSolid,
                            hasHeroImage = !readerState.imgUrl.isNullOrBlank(),
                            isStarred = readingUiState.isStarred,
                            ttsState = ttsState,
                            navigationAction = navigationAction,
                            onBack = { onNavAction(navigationAction) },
                            onStyleClick = onNavigateToStylePage,
                            onToggleStarred = {
                                viewModel.updateStarredStatus(!readingUiState.isStarred)
                            },
                            onTtsClick = {
                                when (ttsState) {
                                    TextToSpeechManager.State.Error -> {
                                        context.showToast("TextToSpeech initialization failed")
                                    }
                                    TextToSpeechManager.State.Idle -> {
                                        viewModel.textToSpeechManager.readHtml(
                                            readerState.content.text ?: ""
                                        )
                                    }
                                    is TextToSpeechManager.State.Reading -> {
                                        viewModel.textToSpeechManager.stop()
                                    }
                                    TextToSpeechManager.State.Preparing -> Unit
                                }
                            },
                        )
                    }
                } else if (isTwoPane) {
                    OrbixEmptyReadingPane()
                }
            }
        },
    )

    if (showFullScreenImageViewer) {
        ReaderImageViewer(
            imageData = currentImageData,
            onDownloadImage = {
                viewModel.downloadImage(
                    it,
                    onSuccess = { context.showToast(context.getString(R.string.image_saved)) },
                    onFailure = { th -> throw th },
                )
            },
            onDismissRequest = { showFullScreenImageViewer = false },
        )
    }
}
