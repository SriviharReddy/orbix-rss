package me.ash.reader.ui.page.home.reading

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import java.util.Date
import me.ash.reader.domain.model.article.ArticleWithFeed
import me.ash.reader.infrastructure.preference.LocalReadingRenderer
import me.ash.reader.infrastructure.preference.LocalReadingSubheadUpperCase
import me.ash.reader.infrastructure.preference.ReadingRendererPreference
import me.ash.reader.ui.component.reader.LocalTextContentWidth
import me.ash.reader.ui.component.reader.Reader
import me.ash.reader.ui.component.scrollbar.drawVerticalScrollIndicator
import me.ash.reader.ui.component.webview.RYWebView
import me.ash.reader.ui.ext.extractDomain

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Content(
    modifier: Modifier = Modifier,
    content: String,
    feedName: String,
    feedIconUrl: String? = null,
    imgUrl: String? = null,
    title: String,
    author: String? = null,
    link: String? = null,
    publishedDate: Date,
    scrollState: ScrollState,
    listState: LazyListState,
    isLoading: Boolean,
    isFullContent: Boolean = false,
    isUnread: Boolean = false,
    similarArticles: List<ArticleWithFeed> = emptyList(),
    contentPadding: PaddingValues = PaddingValues(),
    onImageClick: ((imgUrl: String, altText: String) -> Unit)? = null,
    onShare: () -> Unit = {},
    onToggleReadability: () -> Unit = {},
    onToggleUnread: () -> Unit = {},
    onOpenSimilar: (ArticleWithFeed) -> Unit = {},
) {
    val context = LocalContext.current
    val subheadUpperCase = LocalReadingSubheadUpperCase.current
    val renderer = LocalReadingRenderer.current

    val textContentWidth = LocalTextContentWidth.current
    val maxWidthModifier = Modifier.widthIn(max = textContentWidth).fillMaxWidth()
    val uriHandler = LocalUriHandler.current

    val openWebsite: () -> Unit = {
        link?.let { runCatching { uriHandler.openUri(it) } }
    }

    val colorScheme = MaterialTheme.colorScheme

    if (isLoading) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            LoadingIndicator(
                modifier = Modifier.size(56.dp),
                color = colorScheme.primary,
            )
        }
    } else {
        when (renderer) {
            ReadingRendererPreference.WebView -> {
                Column(
                    modifier = modifier
                        .fillMaxSize()
                        .background(colorScheme.surfaceContainer)
                        .drawVerticalScrollIndicator(scrollState)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PalabreHeroHeader(
                            imgUrl = imgUrl,
                            feedName = feedName,
                            feedIconUrl = feedIconUrl,
                            author = author,
                            maxContentWidth = textContentWidth,
                            onShare = onShare,
                        )
                        Column(
                            modifier = Modifier
                                .then(maxWidthModifier)
                                .background(colorScheme.surfaceContainer),
                        ) {
                            PalabreArticleHeadline(
                                title = title,
                                publishedDate = publishedDate,
                                onClick = openWebsite,
                            )
                            MaterialTheme(
                                colorScheme = colorScheme.copy(
                                    surface = colorScheme.surfaceContainer,
                                    background = colorScheme.surfaceContainer,
                                    onSurface = colorScheme.onSurface,
                                    onSurfaceVariant = lerp(colorScheme.onSurface, colorScheme.onSurfaceVariant, 0.22f),
                                )
                            ) {
                                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                    RYWebView(
                                        modifier = Modifier.fillMaxWidth(),
                                        content = content,
                                        refererDomain = link.extractDomain(),
                                        maxContentWidthDp = maxWidth.value,
                                        onImageClick = onImageClick,
                                    )
                                }
                            }
                        }
                        PalabreArticleFooter(
                            isFullContent = isFullContent,
                            isUnread = isUnread,
                            similarArticles = similarArticles,
                            maxContentWidth = textContentWidth,
                            onVisitWebsite = openWebsite,
                            onToggleReadability = onToggleReadability,
                            onToggleUnread = onToggleUnread,
                            onShare = onShare,
                            onOpenSimilar = onOpenSimilar,
                        )
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (similarArticles.isNotEmpty()) colorScheme.surfaceContainerLowest
                                    else colorScheme.surfaceContainer
                                )
                                .windowInsetsBottomHeight(WindowInsets.navigationBars)
                        )
                    }
                }
            }

            ReadingRendererPreference.NativeComponent -> {
                MaterialTheme(
                    colorScheme = colorScheme.copy(
                        surface = colorScheme.surfaceContainer,
                        background = colorScheme.surfaceContainer,
                        onSurface = colorScheme.onSurface,
                        onSurfaceVariant = lerp(colorScheme.onSurface, colorScheme.onSurfaceVariant, 0.22f),
                    )
                ) {
                    SelectionContainer {
                        LazyColumn(
                            modifier = modifier
                                .fillMaxSize()
                                .background(colorScheme.surfaceContainer)
                                .drawVerticalScrollIndicator(listState),
                            state = listState,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            item(key = "hero") {
                                PalabreHeroHeader(
                                    imgUrl = imgUrl,
                                    feedName = feedName,
                                    feedIconUrl = feedIconUrl,
                                    author = author,
                                    maxContentWidth = textContentWidth,
                                    onShare = onShare,
                                )
                            }

                            item(key = "headline") {
                                Column(
                                    modifier = Modifier
                                        .then(maxWidthModifier)
                                        .background(colorScheme.surfaceContainer),
                                ) {
                                    PalabreArticleHeadline(
                                        title = title,
                                        publishedDate = publishedDate,
                                        onClick = openWebsite,
                                    )
                                }
                            }

                            Reader(
                                context = context,
                                subheadUpperCase = subheadUpperCase.value,
                                link = link ?: "",
                                content = content,
                                onImageClick = onImageClick,
                                onLinkClick = { uriHandler.openUri(it) },
                            )

                            item(key = "footer") {
                                PalabreArticleFooter(
                                    isFullContent = isFullContent,
                                    isUnread = isUnread,
                                    similarArticles = similarArticles,
                                    maxContentWidth = textContentWidth,
                                    onVisitWebsite = openWebsite,
                                    onToggleReadability = onToggleReadability,
                                    onToggleUnread = onToggleUnread,
                                    onShare = onShare,
                                    onOpenSimilar = onOpenSimilar,
                                )
                                Spacer(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (similarArticles.isNotEmpty()) colorScheme.surfaceContainerLowest
                                            else colorScheme.surfaceContainer
                                        )
                                        .windowInsetsBottomHeight(WindowInsets.navigationBars)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
