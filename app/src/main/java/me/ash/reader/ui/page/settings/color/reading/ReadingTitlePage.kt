package me.ash.reader.ui.page.settings.color.reading

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.ash.reader.R
import me.ash.reader.infrastructure.preference.LocalReadingSubheadBold
import me.ash.reader.infrastructure.preference.LocalReadingSubheadUpperCase
import me.ash.reader.infrastructure.preference.ReadingThemePreference
import me.ash.reader.infrastructure.preference.not
import me.ash.reader.ui.component.base.DisplayText
import me.ash.reader.ui.component.base.FeedbackIconButton
import me.ash.reader.ui.component.base.RYScaffold
import me.ash.reader.ui.component.base.RYSwitch
import me.ash.reader.ui.component.base.Subtitle
import me.ash.reader.ui.page.settings.SettingItem
import me.ash.reader.ui.theme.palette.onLight

@Composable
fun ReadingTitlePage(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val subtitleBold = LocalReadingSubheadBold.current
    val subheadUpperCase = LocalReadingSubheadUpperCase.current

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
                        DisplayText(text = stringResource(R.string.subhead), desc = "")
                    }

                    // Preview
                    item {
                        Row(
                            modifier =
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 24.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(
                                        MaterialTheme.colorScheme.inverseOnSurface onLight
                                            MaterialTheme.colorScheme.surface.copy(0.7f)
                                    )
                                    .clickable {},
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TitleAndTextPreview(showTitle = false)
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }

                    // Subhead
                    item {
                        Subtitle(
                            modifier = Modifier.padding(horizontal = 24.dp),
                            text = stringResource(R.string.subhead),
                        )
                        SettingItem(
                            title = stringResource(R.string.bold),
                            onClick = {
                                (!subtitleBold).put(context, scope)
                                ReadingThemePreference.Custom.put(context, scope)
                            },
                        ) {
                            RYSwitch(activated = subtitleBold.value) {
                                (!subtitleBold).put(context, scope)
                                ReadingThemePreference.Custom.put(context, scope)
                            }
                        }
                        SettingItem(
                            title = stringResource(R.string.upper_case),
                            onClick = {
                                (!subheadUpperCase).put(context, scope)
                                ReadingThemePreference.Custom.put(context, scope)
                            },
                        ) {
                            RYSwitch(activated = subheadUpperCase.value) {
                                (!subheadUpperCase).put(context, scope)
                                ReadingThemePreference.Custom.put(context, scope)
                            }
                        }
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
