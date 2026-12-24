package me.ash.reader.ui.page.home.flow

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.size.Precision
import coil.size.Scale
import me.ash.reader.R
import me.ash.reader.domain.data.Diff
import me.ash.reader.domain.model.article.ArticleFlowItem
import me.ash.reader.domain.model.article.ArticleWithFeed
import me.ash.reader.domain.model.feed.Feed
import me.ash.reader.domain.model.general.Filter
import me.ash.reader.domain.model.group.Group
import me.ash.reader.domain.model.group.GroupWithFeed
import me.ash.reader.ui.component.FeedIcon
import me.ash.reader.ui.component.base.RYAsyncImage
import me.ash.reader.ui.component.base.SIZE_1000
import me.ash.reader.ui.component.base.SIZE_CARD_HALF
import me.ash.reader.ui.component.base.SIZE_FAVICON
import me.ash.reader.ui.component.base.SIZE_THUMB_SMALL
import me.ash.reader.ui.theme.OrbixColors
import me.ash.reader.ui.theme.RobotoSlabFontFamily
import me.ash.reader.ui.theme.formatRelativeTime

private val CardShape = RoundedCornerShape(16.dp)
private val FeedIconShape = RoundedCornerShape(7.dp)
private val MenuShape = RoundedCornerShape(16.dp)
private val DrawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
private val DrawerRowShape = CircleShape

@Composable
fun filterDisplayLabel(filter: Filter): String = when (filter) {
    Filter.Unread -> "Unread Articles"
    Filter.Starred -> "Saved Articles"
    else -> "All Articles"
}

/**
 * Seamless Material 3 Expressive collapsing top app bar with editorial Roboto Slab wordmark,
 * tonal filter dropdown chip, and modern circular action button states.
 */
@Composable
fun OrbixTopBar(
    appName: String = "Orbix",
    currentFilter: Filter,
    sortOldestFirst: Boolean,
    isSearchActive: Boolean,
    isMarkAsReadActive: Boolean,
    onOpenDrawer: () -> Unit,
    onSelectFilter: (Filter) -> Unit,
    onToggleSearch: () -> Unit,
    onToggleMarkAllRead: () -> Unit,
    onRefresh: () -> Unit,
    onToggleSortOrder: () -> Unit,
    onOpenManageFeeds: () -> Unit,
    onLoadSampleFeeds: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onTitleClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var overflowExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onOpenDrawer) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Open navigation drawer",
                    tint = colorScheme.onSurface,
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { filterMenuExpanded = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = appName,
                        color = colorScheme.onSurface,
                        fontFamily = RobotoSlabFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = CircleShape,
                        color = colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = when (currentFilter) {
                                    Filter.Unread -> "Unread"
                                    Filter.Starred -> "Saved"
                                    else -> "All"
                                },
                                color = colorScheme.primary,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Filter articles",
                                tint = colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = filterMenuExpanded,
                    onDismissRequest = { filterMenuExpanded = false },
                    shape = MenuShape,
                    containerColor = colorScheme.surfaceContainerHigh,
                    tonalElevation = 4.dp,
                    modifier = Modifier.width(216.dp),
                ) {
                    listOf(Filter.Unread, Filter.All, Filter.Starred).forEach { filter ->
                        val isSelected = filter == currentFilter
                        DropdownMenuItem(
                            leadingIcon = {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Spacer(modifier = Modifier.size(18.dp))
                                }
                            },
                            text = {
                                Text(
                                    text = filterDisplayLabel(filter),
                                    color = if (isSelected) colorScheme.primary else colorScheme.onSurface,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 14.5.sp,
                                )
                            },
                            onClick = {
                                filterMenuExpanded = false
                                onSelectFilter(filter)
                            },
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleSearch,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = if (isSearchActive) colorScheme.primaryContainer else Color.Transparent,
                    contentColor = if (isSearchActive) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                )
            }

            if (!currentFilter.isStarred()) {
                IconButton(
                    onClick = onToggleMarkAllRead,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (isMarkAsReadActive) colorScheme.primaryContainer else Color.Transparent,
                        contentColor = if (isMarkAsReadActive) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DoneAll,
                        contentDescription = "Mark all as read",
                    )
                }
            }

            Box {
                IconButton(onClick = { overflowExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        tint = colorScheme.onSurfaceVariant,
                    )
                }

                DropdownMenu(
                    expanded = overflowExpanded,
                    onDismissRequest = { overflowExpanded = false },
                    shape = MenuShape,
                    containerColor = colorScheme.surfaceContainerHigh,
                    tonalElevation = 4.dp,
                    modifier = Modifier.width(232.dp),
                ) {
                    DropdownMenuItem(
                        text = { Text("Refresh", color = colorScheme.onSurface, fontSize = 14.5.sp) },
                        onClick = {
                            overflowExpanded = false
                            onRefresh()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Oldest first", color = colorScheme.onSurface, fontSize = 14.5.sp)
                                Checkbox(
                                    checked = sortOldestFirst,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = colorScheme.primary,
                                        uncheckedColor = colorScheme.onSurfaceVariant,
                                        checkmarkColor = colorScheme.onPrimary,
                                    ),
                                )
                            }
                        },
                        onClick = {
                            overflowExpanded = false
                            onToggleSortOrder()
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        color = colorScheme.outlineVariant,
                        thickness = 1.dp,
                    )
                    DropdownMenuItem(
                        text = { Text("Manage sources", color = colorScheme.onSurface, fontSize = 14.5.sp) },
                        onClick = {
                            overflowExpanded = false
                            onOpenManageFeeds()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                "Load starter feeds",
                                color = colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.5.sp,
                            )
                        },
                        onClick = {
                            overflowExpanded = false
                            onLoadSampleFeeds()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Settings", color = colorScheme.onSurface, fontSize = 14.5.sp) },
                        onClick = {
                            overflowExpanded = false
                            onOpenSettings()
                        },
                    )
                }
            }
        }
    }
}

