package me.ash.reader.infrastructure.compose

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Parcelable
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.core.net.toUri
import me.ash.reader.R
import me.ash.reader.infrastructure.preference.LocalDarkTheme
import me.ash.reader.infrastructure.preference.LocalSettings
import me.ash.reader.infrastructure.preference.OpenLinkPreference
import me.ash.reader.infrastructure.preference.OpenLinkSpecificBrowserPreference
import me.ash.reader.ui.ext.buildOrbixCustomTabsIntent
import me.ash.reader.ui.ext.getCustomTabsPackages
import me.ash.reader.ui.ext.getDefaultBrowserInfo
import me.ash.reader.ui.ext.showToast
import me.ash.reader.ui.theme.orbixLightColorScheme
import me.ash.reader.ui.theme.palabreDarkColorScheme

@Composable
internal fun ProvideUriHandler(content: @Composable () -> Unit) {
    val settings = LocalSettings.current
    val context = LocalContext.current
    val isDark = LocalDarkTheme.current.isDarkTheme()
    val colorScheme = if (isDark) palabreDarkColorScheme() else orbixLightColorScheme()
    CompositionLocalProvider(
        LocalUriHandler provides
            AppUriHandler(
                context = context,
                openLink = settings.openLink,
                specificBrowser = settings.openLinkSpecificBrowser,
                toolbarColor = colorScheme.surfaceContainerLow,
                iconTintColor = colorScheme.onSurface,
                dividerColor = colorScheme.outlineVariant,
            ),
        content = content,
    )
}

internal class AppUriHandler(
    private val context: Context,
    private val openLink: OpenLinkPreference,
    private val specificBrowser: OpenLinkSpecificBrowserPreference,
    private val toolbarColor: Color,
    private val iconTintColor: Color,
    private val dividerColor: Color,
) : UriHandler {

    override fun openUri(uri: String) {
        val url = uri
        with(context) {
            if (url.isNotBlank()) {
                val uri = url.trim { it.isWhitespace() || it == '\n' }.toUri()
                val intent = Intent(Intent.ACTION_VIEW, uri)
                val customTabsIntent =
                    buildOrbixCustomTabsIntent(
                        toolbarColor = toolbarColor,
                        iconTintColor = iconTintColor,
                        dividerColor = dividerColor,
                    )
                try {
                    when (openLink) {
                        OpenLinkPreference.AlwaysAsk -> {
                            val intents =
                                packageManager
                                    .run {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            queryIntentActivities(
                                                intent,
                                                PackageManager.ResolveInfoFlags.of(
                                                    PackageManager.MATCH_ALL.toLong()
                                                ),
                                            )
                                        } else {
                                            queryIntentActivities(intent, PackageManager.MATCH_ALL)
                                        }
                                    }
                                    .map { Intent(intent).setPackage(it.activityInfo.packageName) }
                                    .toMutableList()
                            val chooser =
                                Intent.createChooser(Intent(), null)
                                    .putExtra(
                                        Intent.EXTRA_ALTERNATE_INTENTS,
                                        intents.toTypedArray<Parcelable>(),
                                    )

                            context.startActivity(chooser)
                        }

                        OpenLinkPreference.AutoPreferCustomTabs -> {
                            customTabsIntent.launchUrl(this, uri)
                        }

                        OpenLinkPreference.AutoPreferDefaultBrowser -> startActivity(intent)
                        OpenLinkPreference.CustomTabs -> {
                            val customTabsPackages = getCustomTabsPackages()
                            require(customTabsPackages.isNotEmpty())
                            val defaultBrowser = getDefaultBrowserInfo()!!.activityInfo.packageName

                            val targetApp =
                                if (customTabsPackages.contains(defaultBrowser)) {
                                    defaultBrowser
                                } else {
                                    customTabsPackages[0]
                                }
                            customTabsIntent.intent.setPackage(targetApp)
                            customTabsIntent.launchUrl(this, uri)
                        }

                        OpenLinkPreference.DefaultBrowser -> {
                            val packageName = getDefaultBrowserInfo()!!.activityInfo.packageName
                            startActivity(intent.setPackage(packageName))
                        }

                        OpenLinkPreference.SpecificBrowser -> {
                            require(!specificBrowser.packageName.isNullOrBlank())
                            startActivity(intent.setPackage(specificBrowser.packageName))
                        }
                    }
                } catch (_: Throwable) {
                    showToast(getString(R.string.open_link_something_wrong))
                    startActivity(intent)
                }
            }
        }
    }
}
