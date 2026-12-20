package me.ash.reader.ui.page.home.reading

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Chair
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.size.Precision
import coil.size.Scale
import java.util.Date
import me.ash.reader.domain.model.article.ArticleWithFeed
import me.ash.reader.infrastructure.android.TextToSpeechManager
import me.ash.reader.ui.component.base.RYAsyncImage
import me.ash.reader.ui.component.base.SIZE_1000
import me.ash.reader.ui.page.adaptive.NavigationAction
import me.ash.reader.ui.page.home.flow.OrbixHorizontalCard
import me.ash.reader.ui.page.home.flow.SquareFeedIcon
import me.ash.reader.ui.theme.RobotoSlabFontFamily
import me.ash.reader.ui.theme.formatRelativeTime

/**
 * Material 3 overlay reading top bar with translucent circular controls over hero images
 * that smoothly transition to a solid tonal surface bar once scrolled past the hero.
 */
@Composable
fun OrbixReadingTopBar(
    isScrolled: Boolean,
    hasHeroImage: Boolean,
    isStarred: Boolean,
    ttsState: TextToSpeechManager.State,
    navigationAction: NavigationAction = NavigationAction.Close,
    onBack: () -> Unit,
    onStyleClick: () -> Unit,
    onToggleStarred: () -> Unit,
    onTtsClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val isOverlay = !isScrolled && hasHeroImage
    val bgColor by animateColorAsState(
        targetValue = if (isOverlay) Color.Transparent else colorScheme.surfaceContainerLow,
        label = "readingTopBarBg",
    )
    val chipColor by animateColorAsState(
        targetValue = if (isOverlay) Color.Black.copy(alpha = 0.42f) else Color.Transparent,
        label = "readingTopBarChip",
    )
    val iconTint by animateColorAsState(
        targetValue = if (isOverlay) Color.White else colorScheme.onSurface,
        label = "readingTopBarIconTint",
    )
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(bgColor),
    ) {
        if (isOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(statusTop + 88.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.48f),
                                Color.Transparent,
                            )
                        )
                    )
            )
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.height(statusTop))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OverlayCircleAction(
                    containerColor = chipColor,
                    onClick = onBack,
                ) {
                    val navIcon = when (navigationAction) {
                        NavigationAction.Close -> Icons.AutoMirrored.Rounded.ArrowBack
                        NavigationAction.HideList -> Icons.Rounded.OpenInFull
                        NavigationAction.ExpandList -> Icons.Rounded.CloseFullscreen
                    }
                    val navDesc = when (navigationAction) {
                        NavigationAction.Close -> "Back"
                        NavigationAction.HideList -> "Expand article"
                        NavigationAction.ExpandList -> "Show article list"
                    }
                    Icon(
                        imageVector = navIcon,
                        contentDescription = navDesc,
                        tint = iconTint,
                        modifier = Modifier.size(if (navigationAction == NavigationAction.Close) 22.dp else 19.dp),
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                OverlayCircleAction(
                    containerColor = chipColor,
                    onClick = onStyleClick,
                ) {
                    Text(
                        text = "AA",
                        color = iconTint,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = RobotoSlabFontFamily,
                    )
                }

                OverlayCircleAction(
                    containerColor = chipColor,
                    onClick = onToggleStarred,
                ) {
                    Icon(
                        imageVector = if (isStarred) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (isStarred) "Remove bookmark" else "Bookmark",
                        tint = if (isStarred) colorScheme.secondary else iconTint,
                        modifier = Modifier.size(21.dp),
                    )
                }

                val isReading = ttsState is TextToSpeechManager.State.Reading
                OverlayCircleAction(
                    containerColor = chipColor,
                    onClick = onTtsClick,
                ) {
                    Icon(
                        imageVector = if (isReading) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                        contentDescription = "Read aloud",
                        tint = if (isReading) colorScheme.secondary else iconTint,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            if (!isOverlay) {
                HorizontalDivider(
                    color = colorScheme.outlineVariant.copy(alpha = 0.6f),
                    thickness = 1.dp,
                )
            }
        }
    }
}

@Composable
private fun OverlayCircleAction(
    containerColor: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

/**
 * Edge-to-edge hero image + overlapping rounded-top source sheet + M3 squircle Share FAB.
 */
@Composable
fun OrbixHeroHeader(
    imgUrl: String?,
    feedName: String,
    feedIconUrl: String?,
    author: String?,
    maxContentWidth: Dp = Dp.Unspecified,
    onShare: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val hasImage = !imgUrl.isNullOrBlank()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val contentWidthModifier =
        if (maxContentWidth != Dp.Unspecified) {
            Modifier.widthIn(max = maxContentWidth).fillMaxWidth()
        } else {
            Modifier.fillMaxWidth()
        }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.surfaceContainer),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = contentWidthModifier) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (hasImage) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(276.dp),
                    ) {
                        RYAsyncImage(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(276.dp),
                            data = imgUrl,
                            scale = Scale.FILL,
                            precision = Precision.INEXACT,
                            size = SIZE_1000,
                            contentScale = ContentScale.Crop,
                            crossfade = true,
                        )
                        // Rounded-top sheet lip overlapping bottom of hero image
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(24.dp)
                                .background(
                                    color = colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                                )
                        )
                    }
                } else {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(statusTop + 60.dp)
                            .background(colorScheme.surfaceContainerLow)
                    )
                }

                // Source metadata strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colorScheme.surfaceContainer)
                        .padding(
                            start = 18.dp,
                            end = if (hasImage) 88.dp else 18.dp,
                            top = if (hasImage) 4.dp else 14.dp,
                            bottom = 14.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SquareFeedIcon(feedName = feedName, iconUrl = feedIconUrl, size = 36.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = feedName,
                            color = colorScheme.onSurface,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        if (!author.isNullOrBlank()) {
                            Text(
                                text = author,
                                color = colorScheme.onSurfaceVariant,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 18.dp),
                    color = colorScheme.outlineVariant.copy(alpha = 0.6f),
                    thickness = 1.dp,
                )
            }

            // Material 3 rounded-square Share FAB straddling the hero/sheet seam
            if (hasImage) {
                FloatingActionButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(16.dp),
                    containerColor = colorScheme.secondary,
                    contentColor = colorScheme.onSecondary,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 224.dp, end = 20.dp)
                        .size(56.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share article",
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

/**
 * Tonal timestamp pill + editorial Roboto Slab headline directly above the article body.
 */
@Composable
fun OrbixArticleHeadline(
    title: String,
    publishedDate: Date,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colorScheme.surfaceContainer)
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = colorScheme.primaryContainer.copy(alpha = 0.7f),
        ) {
            Text(
                text = formatRelativeTime(publishedDate),
                color = colorScheme.onPrimaryContainer,
                fontFamily = FontFamily.SansSerif,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            color = colorScheme.onSurface,
            fontFamily = RobotoSlabFontFamily,
            fontSize = 24.sp,
            lineHeight = 31.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
        )
    }
}