/**
 * Scrollable Material 3 capsule category strip pinned under the status bar when scrolling,
 * smoothly auto-centering the active category pill as the user taps or swipes pages.
 */
@Composable
fun OrbixCategoryTabs(
    groups: List<Group>,
    selectedGroupId: String?,
    onSelectGroup: (Group?) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val selectedIndex = if (selectedGroupId == null) {
        0
    } else {
        val idx = groups.indexOfFirst { it.id == selectedGroupId }
        if (idx >= 0) idx + 1 else 0
    }

    val rowState = rememberLazyListState()
    LaunchedEffect(selectedIndex, groups.size) {
        if (selectedIndex >= 0) {
            rowState.animateScrollToItem(
                index = (selectedIndex - 1).coerceAtLeast(0),
            )
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colorScheme.surfaceContainerLow,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LazyRow(
                state = rowState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(45.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                item(key = "__all_tab__") {
                    CategoryPillTab(
                        label = "All",
                        selected = selectedIndex == 0,
                        onClick = { onSelectGroup(null) },
                    )
                }
                itemsIndexed(
                    items = groups,
                    key = { _, group -> group.id },
                ) { index, group ->
                    CategoryPillTab(
                        label = group.name,
                        selected = selectedIndex == index + 1,
                        onClick = { onSelectGroup(group) },
                    )
                }
            }
            HorizontalDivider(
                color = colorScheme.outlineVariant.copy(alpha = 0.55f),
                thickness = 1.dp,
            )
        }
    }
}

@Composable
private fun CategoryPillTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val containerColor by animateColorAsState(
        targetValue = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainer,
        label = "tabContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
        label = "tabContent",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            colorScheme.primary.copy(alpha = 0.35f)
        } else {
            colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        label = "tabBorder",
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.height(32.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 14.dp),
        ) {
            Text(
                text = label,
                color = contentColor,
                fontFamily = FontFamily.SansSerif,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                letterSpacing = 0.1.sp,
                maxLines = 1,
            )
        }
    }
}

/**
 * Material 3 rounded navigation drawer with organic layered teal header artwork,
 * stadium active row pills, and rounded capsule unread count badges.
 */
