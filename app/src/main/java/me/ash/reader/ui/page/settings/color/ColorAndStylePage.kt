package me.ash.reader.ui.page.settings.color

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import me.ash.reader.infrastructure.preference.BasicFontsPreference
import me.ash.reader.infrastructure.preference.DarkThemePreference
import me.ash.reader.infrastructure.preference.FeedsFilterBarPaddingPreference
import me.ash.reader.infrastructure.preference.FeedsFilterBarStylePreference
import me.ash.reader.infrastructure.preference.LocalBasicFonts
import me.ash.reader.infrastructure.preference.LocalDarkTheme
import me.ash.reader.infrastructure.preference.LocalFeedsFilterBarPadding
import me.ash.reader.infrastructure.preference.LocalFeedsFilterBarStyle
import me.ash.reader.infrastructure.preference.LocalFeedsGroupListExpand
import me.ash.reader.infrastructure.preference.not
import me.ash.reader.ui.component.base.DisplayText
import me.ash.reader.ui.component.base.FeedbackIconButton
import me.ash.reader.ui.component.base.RYScaffold
import me.ash.reader.ui.component.base.RYSwitch
import me.ash.reader.ui.component.base.RadioDialog
import me.ash.reader.ui.component.base.RadioDialogOption
import me.ash.reader.ui.component.base.Subtitle
import me.ash.reader.ui.component.base.TextFieldDialog
import me.ash.reader.ui.ext.ExternalFonts
import me.ash.reader.ui.ext.MimeType
import me.ash.reader.ui.ext.showToast
import me.ash.reader.ui.page.settings.SettingItem
import me.ash.reader.ui.theme.palette.onLight

@Composable
fun ColorAndStylePage(
    onBack: () -> Unit,
    navigateToDarkTheme: () -> Unit,
    navigateToFeedsPageStyle: () -> Unit,
    navigateToFlowPageStyle: () -> Unit,
    navigateToReadingPageStyle: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val darkTheme = LocalDarkTheme.current
    val darkThemeNot = !darkTheme
    val fonts = LocalBasicFonts.current
    val groupListExpand = LocalFeedsGroupListExpand.current
    val filterBarStyle = LocalFeedsFilterBarStyle.current
    val filterBarPadding = LocalFeedsFilterBarPadding.current

    var darkThemeDialogVisible by remember { mutableStateOf(false) }
    var fontsDialogVisible by remember { mutableStateOf(false) }
    var filterBarStyleDialogVisible by remember { mutableStateOf(false) }
    var filterBarPaddingDialogVisible by remember { mutableStateOf(false) }
    var filterBarPaddingValue: Int? by remember { mutableStateOf(filterBarPadding) }

    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let {
                ExternalFonts(context, it, ExternalFonts.FontType.BasicFont)
                    .copyToInternalStorage()
                BasicFontsPreference.External.put(context, scope)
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
                        DisplayText(text = stringResource(R.string.color_and_style), desc = "")
                    }
                    item {
                        Subtitle(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            text = stringResource(R.string.theme),
                        )
                        SettingItem(
                            title = stringResource(R.string.dark_theme),
                            desc = darkTheme.toDesc(context),
                            separatedActions = true,
                            onClick = { darkThemeDialogVisible = true },
                        ) {
                            RYSwitch(activated = darkTheme.isDarkTheme()) {
                                darkThemeNot.put(context, scope)
                            }
                        }
                        SettingItem(
                            title = stringResource(R.string.basic_fonts),
                            desc = fonts.toDesc(context),
                            onClick = { fontsDialogVisible = true },
                        ) {}
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                    item {
                        Subtitle(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            text = stringResource(R.string.feeds_page),
                        )
                        SettingItem(
                            title = stringResource(R.string.always_expand),
                            onClick = { (!groupListExpand).put(context, scope) },
                        ) {
                            RYSwitch(activated = groupListExpand.value) {
                                (!groupListExpand).put(context, scope)
                            }
                        }
                        SettingItem(
                            title = stringResource(R.string.style),
                            desc = filterBarStyle.toDesc(context),
                            onClick = { filterBarStyleDialogVisible = true },
                        ) {}
                        SettingItem(
                            title = stringResource(R.string.horizontal_padding),
                            desc = "${filterBarPadding}dp",
                            onClick = {
                                filterBarPaddingValue = filterBarPadding
                                filterBarPaddingDialogVisible = true
                            },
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
        visible = darkThemeDialogVisible,
        title = stringResource(R.string.dark_theme),
        options =
            DarkThemePreference.values.map {
                RadioDialogOption(
                    text = it.toDesc(context),
                    selected = it == darkTheme,
                ) {
                    it.put(context, scope)
                }
            },
    ) {
        darkThemeDialogVisible = false
    }

    RadioDialog(
        visible = fontsDialogVisible,
        title = stringResource(R.string.basic_fonts),
        options =
            BasicFontsPreference.values.map {
                RadioDialogOption(
                    text = it.toDesc(context),
                    style = TextStyle(fontFamily = it.asFontFamily(context)),
                    selected = it == fonts,
                ) {
                    if (it.value == BasicFontsPreference.External.value) {
                        launcher.launch(arrayOf(MimeType.FONT))
                    } else {
                        it.put(context, scope)
                    }
                }
            },
    ) {
        fontsDialogVisible = false
    }

    RadioDialog(
        visible = filterBarStyleDialogVisible,
        title = stringResource(R.string.style),
        options =
            FeedsFilterBarStylePreference.values.map {
                RadioDialogOption(
                    text = it.toDesc(context),
                    selected = filterBarStyle == it,
                ) {
                    it.put(context, scope)
                }
            },
    ) {
        filterBarStyleDialogVisible = false
    }

    TextFieldDialog(
        visible = filterBarPaddingDialogVisible,
        title = stringResource(R.string.horizontal_padding),
        value = (filterBarPaddingValue ?: "").toString(),
        placeholder = stringResource(R.string.value),
        onValueChange = { filterBarPaddingValue = it.filter { c -> c.isDigit() }.toIntOrNull() },
        onDismissRequest = { filterBarPaddingDialogVisible = false },
        onConfirm = {
            FeedsFilterBarPaddingPreference.put(context, scope, filterBarPaddingValue ?: 0)
            filterBarPaddingDialogVisible = false
        },
    )
}
