package me.ash.reader.ui.page.settings.tips

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import me.ash.reader.R
import me.ash.reader.infrastructure.preference.LocalOpenLink
import me.ash.reader.infrastructure.preference.LocalOpenLinkSpecificBrowser
import me.ash.reader.ui.component.base.DisplayText
import me.ash.reader.ui.component.base.FeedbackIconButton
import me.ash.reader.ui.component.base.RYScaffold
import me.ash.reader.ui.component.base.Subtitle
import me.ash.reader.ui.ext.getCurrentVersion
import me.ash.reader.ui.ext.isGitHub
import me.ash.reader.ui.ext.openURL
import me.ash.reader.ui.ext.showToast
import me.ash.reader.ui.page.settings.SettingItem
import me.ash.reader.ui.theme.palette.onLight

@Composable
fun TipsAndSupportPage(
    onBack: () -> Unit,
    navigateToLicenseList: () -> Unit,
    updateViewModel: UpdateViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val openLink = LocalOpenLink.current
    val openLinkSpecificBrowser = LocalOpenLinkSpecificBrowser.current
    val currentVersion = remember { context.getCurrentVersion().toString() }
    val colorScheme = MaterialTheme.colorScheme

    RYScaffold(
        containerColor = colorScheme.surface onLight colorScheme.inverseOnSurface,
        navigationIcon = {
            FeedbackIconButton(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = colorScheme.onSurface,
                onClick = onBack,
            )
        },
        content = {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                    item {
                        DisplayText(text = stringResource(R.string.about_orbix), desc = "")
                    }
                    item {
                        Surface(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = colorScheme.surfaceContainer,
                            border =
                                BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier =
                                        Modifier.size(88.dp)
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(Color(0xFF0E1B1E)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        modifier = Modifier.size(56.dp),
                                        painter = painterResource(R.drawable.ic_orbix_mark),
                                        contentDescription = stringResource(R.string.read_you),
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = stringResource(R.string.read_you),
                                    style =
                                        MaterialTheme.typography.headlineMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                    color = colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.version_format, currentVersion),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.based_on_readyou),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                    item {
                        if (isGitHub) {
                            SettingItem(
                                title = stringResource(R.string.check_for_updates),
                                desc = stringResource(R.string.check_for_updates_desc),
                                icon = Icons.Rounded.Update,
                                onClick = {
                                    updateViewModel.checkUpdate(
                                        preProcessor = {
                                            context.showToast(
                                                context.getString(R.string.checking_updates)
                                            )
                                        },
                                        postProcessor = { hasUpdate ->
                                            if (!hasUpdate) {
                                                context.showToast(
                                                    context.getString(R.string.is_latest_version)
                                                )
                                            }
                                        },
                                    )
                                },
                            ) {}
                        }
                        SettingItem(
                            title = stringResource(R.string.source_code),
                            desc = stringResource(R.string.source_code_desc),
                            iconPainter = painterResource(R.drawable.ic_github),
                            onClick = {
                                context.openURL(
                                    context.getString(R.string.github_link),
                                    openLink,
                                    openLinkSpecificBrowser,
                                )
                            },
                        ) {}
                        SettingItem(
                            title = stringResource(R.string.report_issue),
                            desc = stringResource(R.string.report_issue_desc),
                            icon = Icons.Rounded.BugReport,
                            onClick = {
                                context.openURL(
                                    context.getString(R.string.issue_tracer_url),
                                    openLink,
                                    openLinkSpecificBrowser,
                                )
                            },
                        ) {}
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                    item {
                        Subtitle(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            text = stringResource(R.string.other),
                        )
                        SettingItem(
                            title = stringResource(R.string.open_source_licenses),
                            icon = Icons.Rounded.Balance,
                            onClick = navigateToLicenseList,
                        ) {}
                        SettingItem(
                            title = stringResource(R.string.upstream_readyou),
                            desc = stringResource(R.string.upstream_readyou_desc),
                            icon = Icons.Rounded.Code,
                            onClick = {
                                context.openURL(
                                    context.getString(R.string.upstream_github_link),
                                    openLink,
                                    openLinkSpecificBrowser,
                                )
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

    if (isGitHub) {
        UpdateDialog(updateViewModel = updateViewModel)
    }
}
