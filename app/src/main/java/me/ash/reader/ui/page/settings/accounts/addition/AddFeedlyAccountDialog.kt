package me.ash.reader.ui.page.settings.accounts.addition

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import me.ash.reader.R
import me.ash.reader.domain.service.FeedlyAuthState
import me.ash.reader.infrastructure.rss.provider.feedly.FeedlyAPI
import me.ash.reader.ui.component.base.RYDialog
import me.ash.reader.ui.ext.collectAsStateValue
import me.ash.reader.ui.ext.openOrbixCustomTab

@Composable
fun AddFeedlyAccountDialog(
    onBack: () -> Unit,
    onNavigateToAccountDetails: (Int) -> Unit,
    viewModel: AdditionViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState = viewModel.additionUiState.collectAsStateValue()
    val authState = viewModel.feedlyAuthState.collectAsStateValue()
    val colorScheme = MaterialTheme.colorScheme
    var handledSuccessId by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(uiState.addFeedlyAccountDialogVisible, authState) {
        if (!uiState.addFeedlyAccountDialogVisible) return@LaunchedEffect
        val state = authState
        if (state is FeedlyAuthState.Success) {
            val accountId = state.account.id
            if (handledSuccessId != accountId) {
                handledSuccessId = accountId
                viewModel.hideAddFeedlyAccountDialog()
                onBack()
                accountId?.let { onNavigateToAccountDetails(it) }
            }
        }
    }

    val launchSignIn: () -> Unit = {
        viewModel.startFeedlyAuth()
        context.openOrbixCustomTab(
            url = FeedlyAPI.buildAuthUrl(),
            toolbarColor = colorScheme.surfaceContainerLow,
            iconTintColor = colorScheme.onSurface,
            dividerColor = colorScheme.outlineVariant,
        )
    }

    RYDialog(
        modifier = Modifier.padding(horizontal = 44.dp),
        visible = uiState.addFeedlyAccountDialogVisible,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        onDismissRequest = { viewModel.hideAddFeedlyAccountDialog() },
        icon = {
            if (authState is FeedlyAuthState.Processing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            } else {
                Icon(
                    modifier = Modifier.size(24.dp),
                    painter = painterResource(id = R.drawable.ic_feedly),
                    contentDescription = stringResource(R.string.feedly),
                )
            }
        },
        title = {
            Text(
                text = stringResource(R.string.feedly),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.feedly_sign_in_desc),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                when (authState) {
                    is FeedlyAuthState.WaitingForCallback -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = stringResource(R.string.feedly_waiting))
                    }

                    is FeedlyAuthState.Processing -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = stringResource(R.string.feedly_processing))
                    }

                    is FeedlyAuthState.Error -> {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = authState.message,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    else -> Unit
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        },
        confirmButton = {
            TextButton(
                enabled = authState !is FeedlyAuthState.Processing,
                onClick = launchSignIn,
            ) {
                Text(
                    stringResource(
                        if (authState is FeedlyAuthState.Error) R.string.feedly_retry
                        else R.string.feedly_sign_in
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = { viewModel.hideAddFeedlyAccountDialog() }) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