/**
 * Material 3 article footer: stadium "Visit website" button, pill-badged 3-column action row
 * (Readability / Keep unread / Share), and "Similar content" card deck.
 */
@Composable
fun OrbixArticleFooter(
    isFullContent: Boolean,
    isUnread: Boolean,
    similarArticles: List<ArticleWithFeed>,
    maxContentWidth: Dp = Dp.Unspecified,
    onVisitWebsite: () -> Unit,
    onToggleReadability: () -> Unit,
    onToggleUnread: () -> Unit,
    onShare: () -> Unit,
    onOpenSimilar: (ArticleWithFeed) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val contentWidthModifier =
        if (maxContentWidth != Dp.Unspecified) {
            Modifier.widthIn(max = maxContentWidth).fillMaxWidth()
        } else {
            Modifier.fillMaxWidth()
        }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = contentWidthModifier.background(colorScheme.surfaceContainer),
        ) {
            // Visit website CTA button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 18.dp, bottom = 22.dp),
                contentAlignment = Alignment.Center,
            ) {
                Button(
                    onClick = onVisitWebsite,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 11.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Text(
                        text = "Visit website",
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 18.dp),
                color = colorScheme.outlineVariant.copy(alpha = 0.6f),
                thickness = 1.dp,
            )

            // 3-column M3 action row with pill active indicators
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ArticleFooterAction(
                    icon = Icons.Rounded.Chair,
                    label = "Readability",
                    isActive = isFullContent,
                    onClick = onToggleReadability,
                    modifier = Modifier.weight(1f),
                )
                ArticleFooterAction(
                    icon = if (isUnread) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    label = "Keep unread",
                    isActive = isUnread,
                    onClick = onToggleUnread,
                    modifier = Modifier.weight(1f),
                )
                ArticleFooterAction(
                    icon = Icons.Outlined.Share,
                    label = "Share",
                    isActive = false,
                    onClick = onShare,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Similar content section on deepest tonal surface
        if (similarArticles.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colorScheme.surfaceContainerLowest),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = contentWidthModifier.padding(horizontal = 10.dp, vertical = 20.dp),
                ) {
                    Text(
                        text = "Similar content",
                        color = colorScheme.onSurface,
                        fontFamily = RobotoSlabFontFamily,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        modifier = Modifier.padding(start = 8.dp, bottom = 14.dp),
                    )
                    similarArticles.forEach { similar ->
                        OrbixHorizontalCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp),
                            articleWithFeed = similar,
                            isUnread = true,
                            showMenu = false,
                            onClick = { onOpenSimilar(similar) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OrbixEmptyReadingPane() {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.surfaceContainer)
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "Select an article to read",
                color = colorScheme.onSurface,
                fontFamily = RobotoSlabFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Pick any story from the list on the left to open it here.",
                color = colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.SansSerif,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ArticleFooterAction(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val pillColor by animateColorAsState(
        targetValue = if (isActive) colorScheme.primaryContainer else Color.Transparent,
        label = "footerActionPill",
    )
    val contentTint by animateColorAsState(
        targetValue = if (isActive) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
        label = "footerActionTint",
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(32.dp)
                .clip(CircleShape)
                .background(pillColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = if (isActive) colorScheme.onSurface else colorScheme.onSurfaceVariant,
            fontFamily = FontFamily.SansSerif,
            fontSize = 12.5.sp,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}
