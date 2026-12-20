package me.ash.reader.ui.page.settings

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
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.util.Locale
import me.ash.reader.R
import me.ash.reader.infrastructure.preference.toDisplayName
import me.ash.reader.ui.component.base.DisplayText
import me.ash.reader.ui.component.base.FeedbackIconButton
import me.ash.reader.ui.component.base.RYScaffold
import me.ash.reader.ui.component.base.Subtitle
import me.ash.reader.ui.ext.getCurrentVersion
import me.ash.reader.ui.theme.palette.onLight

@Composable
fun SettingsPage(
    onBack: () -> Unit,
    navigateToAccounts: () -> Unit,
    navigateToColorAndStyle: () -> Unit,
    navigateToReadingStyle: () -> Unit,
    navigateToInteraction: () -> Unit,
    navigateToLanguages: () -> Unit,
    navigateToTroubleshooting: () -> Unit,
    navigateToTipsAndSupport: () -> Unit,
) {
    val context = LocalContext.current
    val currentVersion = remember { context.getCurrentVersion().toString() }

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
                        DisplayText(text = stringResource(R.string.settings), desc = "")
                    }
                    item {
                        Subtitle(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            text = stringResource(R.string.settings_section_general),
                        )
                        SelectableSettingGroupItem(
                            title = stringResource(R.string.accounts),
                            desc = stringResource(R.string.accounts_desc),
                            icon = Icons.Outlined.AccountCircle,
                            onClick = navigateToAccounts,
                        )
                        SelectableSettingGroupItem(
                            title = stringResource(R.string.color_and_style),
                            desc = stringResource(R.string.color_and_style_desc),
                            icon = Icons.Outlined.Palette,
                            onClick = navigateToColorAndStyle,
                        )
                        SelectableSettingGroupItem(
                            title = stringResource(R.string.reading_settings),
                            desc = stringResource(R.string.reading_settings_desc),
                            icon = Icons.AutoMirrored.Outlined.MenuBook,
                            onClick = navigateToReadingStyle,
                        )
                        SelectableSettingGroupItem(
                            title = stringResource(R.string.interaction),
                            desc = stringResource(R.string.interaction_desc),
                            icon = Icons.Outlined.Tune,
                            onClick = navigateToInteraction,
                        )
                        SelectableSettingGroupItem(
                            title = stringResource(R.string.languages),
                            desc = Locale.getDefault().toDisplayName(),
                            icon = Icons.Outlined.Language,
                            onClick = navigateToLanguages,
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                    item {
                        Subtitle(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            text = stringResource(R.string.settings_section_system),
                        )
                        SelectableSettingGroupItem(
                            title = stringResource(R.string.troubleshooting_orbix),
                            desc = stringResource(R.string.troubleshooting_orbix_desc),
                            icon = Icons.Outlined.BugReport,
                            onClick = navigateToTroubleshooting,
                        )
                        SelectableSettingGroupItem(
                            title = stringResource(R.string.about_orbix),
                            desc = stringResource(R.string.about_orbix_desc, currentVersion),
                            icon = Icons.Outlined.Info,
                            onClick = navigateToTipsAndSupport,
                        )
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
}
