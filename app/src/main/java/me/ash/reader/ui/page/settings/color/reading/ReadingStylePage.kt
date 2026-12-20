package me.ash.reader.ui.page.settings.color.reading

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Segment
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import me.ash.reader.R
import me.ash.reader.infrastructure.preference.LocalPullToSwitchArticle
import me.ash.reader.infrastructure.preference.LocalReadingBoldCharacters
import me.ash.reader.infrastructure.preference.LocalReadingFonts
import me.ash.reader.infrastructure.preference.LocalReadingRenderer
import me.ash.reader.infrastructure.preference.LocalReadingTheme
import me.ash.reader.infrastructure.preference.ReadingFontsPreference
import me.ash.reader.infrastructure.preference.ReadingRendererPreference
import me.ash.reader.infrastructure.preference.ReadingThemePreference
import me.ash.reader.infrastructure.preference.not
import me.ash.reader.ui.component.ReadingThemePrev
import me.ash.reader.ui.component.base.DisplayText
import me.ash.reader.ui.component.base.FeedbackIconButton
import me.ash.reader.ui.component.base.RYScaffold
import me.ash.reader.ui.component.base.RYSwitch
import me.ash.reader.ui.component.base.RadioDialog
import me.ash.reader.ui.component.base.RadioDialogOption
import me.ash.reader.ui.component.base.Subtitle
import me.ash.reader.ui.ext.ExternalFonts
import me.ash.reader.ui.ext.MimeType
import me.ash.reader.ui.ext.showToast
import me.ash.reader.ui.page.settings.SettingItem
import me.ash.reader.ui.theme.palette.onLight

@Composable
fun ReadingStylePage(
    onBack: () -> Unit,
    navigateToReadingBoldCharacters: () -> Unit,
    navigateToReadingPageTitle: () -> Unit,
    navigateToReadingPageText: () -> Unit,
    navigateToReadingPageImage: () -> Unit,
    navigateToReadingPageVideo: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val readingTheme = LocalReadingTheme.current
    val fonts = LocalReadingFonts.current
    val pullToSwitchArticle = LocalPullToSwitchArticle.current
    val renderer = LocalReadingRenderer.current
    val boldCharacters = LocalReadingBoldCharacters.current

    var rendererDialogVisible by remember { mutableStateOf(false) }
    var fontsDialogVisible by remember { mutableStateOf(false) }

    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let {
                ExternalFonts(
                    context,
                    it,
                    ExternalFonts.FontType.ReadingFont,
                ).copyToInternalStorage()
                ReadingFontsPreference.External.put(context, scope)
            } ?: context.showToast("Cannot get activity result with launcher")
        }

    RYScaffold(
        containerColor =
            MaterialTheme.colorScheme.surface onLight MaterialTheme.colorScheme.inverseOnSurface,
        navigationIcon = {
            FeedbackIconButton(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = onBack,
            )
        },
        content = {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                    item {
                        DisplayText(text = stringResource(R.string.reading_settings), desc = "")
                    }

                    // Theme presets preview
                    item {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            Spacer(modifier = Modifier.width(24.dp))
                            ReadingThemePreference.values.map {
                                if (readingTheme == ReadingThemePreference.Custom || it != ReadingThemePreference.Custom) {
                                    ReadingThemePrev(selected = readingTheme, theme = it) {
                                        it.put(context, scope)
                                        it.applyTheme(context, scope)
                                    }
                                } else {
                                    Spacer(modifier = Modifier.width(150.dp))
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Spacer(modifier = Modifier.width((24 - 8).dp))
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }

                    // General
                    item {
                        Subtitle(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            text = stringResource(R.string.general),
                        )
                        SettingItem(
                            title = stringResource(R.string.content_renderer),
                            desc = renderer.toDesc(context),
                            onClick = { rendererDialogVisible = true },
                        ) {}
                        SettingItem(
                            title = stringResource(R.string.bold_characters),
                            separatedActions = renderer == ReadingRendererPreference.WebView,
                            enabled = renderer == ReadingRendererPreference.WebView,
                            desc =
                                if (renderer == ReadingRendererPreference.WebView) null
                                else stringResource(R.string.only_available_on_webview),
                            onClick = navigateToReadingBoldCharacters,
                        ) {
                            if (renderer == ReadingRendererPreference.WebView) {
                                RYSwitch(
                                    enable = renderer == ReadingRendererPreference.WebView,
                                    activated = boldCharacters.value,
                                ) {
                                    (!boldCharacters).put(context, scope)
                                }
                            }
                        }
                        SettingItem(
                            title = stringResource(R.string.reading_fonts),
                            desc = fonts.toDesc(context),
                            onClick = { fontsDialogVisible = true },
                        ) {}
                        SettingItem(
                            title = stringResource(id = R.string.pull_to_switch_article),
                            onClick = { pullToSwitchArticle.toggle(context, scope) },
                        ) {
                            RYSwitch(
                                activated = pullToSwitchArticle.value,
                                onClick = { pullToSwitchArticle.toggle(context, scope) },
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }

                    // Typography & media
                    item {
                        Subtitle(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            text = stringResource(R.string.advanced),
                        )
                        SettingItem(
                            title = stringResource(R.string.text),
                            desc = stringResource(R.string.text_desc),
                            icon = Icons.AutoMirrored.Rounded.Segment,
                            onClick = navigateToReadingPageText,
                        ) {}
                        SettingItem(
                            title = stringResource(R.string.subhead),
                            desc = stringResource(R.string.subheads_desc),
                            icon = Icons.Rounded.Title,
                            onClick = navigateToReadingPageTitle,
                        ) {}
                        SettingItem(
                            title = stringResource(R.string.images),
                            desc = stringResource(R.string.images_desc),
                            icon = Icons.Outlined.Image,
                            onClick = navigateToReadingPageImage,
                        ) {}
                    }

                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                        Spacer(
                            modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars)
                        )
                    }
                }
            }
        },
    )

    RadioDialog(
        visible = rendererDialogVisible,
        title = stringResource(R.string.content_renderer),
        options =
            ReadingRendererPreference.values.map {
                RadioDialogOption(
                    text = it.toDesc(context),
                    selected = it == renderer,
                ) {
                    it.put(context, scope)
                }
            },
    ) {
        rendererDialogVisible = false
    }

    RadioDialog(
        visible = fontsDialogVisible,
        title = stringResource(R.string.reading_fonts),
        options =
            ReadingFontsPreference.values.map {
                RadioDialogOption(
                    text = it.toDesc(context),
                    style = TextStyle(fontFamily = it.asFontFamily(context)),
                    selected = it == fonts,
                ) {
                    if (it.value == ReadingFontsPreference.External.value) {
                        launcher.launch(arrayOf(MimeType.FONT))
                    } else {
                        it.put(context, scope)
                    }
                }
            },
    ) {
        fontsDialogVisible = false
    }
}
