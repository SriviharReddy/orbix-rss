package me.ash.reader.ui.ext

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.net.toUri
import me.ash.reader.R

/**
 * Builds a heavily themed Custom Tab styled to blend in as an in-app Orbix screen:
 * matching surface toolbar & nav bar, `←` back icon, headline title, auto-hiding bar on scroll,
 * minimal controls, and push/pop slide animations.
 */
fun Context.buildOrbixCustomTabsIntent(
    toolbarColor: Color,
    iconTintColor: Color,
    dividerColor: Color,
): CustomTabsIntent {
    val isDark = toolbarColor.luminance() < 0.5f
    val colorParams = CustomTabColorSchemeParams.Builder()
        .setToolbarColor(toolbarColor.toArgb())
        .setSecondaryToolbarColor(toolbarColor.toArgb())
        .setNavigationBarColor(toolbarColor.toArgb())
        .setNavigationBarDividerColor(dividerColor.toArgb())
        .build()

    val scheme = if (isDark) {
        CustomTabsIntent.COLOR_SCHEME_DARK
    } else {
        CustomTabsIntent.COLOR_SCHEME_LIGHT
    }

    val builder = CustomTabsIntent.Builder()
        .setColorScheme(scheme)
        .setDefaultColorSchemeParams(colorParams)
        .setColorSchemeParams(scheme, colorParams)
        .setShowTitle(true)
        .setUrlBarHidingEnabled(true)
        .setShareState(CustomTabsIntent.SHARE_STATE_ON)
        .setBookmarksButtonEnabled(false)
        .setDownloadButtonEnabled(false)
        .setCloseButtonPosition(CustomTabsIntent.CLOSE_BUTTON_POSITION_START)
        .setStartAnimations(this, R.anim.orbix_slide_in_right, R.anim.orbix_slide_out_left)
        .setExitAnimations(this, R.anim.orbix_slide_in_left, R.anim.orbix_slide_out_right)

    rasterizeTintedIcon(R.drawable.ic_orbix_back, iconTintColor.toArgb())?.let { bitmap ->
        builder.setCloseButtonIcon(bitmap)
    }

    return builder.build()
}

fun Context.openOrbixCustomTab(
    url: String?,
    toolbarColor: Color,
    iconTintColor: Color,
    dividerColor: Color,
) {
    if (url.isNullOrBlank()) return
    val uri = url.trim { it.isWhitespace() || it == '\n' }.toUri()
    val customTabsIntent = buildOrbixCustomTabsIntent(
        toolbarColor = toolbarColor,
        iconTintColor = iconTintColor,
        dividerColor = dividerColor,
    )

    try {
        val customTabsPackages = getCustomTabsPackages()
        val defaultBrowser = getDefaultBrowserInfo()?.activityInfo?.packageName
        val targetPackage = when {
            defaultBrowser != null && customTabsPackages.contains(defaultBrowser) -> defaultBrowser
            customTabsPackages.isNotEmpty() -> customTabsPackages.first()
            else -> null
        }
        if (targetPackage != null) {
            customTabsIntent.intent.setPackage(targetPackage)
        }
        customTabsIntent.launchUrl(this, uri)
    } catch (_: Throwable) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        }.onFailure {
            showToast(getString(R.string.open_link_something_wrong))
        }
    }
}

private fun Context.rasterizeTintedIcon(resId: Int, tintArgb: Int): Bitmap? {
    val drawable = ContextCompat.getDrawable(this, resId)?.mutate() ?: return null
    val sizePx = (24f * resources.displayMetrics.density).toInt().coerceAtLeast(24)
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    DrawableCompat.setTint(drawable, tintArgb)
    drawable.setBounds(0, 0, sizePx, sizePx)
    drawable.draw(canvas)
    return bitmap
}
