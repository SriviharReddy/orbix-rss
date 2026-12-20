package me.ash.reader.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import java.util.Date
import java.util.concurrent.TimeUnit
import me.ash.reader.R

/**
 * Roboto Slab variable font family for editorial wordmark and article headlines.
 */
@OptIn(ExperimentalTextApi::class)
val RobotoSlabFontFamily = FontFamily(
    Font(
        R.font.roboto_slab_regular,
        weight = FontWeight.W400,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        R.font.roboto_slab_regular,
        weight = FontWeight.W500,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        R.font.roboto_slab_regular,
        weight = FontWeight.W600,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        R.font.roboto_slab_regular,
        weight = FontWeight.W700,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

/**
 * Legacy-named design tokens upgraded to a cohesive Material 3 Expressive
 * dark teal-charcoal tonal palette with soft luminous sea-teal and warm sage-lime accents.
 *
 * Components should prefer [androidx.compose.material3.MaterialTheme.colorScheme] roles;
 * these tokens back the default dark/light color schemes and decorative surfaces (like the
 * layered drawer header artwork and favicon plate).
 */
object PalabreColors {
    val StatusBarTeal = Color(0xFF0E1416)
    val PrimaryTeal = Color(0xFF11181A)
    val PrimaryTealDeep = Color(0xFF0F2D32)
    val PrimaryTealMid = Color(0xFF143C43)
    val PrimaryTealLight = Color(0xFF1B4F57)
    val PrimaryTealHighlight = Color(0xFF23626C)

    val LimeIndicator = Color(0xFFC6DC7E)
    val LimeFab = Color(0xFFC6DC7E)
    val CyanAccent = Color(0xFF72D6DF)
    val CyanTimestamp = Color(0xFF72D6DF)

    val FeedCanvas = Color(0xFF0D1213)
    val BlackCanvas = Color(0xFF080C0D)
    val CardSurface = Color(0xFF171E20)
    val CardDivider = Color(0xFF283438)
    val DrawerSurface = Color(0xFF111719)
    val DrawerSelectedRow = Color(0xFF164147)
    val DrawerBadgeBg = Color(0xFF253034)
    val DrawerBadgeText = Color(0xFFD6E3E6)
    val OverflowSurface = Color(0xFF1E272A)

    val TextPrimary = Color(0xFFEAF2F4)
    val TextHeadline = Color(0xFFE3ECEE)
    val TextBody = Color(0xFFCFE0E4)
    val TextMeta = Color(0xFF96A6AB)
    val TextMetaDim = Color(0xFF76878D)
    val TabInactive = Color(0xFF9FB1B6)
    val IconMuted = Color(0xFF8C9DA3)
    val FeedlyGreen = Color(0xFF95C954)
    val FaviconBackdrop = Color(0xFFF0F4F5)
}

/**
 * Material 3 DarkColorScheme tuned to a refined teal-charcoal tonal hierarchy
 * with sea-teal primary and muted sage-lime secondary accents.
 */
fun palabreDarkColorScheme(): ColorScheme = darkColorScheme(
    primary = Color(0xFF72D6DF),
    onPrimary = Color(0xFF00363B),
    primaryContainer = Color(0xFF13484F),
    onPrimaryContainer = Color(0xFFBCF0F5),
    secondary = Color(0xFFC6DC7E),
    onSecondary = Color(0xFF273500),
    secondaryContainer = Color(0xFF394A0F),
    onSecondaryContainer = Color(0xFFE2F5A0),
    tertiary = Color(0xFFA0CAD3),
    onTertiary = Color(0xFF06343C),
    tertiaryContainer = Color(0xFF1E4B53),
    onTertiaryContainer = Color(0xFFC7EBF2),
    background = PalabreColors.FeedCanvas,
    onBackground = PalabreColors.TextHeadline,
    surface = PalabreColors.FeedCanvas,
    onSurface = PalabreColors.TextHeadline,
    surfaceVariant = Color(0xFF212B2E),
    onSurfaceVariant = PalabreColors.TextMeta,
    surfaceContainerLowest = PalabreColors.BlackCanvas,
    surfaceContainerLow = PalabreColors.DrawerSurface,
    surfaceContainer = PalabreColors.CardSurface,
    surfaceContainerHigh = PalabreColors.OverflowSurface,
    surfaceContainerHighest = Color(0xFF273337),
    outline = Color(0xFF47575C),
    outlineVariant = PalabreColors.CardDivider,
    primaryFixed = Color(0xFF164A52),
    primaryFixedDim = Color(0xFF113C43),
    onPrimaryFixed = Color(0xFFBCF0F5),
    onPrimaryFixedVariant = Color(0xFF72D6DF),
    secondaryFixed = Color(0xFF394A0F),
    secondaryFixedDim = Color(0xFF2D3B0B),
    onSecondaryFixed = Color(0xFFE2F5A0),
    onSecondaryFixedVariant = Color(0xFFC6DC7E),
    tertiaryFixed = Color(0xFF1E4B53),
    tertiaryFixedDim = Color(0xFF163A41),
    onTertiaryFixed = Color(0xFFC7EBF2),
    onTertiaryFixedVariant = Color(0xFFA0CAD3),
)

/**
 * Matching Material 3 LightColorScheme so toggling light mode in Settings
 * preserves the exact same refined sea-teal & sage-lime editorial identity.
 */
fun orbixLightColorScheme(): ColorScheme = lightColorScheme(
    primary = Color(0xFF006972),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC2ECEF),
    onPrimaryContainer = Color(0xFF002023),
    secondary = Color(0xFF4E621C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6EA9A),
    onSecondaryContainer = Color(0xFF151E00),
    tertiary = Color(0xFF2D6570),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC3E8F0),
    onTertiaryContainer = Color(0xFF041F25),
    background = Color(0xFFF3F7F8),
    onBackground = Color(0xFF161D1F),
    surface = Color(0xFFF3F7F8),
    onSurface = Color(0xFF161D1F),
    surfaceVariant = Color(0xFFDBE5E7),
    onSurfaceVariant = Color(0xFF425054),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEDF2F3),
    surfaceContainer = Color(0xFFE7EFF1),
    surfaceContainerHigh = Color(0xFFE0E9EB),
    surfaceContainerHighest = Color(0xFFD8E3E6),
    outline = Color(0xFF6F7F84),
    outlineVariant = Color(0xFFC2CFD2),
    primaryFixed = Color(0xFFC2ECEF),
    primaryFixedDim = Color(0xFF9DD9DE),
    onPrimaryFixed = Color(0xFF002023),
    onPrimaryFixedVariant = Color(0xFF004F56),
    secondaryFixed = Color(0xFFD6EA9A),
    secondaryFixedDim = Color(0xFFBACE80),
    onSecondaryFixed = Color(0xFF151E00),
    onSecondaryFixedVariant = Color(0xFF394A0F),
    tertiaryFixed = Color(0xFFC3E8F0),
    tertiaryFixedDim = Color(0xFFA2CFD8),
    onTertiaryFixed = Color(0xFF041F25),
    onTertiaryFixedVariant = Color(0xFF1B4F57),
)

/**
 * Formats a publication date as a short relative string matching magazine cards
 * (e.g., "Just now", "12 minutes ago", "3 hours ago", "2 days ago").
 */
fun formatRelativeTime(date: Date, nowMillis: Long = System.currentTimeMillis()): String {
    val diffMs = (nowMillis - date.time).coerceAtLeast(0L)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMs)
    val hours = TimeUnit.MILLISECONDS.toHours(diffMs)
    val days = TimeUnit.MILLISECONDS.toDays(diffMs)
    return when {
        minutes < 1 -> "Just now"
        minutes == 1L -> "1 minute ago"
        minutes < 60 -> "$minutes minutes ago"
        hours == 1L -> "1 hour ago"
        hours < 24 -> "$hours hours ago"
        days == 1L -> "1 day ago"
        days < 30 -> "$days days ago"
        days < 365 -> {
            val months = (days / 30).coerceAtLeast(1)
            if (months == 1L) "1 month ago" else "$months months ago"
        }
        else -> {
            val years = (days / 365).coerceAtLeast(1)
            if (years == 1L) "1 year ago" else "$years years ago"
        }
    }
}