@Composable
fun OrbixDrawerContent(
    accountName: String,
    currentFilter: Filter,
    selectedGroupId: String?,
    selectedFeedId: String?,
    groupWithFeedList: List<GroupWithFeed>,
    totalCount: Int,
    onSelectAllArticles: (Filter) -> Unit,
    onSelectGroup: (Group) -> Unit,
    onSelectFeed: (Feed) -> Unit,
    onOpenSubscribe: () -> Unit,
    onOpenManageFeeds: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val expandedGroups = androidx.compose.runtime.saveable.rememberSaveable(
        saver = androidx.compose.runtime.saveable.listSaver(
            save = { map -> map.filterValues { it }.keys.toList() },
            restore = { savedIds ->
                mutableStateMapOf<String, Boolean>().apply {
                    savedIds.forEach { put(it, true) }
                }
            },
        )
    ) { mutableStateMapOf<String, Boolean>() }

    ModalDrawerSheet(
        drawerContainerColor = colorScheme.surfaceContainerLow,
        drawerContentColor = colorScheme.onSurface,
        drawerShape = DrawerShape,
        windowInsets = WindowInsets(0.dp),
        modifier = Modifier.width(312.dp),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
            // Refined tonal header card with soft layered wave geometry
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(24.dp)),
            ) {
                Spacer(
                    modifier = Modifier
                        .matchParentSize()
                        .drawWithCache {
                            val bgBrush = Brush.linearGradient(
                                colors = listOf(
                                    OrbixColors.PrimaryTealDeep,
                                    OrbixColors.PrimaryTealMid,
                                ),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height),
                            )
                            val wave1 = Path().apply {
                                moveTo(0f, size.height * 0.62f)
                                cubicTo(
                                    size.width * 0.35f, size.height * 0.25f,
                                    size.width * 0.72f, size.height * 0.85f,
                                    size.width, size.height * 0.35f,
                                )
                                lineTo(size.width, size.height)
                                lineTo(0f, size.height)
                                close()
                            }
                            val waveColor = OrbixColors.PrimaryTealLight.copy(alpha = 0.48f)
                            val circleColor = OrbixColors.PrimaryTealHighlight.copy(alpha = 0.35f)
                            val circleRadius = size.width * 0.36f
                            val circleCenter = Offset(size.width * 0.9f, size.height * 0.12f)
                            onDrawBehind {
                                drawRect(brush = bgBrush)
                                drawPath(wave1, color = waveColor)
                                drawCircle(
                                    color = circleColor,
                                    radius = circleRadius,
                                    center = circleCenter,
                                )
                            }
                        }
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                ) {

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFF1E5861),
                                            Color(0xFF10292E),
                                            Color(0xFF0B1011),
                                        ),
                                        center = Offset(72f, 22f),
                                        radius = 120f,
                                    )
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_orbix_mark),
                                contentDescription = "Orbix RSS",
                                modifier = Modifier.size(30.dp),
                            )
                        }

                        Surface(
                            onClick = onOpenAccounts,
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.12f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.UnfoldMore,
                                contentDescription = "Switch account",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(18.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenAccounts() },
                    ) {
                        Text(
                            text = accountName.ifBlank { "Local RSS" },
                            color = Color.White,
                            fontFamily = RobotoSlabFontFamily,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Orbix RSS Reader",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.5.sp,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Drawer scrollable list
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                item {
                    val isAllActive =
                        selectedGroupId == null && selectedFeedId == null && !currentFilter.isStarred()
                    Surface(
                        onClick = { onSelectAllArticles(Filter.Unread) },
                        shape = DrawerRowShape,
                        color = if (isAllActive) colorScheme.primaryContainer else Color.Transparent,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Article,
                                contentDescription = null,
                                tint = if (isAllActive) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = if (currentFilter.isAll()) "All Articles" else "Unread Articles",
                                color = if (isAllActive) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 14.sp,
                                fontWeight = if (isAllActive) FontWeight.SemiBold else FontWeight.Medium,
                                modifier = Modifier.weight(1f),
                            )
                            if (totalCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = colorScheme.primary,
                                ) {
                                    Text(
                                        text = totalCount.toString(),
                                        color = colorScheme.onPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                items(groupWithFeedList, key = { it.group.id }) { groupWithFeed ->
                    val group = groupWithFeed.group
                    val feeds = groupWithFeed.feeds
                    val groupCount = feeds.sumOf { it.important ?: 0 }
                    val isExpanded = expandedGroups[group.id] == true
                    val isGroupSelected = selectedGroupId == group.id && selectedFeedId == null

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            onClick = { onSelectGroup(group) },
                            shape = DrawerRowShape,
                            color = if (isGroupSelected) colorScheme.primaryContainer else Color.Transparent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isGroupSelected) {
                                        colorScheme.primary
                                    } else {
                                        colorScheme.surfaceContainerHighest
                                    },
                                    modifier = Modifier.height(24.dp),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 9.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (groupCount > 0) groupCount.toString() else "+",
                                            color = if (isGroupSelected) {
                                                colorScheme.onPrimary
                                            } else {
                                                colorScheme.onSurfaceVariant
                                            },
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = group.name,
                                    color = if (isGroupSelected) {
                                        colorScheme.onPrimaryContainer
                                    } else {
                                        colorScheme.onSurface
                                    },
                                    fontFamily = FontFamily.SansSerif,
                                    fontSize = 14.sp,
                                    fontWeight = if (isGroupSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { expandedGroups[group.id] = !isExpanded },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isExpanded) {
                                            Icons.Rounded.KeyboardArrowUp
                                        } else {
                                            Icons.Rounded.KeyboardArrowDown
                                        },
                                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                                        tint = if (isGroupSelected) {
                                            colorScheme.onPrimaryContainer
                                        } else {
                                            colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp, bottom = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                feeds.forEach { feed ->
                                    val isFeedSelected = selectedFeedId == feed.id
                                    val feedCount = feed.important ?: 0
                                    Surface(
                                        onClick = { onSelectFeed(feed) },
                                        shape = DrawerRowShape,
                                        color = if (isFeedSelected) colorScheme.primaryContainer else Color.Transparent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 24.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Box(modifier = Modifier.clip(FeedIconShape)) {
                                                FeedIcon(
                                                    feedName = feed.name,
                                                    iconUrl = feed.icon,
                                                    size = 18.dp,
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = feed.name,
                                                color = if (isFeedSelected) {
                                                    colorScheme.onPrimaryContainer
                                                } else {
                                                    colorScheme.onSurfaceVariant
                                                },
                                                fontSize = 13.5.sp,
                                                fontWeight = if (isFeedSelected) FontWeight.Medium else FontWeight.Normal,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (feedCount > 0) {
                                                Text(
                                                    text = feedCount.toString(),
                                                    color = if (isFeedSelected) {
                                                        colorScheme.onPrimaryContainer
                                                    } else {
                                                        colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                                    },
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        color = colorScheme.outlineVariant,
                        thickness = 1.dp,
                    )
                    DrawerActionRow(
                        icon = Icons.Outlined.BookmarkBorder,
                        label = "Saved Articles",
                        isSelected = currentFilter.isStarred(),
                        onClick = { onSelectAllArticles(Filter.Starred) },
                    )
                    DrawerActionRow(
                        icon = Icons.Rounded.AddCircleOutline,
                        label = "Manage sources",
                        isSelected = false,
                        onClick = onOpenSubscribe,
                    )
                    DrawerActionRow(
                        icon = Icons.Outlined.Folder,
                        label = "All feeds",
                        isSelected = false,
                        onClick = onOpenManageFeeds,
                    )
                    DrawerActionRow(
                        icon = Icons.Outlined.Settings,
                        label = "Settings",
                        isSelected = false,
                        onClick = onOpenSettings,
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerActionRow(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = DrawerRowShape,
        color = if (isSelected) colorScheme.primaryContainer else Color.Transparent,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = label,
                color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                fontFamily = FontFamily.SansSerif,
                fontSize = 14.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}

/**
 * Editorial row specification preserving the exact magazine rhythm:
 * [Pair, Horizontal, Hero, Pair, Horizontal, Horizontal, Hero] repeating.
 */
sealed interface MagazineRow {
    data class Pair(
        val left: IndexedArticle,
        val right: IndexedArticle?,
    ) : MagazineRow

    data class Horizontal(val item: IndexedArticle) : MagazineRow
    data class Hero(val item: IndexedArticle) : MagazineRow
}

fun MagazineRow.primaryArticleId(): String = when (this) {
    is MagazineRow.Pair -> left.articleWithFeed.article.id
    is MagazineRow.Horizontal -> item.articleWithFeed.article.id
    is MagazineRow.Hero -> item.articleWithFeed.article.id
}

fun MagazineRow.containsArticle(articleId: String): Boolean = when (this) {
    is MagazineRow.Pair ->
        left.articleWithFeed.article.id == articleId ||
            right?.articleWithFeed?.article?.id == articleId
    is MagazineRow.Horizontal -> item.articleWithFeed.article.id == articleId
    is MagazineRow.Hero -> item.articleWithFeed.article.id == articleId
}

data class IndexedArticle(
    val pagingIndex: Int,
    val articleWithFeed: ArticleWithFeed,
)

private val MagazinePattern = listOf(
    "PAIR",
    "HORIZONTAL",
    "HERO",
    "PAIR",
    "HORIZONTAL",
    "HORIZONTAL",
    "HERO",
)

fun buildMagazineRows(
    articles: List<IndexedArticle>,
    singleColumn: Boolean = false,
): List<MagazineRow> = buildList(articles.size) {
    if (singleColumn) {
        articles.forEach { add(MagazineRow.Horizontal(it)) }
    } else {
        var i = 0
        var step = 0
        while (i < articles.size) {
            val slot = MagazinePattern[step % MagazinePattern.size]
            val current = articles[i]
            val hasImage = !current.articleWithFeed.article.img.isNullOrBlank()
            when (slot) {
                "PAIR" -> {
                    val next = articles.getOrNull(i + 1)
                    if (next != null) {
                        add(MagazineRow.Pair(current, next))
                        i += 2
                    } else {
                        add(MagazineRow.Horizontal(current))
                        i += 1
                    }
                }
                "HERO" -> {
                    if (hasImage) {
                        add(MagazineRow.Hero(current))
                    } else {
                        add(MagazineRow.Horizontal(current))
                    }
                    i += 1
                }
                else -> {
                    add(MagazineRow.Horizontal(current))
                    i += 1
                }
            }
            step++
        }
    }
}

fun LazyListScope.orbixMagazineList(
    rows: List<MagazineRow>,
    diffMap: Map<String, Diff>,
    selectedArticleId: String? = null,
    onClick: (ArticleWithFeed, Int) -> Unit,
    onLongClick: (ArticleWithFeed, Int) -> Unit = { _, _ -> },
    onToggleStarred: (ArticleWithFeed) -> Unit,
    onToggleRead: (ArticleWithFeed) -> Unit,
    onMarkAboveAsRead: (ArticleWithFeed) -> Unit,
    onMarkBelowAsRead: (ArticleWithFeed) -> Unit,
    onShare: (ArticleWithFeed) -> Unit,
    onTriggerLoad: (Int) -> Unit,
) {
    items(
        items = rows,
        key = { row ->
            when (row) {
                is MagazineRow.Pair -> "pair_${row.left.articleWithFeed.article.id}_${row.right?.articleWithFeed?.article?.id}"
                is MagazineRow.Horizontal -> "horiz_${row.item.articleWithFeed.article.id}"
                is MagazineRow.Hero -> "hero_${row.item.articleWithFeed.article.id}"
            }
        },
        contentType = { row ->
            when (row) {
                is MagazineRow.Pair -> 1
                is MagazineRow.Horizontal -> 2
                is MagazineRow.Hero -> 3
            }
        },
    ) { row ->
        when (row) {
            is MagazineRow.Pair -> {
                LaunchedEffect(row.left.pagingIndex, row.right?.pagingIndex) {
                    onTriggerLoad(row.left.pagingIndex)
                    row.right?.let { onTriggerLoad(it.pagingIndex) }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 7.dp)
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val leftUnread = diffMap[row.left.articleWithFeed.article.id]?.isUnread
                        ?: row.left.articleWithFeed.article.isUnread
                    OrbixVerticalCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        articleWithFeed = row.left.articleWithFeed,
                        isUnread = leftUnread,
                        onClick = { onClick(row.left.articleWithFeed, row.left.pagingIndex) },
                        onLongClick = { onLongClick(row.left.articleWithFeed, row.left.pagingIndex) },
                        onToggleStarred = { onToggleStarred(row.left.articleWithFeed) },
                        onToggleRead = { onToggleRead(row.left.articleWithFeed) },
                        onMarkAboveAsRead = { onMarkAboveAsRead(row.left.articleWithFeed) },
                        onMarkBelowAsRead = { onMarkBelowAsRead(row.left.articleWithFeed) },
                        onShare = { onShare(row.left.articleWithFeed) },
                    )
                    if (row.right != null) {
                        val rightUnread = diffMap[row.right.articleWithFeed.article.id]?.isUnread
                            ?: row.right.articleWithFeed.article.isUnread
                        OrbixVerticalCard(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            articleWithFeed = row.right.articleWithFeed,
                            isUnread = rightUnread,
                            onClick = { onClick(row.right.articleWithFeed, row.right.pagingIndex) },
                            onLongClick = { onLongClick(row.right.articleWithFeed, row.right.pagingIndex) },
                            onToggleStarred = { onToggleStarred(row.right.articleWithFeed) },
                            onToggleRead = { onToggleRead(row.right.articleWithFeed) },
                            onMarkAboveAsRead = { onMarkAboveAsRead(row.right.articleWithFeed) },
                            onMarkBelowAsRead = { onMarkBelowAsRead(row.right.articleWithFeed) },
                            onShare = { onShare(row.right.articleWithFeed) },
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            is MagazineRow.Horizontal -> {
                LaunchedEffect(row.item.pagingIndex) {
                    onTriggerLoad(row.item.pagingIndex)
                }
                val isUnread = diffMap[row.item.articleWithFeed.article.id]?.isUnread
                    ?: row.item.articleWithFeed.article.isUnread
                OrbixHorizontalCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 7.dp),
                    articleWithFeed = row.item.articleWithFeed,
                    isUnread = isUnread,
                    isSelected = selectedArticleId != null && row.item.articleWithFeed.article.id == selectedArticleId,
                    onClick = { onClick(row.item.articleWithFeed, row.item.pagingIndex) },
                    onLongClick = { onLongClick(row.item.articleWithFeed, row.item.pagingIndex) },
                    onToggleStarred = { onToggleStarred(row.item.articleWithFeed) },
                    onToggleRead = { onToggleRead(row.item.articleWithFeed) },
                    onMarkAboveAsRead = { onMarkAboveAsRead(row.item.articleWithFeed) },
                    onMarkBelowAsRead = { onMarkBelowAsRead(row.item.articleWithFeed) },
                    onShare = { onShare(row.item.articleWithFeed) },
                )
            }

            is MagazineRow.Hero -> {
                LaunchedEffect(row.item.pagingIndex) {
                    onTriggerLoad(row.item.pagingIndex)
                }
                val isUnread = diffMap[row.item.articleWithFeed.article.id]?.isUnread
                    ?: row.item.articleWithFeed.article.isUnread
                OrbixHeroCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 7.dp),
                    articleWithFeed = row.item.articleWithFeed,
                    isUnread = isUnread,
                    onClick = { onClick(row.item.articleWithFeed, row.item.pagingIndex) },
                    onLongClick = { onLongClick(row.item.articleWithFeed, row.item.pagingIndex) },
                    onToggleStarred = { onToggleStarred(row.item.articleWithFeed) },
                    onToggleRead = { onToggleRead(row.item.articleWithFeed) },
                    onMarkAboveAsRead = { onMarkAboveAsRead(row.item.articleWithFeed) },
                    onMarkBelowAsRead = { onMarkBelowAsRead(row.item.articleWithFeed) },
                    onShare = { onShare(row.item.articleWithFeed) },
                )
            }
        }
    }
}

/**
 * Helper to expose IndexedArticle list from PagingItems without losing pagination triggers.
 */
fun collectIndexedArticles(
    itemCount: Int,
    peek: (Int) -> ArticleFlowItem?,
): List<IndexedArticle> {
    val result = ArrayList<IndexedArticle>(itemCount)
    for (idx in 0 until itemCount) {
        val item = peek(idx)
        if (item is ArticleFlowItem.Article) {
            result.add(IndexedArticle(pagingIndex = idx, articleWithFeed = item.articleWithFeed))
        }
    }
    return result
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OrbixVerticalCard(
    modifier: Modifier = Modifier,
    articleWithFeed: ArticleWithFeed,
    isUnread: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onToggleStarred: () -> Unit,
    onToggleRead: () -> Unit,
    onMarkAboveAsRead: () -> Unit,
    onMarkBelowAsRead: () -> Unit,
    onShare: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val article = articleWithFeed.article
    val feed = articleWithFeed.feed
    val contentAlpha = if (isUnread) 1f else 0.56f

    Surface(
        modifier = modifier,
        color = if (isUnread) colorScheme.surfaceContainer else colorScheme.surfaceContainerLow,
        shape = CardShape,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = if (isUnread) 0.55f else 0.3f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(CardShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick?.let { callback ->
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            callback()
                        }
                    },
                )
                .alpha(contentAlpha),
        ) {
            if (!article.img.isNullOrBlank()) {
                RYAsyncImage(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.78f)
                        .heightIn(max = 180.dp),
                    data = article.img,
                    scale = Scale.FILL,
                    precision = Precision.INEXACT,
                    size = SIZE_CARD_HALF,
                    contentScale = ContentScale.Crop,
                )
            } else {
                FallbackImageBanner(
                    feedName = feed.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2.5f),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 7.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = article.title,
                    color = colorScheme.onSurface,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 14.sp,
                    lineHeight = 18.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.1).sp,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 6.dp),
                )
                Spacer(modifier = Modifier.height(6.dp))
                OrbixCardFooter(
                    feedName = feed.name,
                    feedIconUrl = feed.icon,
                    timeText = remember(article.date.time) { formatRelativeTime(article.date) },
                    isUnread = isUnread,
                    isStarred = article.isStarred,
                    onToggleStarred = onToggleStarred,
                    onToggleRead = onToggleRead,
                    onMarkAboveAsRead = onMarkAboveAsRead,
                    onMarkBelowAsRead = onMarkBelowAsRead,
                    onShare = onShare,
                    endPadding = 0.dp,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OrbixHorizontalCard(
    modifier: Modifier = Modifier,
    articleWithFeed: ArticleWithFeed,
    isUnread: Boolean,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onToggleStarred: () -> Unit = {},
    onToggleRead: () -> Unit = {},
    onMarkAboveAsRead: () -> Unit = {},
    onMarkBelowAsRead: () -> Unit = {},
    onShare: () -> Unit = {},
    showMenu: Boolean = true,
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val article = articleWithFeed.article
    val feed = articleWithFeed.feed
    val hasImage = !article.img.isNullOrBlank()
    val contentAlpha = if (isUnread || isSelected) 1f else 0.56f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(94.dp),
        color = when {
            isSelected -> colorScheme.primaryContainer.copy(alpha = 0.45f)
            isUnread -> colorScheme.surfaceContainer
            else -> colorScheme.surfaceContainerLow
        },
        shape = CardShape,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = when {
                isSelected -> colorScheme.primary.copy(alpha = 0.8f)
                isUnread -> colorScheme.outlineVariant.copy(alpha = 0.55f)
                else -> colorScheme.outlineVariant.copy(alpha = 0.3f)
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clip(CardShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick?.let { callback ->
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            callback()
                        }
                    },
                )
                .alpha(contentAlpha),
        ) {
            if (hasImage) {
                RYAsyncImage(
                    modifier = Modifier.size(94.dp),
                    data = article.img,
                    scale = Scale.FILL,
                    precision = Precision.INEXACT,
                    size = SIZE_THUMB_SMALL,
                    contentScale = ContentScale.Crop,
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 7.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = article.title,
                    color = colorScheme.onSurface,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 14.5.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.1).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 6.dp),
                )
                OrbixCardFooter(
                    feedName = feed.name,
                    feedIconUrl = feed.icon,
                    timeText = remember(article.date.time) { formatRelativeTime(article.date) },
                    isUnread = isUnread,
                    isStarred = article.isStarred,
                    showMenu = showMenu,
                    onToggleStarred = onToggleStarred,
                    onToggleRead = onToggleRead,
                    onMarkAboveAsRead = onMarkAboveAsRead,
                    onMarkBelowAsRead = onMarkBelowAsRead,
                    onShare = onShare,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OrbixHeroCard(
    modifier: Modifier = Modifier,
    articleWithFeed: ArticleWithFeed,
    isUnread: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onToggleStarred: () -> Unit,
    onToggleRead: () -> Unit,
    onMarkAboveAsRead: () -> Unit,
    onMarkBelowAsRead: () -> Unit,
    onShare: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val article = articleWithFeed.article
    val feed = articleWithFeed.feed
    val contentAlpha = if (isUnread) 1f else 0.56f

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = if (isUnread) colorScheme.surfaceContainer else colorScheme.surfaceContainerLow,
        shape = CardShape,
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = if (isUnread) 0.55f else 0.3f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick?.let { callback ->
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            callback()
                        }
                    },
                )
                .alpha(contentAlpha),
        ) {
            if (!article.img.isNullOrBlank()) {
                RYAsyncImage(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.95f)
                        .heightIn(max = 240.dp),
                    data = article.img,
                    scale = Scale.FILL,
                    precision = Precision.INEXACT,
                    size = SIZE_1000,
                    contentScale = ContentScale.Crop,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 8.dp),
            ) {
                Text(
                    text = article.title,
                    color = colorScheme.onSurface,
                    fontFamily = RobotoSlabFontFamily,
                    fontSize = 16.5.sp,
                    lineHeight = 21.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.15).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Spacer(modifier = Modifier.height(7.dp))
                OrbixCardFooter(
                    feedName = feed.name,
                    feedIconUrl = feed.icon,
                    timeText = remember(article.date.time) { formatRelativeTime(article.date) },
                    isUnread = isUnread,
                    isStarred = article.isStarred,
                    onToggleStarred = onToggleStarred,
                    onToggleRead = onToggleRead,
                    onMarkAboveAsRead = onMarkAboveAsRead,
                    onMarkBelowAsRead = onMarkBelowAsRead,
                    onShare = onShare,
                )
            }
        }
    }
}

@Composable
private fun FallbackImageBanner(
    feedName: String,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    colorScheme.primaryContainer,
                    colorScheme.surfaceContainerHighest,
                )
            )
        ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = colorScheme.primary.copy(alpha = 0.08f),
                radius = size.minDimension * 0.72f,
                center = Offset(size.width * 0.85f, size.height * 0.2f),
            )
            drawCircle(
                color = colorScheme.secondary.copy(alpha = 0.06f),
                radius = size.minDimension * 0.5f,
                center = Offset(size.width * 0.12f, size.height * 0.9f),
            )
        }
        Text(
            text = feedName.take(2).uppercase(),
            color = colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
            fontFamily = RobotoSlabFontFamily,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
        )
    }
}

@Composable
private fun OrbixCardFooter(
    feedName: String,
    feedIconUrl: String?,
    timeText: String,
    isUnread: Boolean,
    isStarred: Boolean,
    showMenu: Boolean = true,
    endPadding: Dp = 0.dp,
    onToggleStarred: () -> Unit,
    onToggleRead: () -> Unit,
    onMarkAboveAsRead: () -> Unit,
    onMarkBelowAsRead: () -> Unit,
    onShare: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = endPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SquareFeedIcon(feedName = feedName, iconUrl = feedIconUrl, size = 22.dp)
        Spacer(modifier = Modifier.width(7.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = feedName,
                    color = colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.SansSerif,
                    fontSize = 11.5.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isStarred) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Bookmark,
                        contentDescription = "Saved",
                        tint = colorScheme.secondary,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Text(
                text = timeText,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                fontFamily = FontFamily.SansSerif,
                fontSize = 10.5.sp,
                lineHeight = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (showMenu) {
            Box {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Article options",
                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable { menuExpanded = true }
                        .padding(4.dp),
                )

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = MenuShape,
                    containerColor = colorScheme.surfaceContainerHigh,
                    tonalElevation = 4.dp,
                    modifier = Modifier.width(224.dp),
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isStarred) "Remove from saved" else "Save for later",
                                color = colorScheme.onSurface,
                                fontSize = 14.sp,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleStarred()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (isUnread) "Mark as read" else "Mark as unread",
                                color = colorScheme.onSurface,
                                fontSize = 14.sp,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleRead()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Mark articles above as read",
                                color = colorScheme.onSurface,
                                fontSize = 14.sp,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onMarkAboveAsRead()
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Mark articles below as read",
                                color = colorScheme.onSurface,
                                fontSize = 14.sp,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onMarkBelowAsRead()
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        color = colorScheme.outlineVariant,
                        thickness = 1.dp,
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Share",
                                color = colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun SquareFeedIcon(
    feedName: String,
    iconUrl: String?,
    size: Dp = 24.dp,
) {
    val colorScheme = MaterialTheme.colorScheme
    if (iconUrl.isNullOrBlank()) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(FeedIconShape)
                .background(colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = feedName.firstOrNull()?.uppercase() ?: "R",
                color = colorScheme.onPrimaryContainer,
                fontSize = (size.value * 0.46f).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(FeedIconShape)
                .background(OrbixColors.FaviconBackdrop),
            contentAlignment = Alignment.Center,
        ) {
            RYAsyncImage(
                modifier = Modifier.fillMaxSize(),
                data = iconUrl,
                size = SIZE_FAVICON,
                scale = Scale.FILL,
                precision = Precision.INEXACT,
                contentDescription = feedName,
                contentScale = ContentScale.Fit,
            )
        }
    }
}

/**
 * Lightweight Material 3 tonal placeholder shown on adjacent pager pages during category swipes.
 */
@Composable
fun OrbixMagazineSkeleton() {
    val colorScheme = MaterialTheme.colorScheme
    val shimmerColor = colorScheme.surfaceContainerHighest
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(2) {
                Surface(
                    color = colorScheme.surfaceContainer,
                    shape = CardShape,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(192.dp),
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(98.dp)
                                .background(shimmerColor)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .fillMaxWidth(0.88f)
                                .height(11.dp)
                                .clip(CircleShape)
                                .background(shimmerColor)
                        )
                        Spacer(modifier = Modifier.height(7.dp))
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .fillMaxWidth(0.62f)
                                .height(11.dp)
                                .clip(CircleShape)
                                .background(shimmerColor)
                        )
                    }
                }
            }
        }
        Surface(
            color = colorScheme.surfaceContainer,
            shape = CardShape,
            border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(94.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(94.dp)
                        .background(shimmerColor)
                )
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(12.dp)
                            .clip(CircleShape)
                            .background(shimmerColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(12.dp)
                            .clip(CircleShape)
                            .background(shimmerColor)
                    )
                }
            }
        }
        Surface(
            color = colorScheme.surfaceContainer,
            shape = CardShape,
            border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(236.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .background(shimmerColor)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .fillMaxWidth(0.84f)
                        .height(14.dp)
                        .clip(CircleShape)
                        .background(shimmerColor)
                )
            }
        }
    }
}

