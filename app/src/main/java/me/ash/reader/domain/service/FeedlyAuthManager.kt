package me.ash.reader.domain.service

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.ash.reader.R
import me.ash.reader.domain.model.account.Account
import me.ash.reader.domain.model.account.AccountType
import me.ash.reader.domain.model.account.security.FeedlySecurityKey
import me.ash.reader.infrastructure.di.ApplicationScope
import me.ash.reader.infrastructure.di.IODispatcher
import me.ash.reader.infrastructure.exception.FeedlyAPIException
import me.ash.reader.infrastructure.rss.provider.feedly.FeedlyAPI
import me.ash.reader.infrastructure.rss.provider.feedly.FeedlyDTO
import timber.log.Timber

sealed interface FeedlyAuthState {
    data object Idle : FeedlyAuthState

    data object WaitingForCallback : FeedlyAuthState

    data object Processing : FeedlyAuthState

    data class Success(val account: Account) : FeedlyAuthState

    data class Error(val message: String) : FeedlyAuthState
}

@Singleton
class FeedlyAuthManager
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val accountService: AccountService,
    private val rssService: RssService,
    @ApplicationScope private val scope: CoroutineScope,
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    private val prefs = context.getSharedPreferences("feedly_auth_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow<FeedlyAuthState>(FeedlyAuthState.Idle)
    val state: StateFlow<FeedlyAuthState> = _state.asStateFlow()

    private var lastHandledCode: String? = null

    fun startAuth() {
        prefs.edit().remove(KEY_PENDING_REAUTH_ACCOUNT_ID).apply()
        lastHandledCode = null
        _state.value = FeedlyAuthState.WaitingForCallback
    }

    fun startReauth(accountId: Int) {
        prefs.edit().putInt(KEY_PENDING_REAUTH_ACCOUNT_ID, accountId).apply()
        lastHandledCode = null
        _state.value = FeedlyAuthState.WaitingForCallback
    }

    fun reset() {
        prefs.edit().remove(KEY_PENDING_REAUTH_ACCOUNT_ID).apply()
        _state.value = FeedlyAuthState.Idle
    }

    fun consume() {
        _state.value = FeedlyAuthState.Idle
    }

    fun resetIfFinished() {
        val current = _state.value
        if (current is FeedlyAuthState.Success || current is FeedlyAuthState.Error) {
            reset()
        }
    }

    fun handleRedirect(uri: Uri?): Boolean {
        if (uri == null || !FeedlyAPI.isRedirectUri(uri)) return false
        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            _state.value =
                FeedlyAuthState.Error(
                    uri.getQueryParameter("error_description")?.takeIf { it.isNotBlank() } ?: error
                )
            return true
        }
        val code = uri.getQueryParameter("code")
        if (code.isNullOrBlank()) {
            _state.value = FeedlyAuthState.Error("Feedly did not return an authorization code")
            return true
        }
        if (code == lastHandledCode && _state.value !is FeedlyAuthState.WaitingForCallback) {
            return true
        }
        lastHandledCode = code
        _state.value = FeedlyAuthState.Processing
        val pendingReauthId = prefs.getInt(KEY_PENDING_REAUTH_ACCOUNT_ID, -1).takeIf { it != -1 }
        scope.launch(ioDispatcher) {
            try {
                val token = FeedlyAPI.exchangeAuthorizationCode(context, code)
                val accessToken = token.accessToken?.takeIf { it.isNotBlank() }
                    ?: throw FeedlyAPIException("Feedly did not return an access token")
                val refreshToken = token.refreshToken?.takeIf { it.isNotBlank() }
                val expiresAt = token.expiresIn?.let { System.currentTimeMillis() + it * 1000L }
                val profile = runCatching { FeedlyAPI.fetchProfile(context, accessToken) }.getOrNull()
                val userId = token.id?.takeIf { it.isNotBlank() } ?: profile?.id
                val securityKey =
                    FeedlySecurityKey(
                            accessToken = accessToken,
                            refreshToken = refreshToken,
                            userId = userId,
                            expiresAt = expiresAt,
                        )
                        .toString()
                val account =
                    if (pendingReauthId != null) {
                        val existing =
                            accountService.getAccountById(pendingReauthId)
                                ?: throw FeedlyAPIException("Feedly account no longer exists")
                        val updated =
                            existing.copy(
                                name = buildName(profile, existing.name),
                                securityKey = securityKey,
                            )
                        accountService.update(updated)
                        FeedlyAPI.clearInstance(pendingReauthId)
                        prefs.edit().remove(KEY_PENDING_REAUTH_ACCOUNT_ID).apply()
                        updated
                    } else {
                        val added =
                            accountService.addAccount(
                                Account(
                                    type = AccountType.Feedly,
                                    name = buildName(profile, context.getString(R.string.feedly)),
                                    securityKey = securityKey,
                                )
                            )
                        added
                    }
                val accountId = account.id!!
                rssService.get(AccountType.Feedly.id).doSyncOneTime(accountId = accountId)
                _state.value = FeedlyAuthState.Success(account)
            } catch (e: Exception) {
                Timber.tag("FeedlyAuth").e(e, "Feedly authorization failed")
                _state.value =
                    FeedlyAuthState.Error(e.message?.takeIf { it.isNotBlank() } ?: "Feedly sign-in failed")
            }
        }
        return true
    }

    private fun buildName(profile: FeedlyDTO.Profile?, fallback: String): String {
        val fullName =
            listOfNotNull(
                    profile?.givenName?.takeIf { it.isNotBlank() },
                    profile?.familyName?.takeIf { it.isNotBlank() },
                )
                .joinToString(" ")
                .trim()
        return fullName.ifBlank {
            profile?.email?.takeIf { it.isNotBlank() } ?: fallback
        }
    }

    companion object {
        private const val KEY_PENDING_REAUTH_ACCOUNT_ID = "pending_reauth_account_id"
    }
}
