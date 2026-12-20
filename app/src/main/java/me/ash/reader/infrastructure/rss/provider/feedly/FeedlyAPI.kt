package me.ash.reader.infrastructure.rss.provider.feedly

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.ash.reader.domain.model.account.security.FeedlySecurityKey
import me.ash.reader.domain.service.AccountService
import me.ash.reader.infrastructure.di.UserAgentInterceptor
import me.ash.reader.infrastructure.di.USER_AGENT_STRING
import me.ash.reader.infrastructure.di.cachingHttpClient
import me.ash.reader.infrastructure.exception.FeedlyAPIException
import me.ash.reader.infrastructure.rss.provider.ProviderAPI
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.executeAsync
import okio.IOException
import timber.log.Timber

data class FeedlyTokenState(
    val accessToken: String,
    val refreshToken: String?,
    val userId: String?,
    val expiresAt: Long?,
)

class FeedlyAPI
private constructor(
    context: Context,
    private val accountId: Int,
    private val accountService: AccountService,
) : ProviderAPI(context, null) {

    private val appContext: Context = context.applicationContext

    @Volatile private var tokenState: FeedlyTokenState? = null
    private val refreshMutex = Mutex()

    private suspend fun requireTokenState(): FeedlyTokenState {
        tokenState?.let { return it }
        val account = accountService.getAccountById(accountId)
            ?: throw FeedlyAPIException("Feedly account not found")
        val key = FeedlySecurityKey(account.securityKey)
        return FeedlyTokenState(
                accessToken = key.accessToken.orEmpty(),
                refreshToken = key.refreshToken,
                userId = key.userId,
                expiresAt = key.expiresAt,
            )
            .also { tokenState = it }
    }

    private suspend fun persistToken(state: FeedlyTokenState) {
        tokenState = state
        accountService.update(accountId) {
            val existing = FeedlySecurityKey(securityKey)
            val updatedKey =
                FeedlySecurityKey(
                    accessToken = state.accessToken,
                    refreshToken = state.refreshToken ?: existing.refreshToken,
                    userId = state.userId ?: existing.userId,
                    expiresAt = state.expiresAt,
                )
            copy(securityKey = updatedKey.toString())
        }
    }

    private suspend fun validAccessToken(staleToken: String? = null): String {
        val current = requireTokenState()
        val now = System.currentTimeMillis()
        val expiresSoon = current.expiresAt?.let { it - now < REFRESH_BUFFER_MS } ?: false
        val isStale = staleToken != null && staleToken == current.accessToken
        if (current.accessToken.isNotBlank() && !expiresSoon && !isStale) {
            return current.accessToken
        }
        return refreshMutex.withLock {
            val latest = requireTokenState()
            val latestNow = System.currentTimeMillis()
            val latestExpiresSoon =
                latest.expiresAt?.let { it - latestNow < REFRESH_BUFFER_MS } ?: false
            val latestIsStale = staleToken != null && staleToken == latest.accessToken
            if (latest.accessToken.isNotBlank() && !latestExpiresSoon && !latestIsStale) {
                return@withLock latest.accessToken
            }
            val refreshToken = latest.refreshToken?.takeIf { it.isNotBlank() }
                ?: throw FeedlyAPIException("Feedly session expired, please sign in again")
            val token =
                executeTokenRequest(
                    client = client,
                    gson = gson,
                    request =
                        FeedlyDTO.TokenRequest(
                            grantType = "refresh_token",
                            clientId = CLIENT_ID,
                            clientSecret = CLIENT_SECRET,
                            refreshToken = refreshToken,
                        ),
                )
            val accessToken = token.accessToken?.takeIf { it.isNotBlank() }
                ?: throw FeedlyAPIException("Feedly did not return an access token")
            val newState =
                FeedlyTokenState(
                    accessToken = accessToken,
                    refreshToken = token.refreshToken?.takeIf { it.isNotBlank() } ?: refreshToken,
                    userId = token.id?.takeIf { it.isNotBlank() } ?: latest.userId,
                    expiresAt =
                        token.expiresIn?.let { System.currentTimeMillis() + it * 1000L },
                )
            persistToken(newState)
            newState.accessToken
        }
    }

    private suspend fun executeAuthenticated(requestBuilder: (String) -> Request): String {
        val token = validAccessToken()
        val first = executeRequest(client, requestBuilder(token))
        if (first.first == 401) {
            val refreshedToken = validAccessToken(staleToken = token)
            if (refreshedToken == token) {
                throw FeedlyAPIException("Feedly authorization failed")
            }
            val retried = executeRequest(client, requestBuilder(refreshedToken))
            checkResponse(retried)
            return retried.second
        }
        checkResponse(first)
        return first.second
    }

    private fun checkResponse(result: Pair<Int, String>) {
        val (code, body) = result
        if (code in 200..299) return
        val message = parseErrorMessage(gson, body) ?: "Feedly request failed ($code)"
        throw FeedlyAPIException(if (code == 401) "Feedly authorization failed: $message" else message)
    }

    private fun buildUrl(
        segments: List<String>,
        query: List<Pair<String, String?>> = emptyList(),
    ): HttpUrl {
        val builder = BASE_URL.toHttpUrl().newBuilder()
        segments.forEach { builder.addPathSegment(it) }
        query.forEach { (name, value) -> if (value != null) builder.addQueryParameter(name, value) }
        return builder.build()
    }

    private fun getRaw(url: HttpUrl, token: String? = null): Request =
        Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT_STRING)
            .apply { if (token != null) header("Authorization", "OAuth $token") }
            .get()
            .build()

    private fun postJsonRaw(url: HttpUrl, json: String, token: String? = null): Request =
        Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT_STRING)
            .apply { if (token != null) header("Authorization", "OAuth $token") }
            .post(json.toRequestBody(JSON_MEDIA_TYPE))
            .build()

    private fun deleteRaw(url: HttpUrl, token: String): Request =
        Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT_STRING)
            .header("Authorization", "OAuth $token")
            .delete()
            .build()

    private inline fun <reified T> parseJson(body: String): T =
        gson.fromJson(body, object : TypeToken<T>() {}.type)

    suspend fun ensureUserId(): String {
        val state = requireTokenState()
        state.userId?.takeIf { it.isNotBlank() }?.let {
            return it
        }
        val profile = getProfile()
        val userId = profile.id?.takeIf { it.isNotBlank() }
            ?: throw FeedlyAPIException("Feedly profile did not include a user id")
        persistToken(state.copy(userId = userId))
        return userId
    }

    suspend fun getProfile(): FeedlyDTO.Profile {
        val url = buildUrl(listOf("profile"))
        val body = executeAuthenticated { getRaw(url, it) }
        return parseJson(body)
    }

    suspend fun getCategories(): List<FeedlyDTO.Category> {
        val url = buildUrl(listOf("categories"))
        val body = executeAuthenticated { getRaw(url, it) }
        if (body.isBlank()) return emptyList()
        return runCatching { parseJson<List<FeedlyDTO.Category>>(body) }.getOrDefault(emptyList())
            ?: emptyList()
    }

    suspend fun createCategory(label: String): FeedlyDTO.Category? {
        val url = buildUrl(listOf("categories"))
        val body =
            executeAuthenticated {
                postJsonRaw(url, gson.toJson(FeedlyDTO.CategoryRequest(label)), it)
            }
        if (body.isNotBlank()) {
            val created =
                runCatching { parseJson<FeedlyDTO.Category>(body) }.getOrNull()
            if (!created?.id.isNullOrBlank()) return created
        }
        return runCatching { getCategories().firstOrNull { it.label == label } }.getOrNull()
    }

    suspend fun updateCategory(id: String, label: String) {
        val url = buildUrl(listOf("categories", id))
        executeAuthenticated {
            postJsonRaw(url, gson.toJson(FeedlyDTO.CategoryRequest(label)), it)
        }
    }

    suspend fun deleteCategory(id: String) {
        val url = buildUrl(listOf("categories", id))
        executeAuthenticated { deleteRaw(url, it) }
    }

    suspend fun getSubscriptions(): List<FeedlyDTO.Subscription> {
        val url = buildUrl(listOf("subscriptions"))
        val body = executeAuthenticated { getRaw(url, it) }
        if (body.isBlank()) return emptyList()
        return runCatching { parseJson<List<FeedlyDTO.Subscription>>(body) }
            .getOrDefault(emptyList()) ?: emptyList()
    }

    suspend fun addSubscription(
        id: String,
        title: String? = null,
        categories: List<FeedlyDTO.Category>? = null,
    ) {
        val url = buildUrl(listOf("subscriptions"))
        val body =
            FeedlyDTO.SubscriptionRequest(
                id = id,
                title = title?.takeIf { it.isNotBlank() },
                categories = categories,
            )
        executeAuthenticated { postJsonRaw(url, gson.toJson(body), it) }
    }

    suspend fun deleteSubscription(id: String) {
        val url = buildUrl(listOf("subscriptions", id))
        executeAuthenticated { deleteRaw(url, it) }
    }

    suspend fun getStreamIds(
        streamId: String,
        count: Int = 1000,
        newerThan: Long? = null,
        unreadOnly: Boolean? = null,
        continuation: String? = null,
    ): FeedlyDTO.StreamIds {
        val url =
            buildUrl(
                listOf("streams", "ids"),
                listOf(
                    "streamId" to streamId,
                    "count" to count.toString(),
                    "newerThan" to newerThan?.toString(),
                    "unreadOnly" to unreadOnly?.toString(),
                    "continuation" to continuation,
                ),
            )
        val body = executeAuthenticated { getRaw(url, it) }
        if (body.isBlank()) return FeedlyDTO.StreamIds()
        return parseJson(body)
    }

    suspend fun getEntries(ids: List<String>): List<FeedlyDTO.Entry> {
        if (ids.isEmpty()) return emptyList()
        val url = buildUrl(listOf("entries", ".mget"))
        val body =
            executeAuthenticated {
                postJsonRaw(url, gson.toJson(FeedlyDTO.IdList(ids)), it)
            }
        if (body.isBlank()) return emptyList()
        return runCatching { parseJson<List<FeedlyDTO.Entry>>(body) }
            .getOrDefault(emptyList()) ?: emptyList()
    }

    suspend fun getMarkersRead(newerThan: Long): FeedlyDTO.MarkersRead {
        val url =
            buildUrl(listOf("markers", "reads"), listOf("newerThan" to newerThan.toString()))
        val body = executeAuthenticated { getRaw(url, it) }
        if (body.isBlank()) return FeedlyDTO.MarkersRead()
        return parseJson(body)
    }

    suspend fun getMarkersTags(): FeedlyDTO.TaggedEntries {
        val url = buildUrl(listOf("markers", "tags"))
        val body = executeAuthenticated { getRaw(url, it) }
        if (body.isBlank()) return FeedlyDTO.TaggedEntries()
        return parseJson(body)
    }

    suspend fun markEntries(action: String, entryIds: List<String>) {
        if (entryIds.isEmpty()) return
        val url = buildUrl(listOf("markers"))
        val body = FeedlyDTO.EntriesMarkerRequest(action = action, entryIds = entryIds)
        executeAuthenticated { postJsonRaw(url, gson.toJson(body), it) }
    }

    suspend fun markFeedsRead(feedIds: List<String>, asOf: Long) {
        if (feedIds.isEmpty()) return
        val url = buildUrl(listOf("markers"))
        val body = FeedlyDTO.FeedsMarkerRequest(action = "markAsRead", feedIds = feedIds, asOf = asOf)
        executeAuthenticated { postJsonRaw(url, gson.toJson(body), it) }
    }

    suspend fun markCategoriesRead(categoryIds: List<String>, asOf: Long) {
        if (categoryIds.isEmpty()) return
        val url = buildUrl(listOf("markers"))
        val body =
            FeedlyDTO.CategoriesMarkerRequest(
                action = "markAsRead",
                categoryIds = categoryIds,
                asOf = asOf,
            )
        executeAuthenticated { postJsonRaw(url, gson.toJson(body), it) }
    }

    companion object {
        private const val BASE_URL = "https://cloud.feedly.com/v3/"
        private const val CLIENT_ID = "palabre"
        private const val CLIENT_SECRET = "FE01H48LRK62325VQVGYOZ24YFZL"
        private const val REDIRECT_URI = "palabre://feedlyauth"
        private const val SCOPE = "https://cloud.feedly.com/subscriptions"
        private const val AUTH_BASE_URL = "https://cloud.feedly.com/v3/auth/auth"

        private const val REFRESH_BUFFER_MS = 5 * 60 * 1000L

        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        fun buildAuthUrl(): String =
            "$AUTH_BASE_URL?response_type=code&client_id=$CLIENT_ID" +
                "&redirect_uri=$REDIRECT_URI&scope=$SCOPE"

        fun isRedirectUri(uri: Uri?): Boolean =
            uri != null &&
                uri.scheme.equals("palabre", ignoreCase = true) &&
                uri.host.equals("feedlyauth", ignoreCase = true)

        suspend fun exchangeAuthorizationCode(context: Context, code: String): FeedlyDTO.Token {
            val client = unauthenticatedClient(context)
            return executeTokenRequest(
                client = client,
                gson = Gson(),
                request =
                    FeedlyDTO.TokenRequest(
                        grantType = "authorization_code",
                        code = code,
                        clientId = CLIENT_ID,
                        clientSecret = CLIENT_SECRET,
                        redirectUri = REDIRECT_URI,
                    ),
            )
        }

        suspend fun fetchProfile(context: Context, accessToken: String): FeedlyDTO.Profile {
            val client = unauthenticatedClient(context)
            val url = BASE_URL.toHttpUrl().newBuilder().addPathSegment("profile").build()
            val request =
                Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT_STRING)
                    .header("Authorization", "OAuth $accessToken")
                    .get()
                    .build()
            val (code, body) = executeRequest(client, request)
            if (code !in 200..299) {
                throw FeedlyAPIException(
                    parseErrorMessage(Gson(), body) ?: "Feedly request failed ($code)"
                )
            }
            return Gson().fromJson(body, FeedlyDTO.Profile::class.java)
        }

        private fun unauthenticatedClient(context: Context): OkHttpClient =
            cachingHttpClient(context = context, clientCertificateAlias = null)
                .newBuilder()
                .addNetworkInterceptor(UserAgentInterceptor)
                .build()

        private val instances: ConcurrentHashMap<Int, FeedlyAPI> = ConcurrentHashMap()

        fun getInstance(
            context: Context,
            accountId: Int,
            accountService: AccountService,
        ): FeedlyAPI =
            instances.getOrPut(accountId) {
                FeedlyAPI(
                    context = context.applicationContext,
                    accountId = accountId,
                    accountService = accountService,
                )
            }

        fun clearInstance(accountId: Int) {
            instances.remove(accountId)
        }

        fun clearInstance() {
            instances.clear()
        }

        private suspend fun executeTokenRequest(
            client: OkHttpClient,
            gson: Gson,
            request: FeedlyDTO.TokenRequest,
        ): FeedlyDTO.Token {
            val url =
                BASE_URL.toHttpUrl()
                    .newBuilder()
                    .addPathSegment("auth")
                    .addPathSegment("token")
                    .build()
            val httpRequest =
                Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT_STRING)
                    .post(gson.toJson(request).toRequestBody(JSON_MEDIA_TYPE))
                    .build()
            val (code, body) = executeRequest(client, httpRequest)
            if (code !in 200..299) {
                val message =
                    parseErrorMessage(gson, body) ?: "Feedly token request failed ($code)"
                throw FeedlyAPIException(message)
            }
            val token =
                runCatching { gson.fromJson(body, FeedlyDTO.Token::class.java) }.getOrNull()
            if (token?.accessToken.isNullOrBlank()) {
                throw FeedlyAPIException(
                    parseErrorMessage(gson, body) ?: "Feedly did not return an access token"
                )
            }
            return token!!
        }

        private suspend fun executeRequest(
            client: OkHttpClient,
            request: Request,
        ): Pair<Int, String> {
            return try {
                client.newCall(request).executeAsync().use { response ->
                    response.code to response.body.string()
                }
            } catch (e: IOException) {
                Timber.tag("FeedlyAPI").e(e, "Network error")
                throw FeedlyAPIException(e.message ?: "Feedly network error", e)
            }
        }

        private fun parseErrorMessage(gson: Gson, body: String): String? {
            if (body.isBlank()) return null
            val parsed =
                runCatching {
                        gson.fromJson(body, FeedlyDTO.ErrorResponse::class.java)
                    }
                    .getOrNull()
            parsed?.errorMessage?.takeIf { it.isNotBlank() }?.let {
                return it
            }
            parsed?.error?.takeIf { it.isNotBlank() }?.let {
                return it
            }
            return body.trim().take(300).takeIf { it.isNotBlank() }
        }
    }
}