@Composable
fun OrbixEmptyState(
    hasFeeds: Boolean,
    isStarredFilter: Boolean,
    onAddFeed: () -> Unit,
    onRefresh: () -> Unit,
    onLoadSampleFeeds: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = colorScheme.surfaceContainer,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF1E5861),
                                    Color(0xFF10292E),
                                    Color(0xFF0B1011),
                                ),
                                center = Offset(96f, 28f),
                                radius = 150f,
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_orbix_mark),
                        contentDescription = "Orbix",
                        modifier = Modifier.size(40.dp),
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = when {
                        isStarredFilter -> "No saved articles yet"
                        hasFeeds -> "All caught up!"
                        else -> "Welcome to Orbix"
                    },
                    color = colorScheme.onSurface,
                    fontFamily = RobotoSlabFontFamily,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = when {
                        isStarredFilter -> "Bookmark articles while reading to keep them here."
                        hasFeeds -> "Pull down or refresh to check for new stories."
                        else -> "Subscribe to RSS feeds, import an OPML file, or load a starter pack to explore the magazine view."
                    },
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                )
                Spacer(modifier = Modifier.height(24.dp))
                if (hasFeeds) {
                    Button(
                        onClick = onRefresh,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                        ),
                        modifier = Modifier.height(44.dp),
                    ) {
                        Text("Refresh", fontWeight = FontWeight.SemiBold)
                    }
                } else if (!isStarredFilter) {
                    Button(
                        onClick = onAddFeed,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        Text("Add feed / Import OPML", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onLoadSampleFeeds,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        Text(
                            "Load starter feeds",
                            color = colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
