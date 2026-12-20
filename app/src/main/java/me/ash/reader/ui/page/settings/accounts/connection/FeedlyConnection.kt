package me.ash.reader.ui.page.settings.accounts.connection

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import me.ash.reader.R
import me.ash.reader.domain.model.account.Account
import me.ash.reader.domain.model.account.security.FeedlySecurityKey
import me.ash.reader.domain.service.FeedlyAuthState
import me.ash.reader.infrastructure.rss.provider.feedly.FeedlyAPI
import me.ash.reader.ui.ext.collectAsStateValue
import me.ash.reader.ui.ext.openOrbixCustomTab
import me.ash.reader.ui.ext.showToast
import me.ash.reader.ui.page.settings.SettingItem
import me.ash.reader.ui.page.settings.accounts.addition.AdditionViewModel

@Composable
fun LazyItemScope.FeedlyConnection(
    account: Account,
    additionViewModel: AdditionViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val securityKey = remember(account.securityKey) { FeedlySecurityKey(account.securityKey) }
    val authState = additionViewModel.feedlyAuthState.collectAsStateValue()

    LaunchedEffect(authState) {
        when (val state = authState) {
            is FeedlyAuthState.Success -> {
                if (state.account.id == account.id) {
                    context.showToast(context.getString(R.string.feedly_reauthorized))
                }
                additionViewModel.consumeFeedlyAuthState()
            }

            is FeedlyAuthState.Error -> {
                context.showToast(state.message)
                additionViewModel.consumeFeedlyAuthState()
            }

            else -> Unit
        }
    }

    SettingItem(
        title = stringResource(R.string.feedly_user_id),
        desc = securityKey.userId ?: stringResource(R.string.feedly_connected),
        onClick = {},
    ) {}
    SettingItem(
        title = stringResource(R.string.feedly_reauthorize),
        desc = stringResource(R.string.feedly_reauthorize_desc),
        onClick = {
            account.id?.let { accountId ->
                additionViewModel.startFeedlyReauth(accountId)
                context.openOrbixCustomTab(
                    url = FeedlyAPI.buildAuthUrl(),
                    toolbarColor = colorScheme.surfaceContainerLow,
                    iconTintColor = colorScheme.onSurface,
                    dividerColor = colorScheme.outlineVariant,
                )
            }
        },
    ) {}
}
