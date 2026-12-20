package me.ash.reader.domain.service

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import com.rometools.rome.feed.synd.SyndFeed
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Date
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import me.ash.reader.R
import me.ash.reader.domain.data.SyncLogger
import me.ash.reader.domain.model.account.Account
import me.ash.reader.domain.model.account.AccountType
import me.ash.reader.domain.model.account.security.FeedlySecurityKey
import me.ash.reader.domain.model.article.Article
import me.ash.reader.domain.model.feed.Feed
import me.ash.reader.domain.model.group.Group
import me.ash.reader.domain.repository.ArticleDao
import me.ash.reader.domain.repository.FeedDao
import me.ash.reader.domain.repository.GroupDao
import me.ash.reader.infrastructure.android.NotificationHelper
import me.ash.reader.infrastructure.di.DefaultDispatcher
import me.ash.reader.infrastructure.di.IODispatcher
import me.ash.reader.infrastructure.di.MainDispatcher
import me.ash.reader.infrastructure.exception.FeedlyAPIException
import me.ash.reader.infrastructure.html.Readability
import me.ash.reader.infrastructure.rss.RssHelper
import me.ash.reader.infrastructure.rss.provider.feedly.FeedlyAPI
import me.ash.reader.infrastructure.rss.provider.feedly.FeedlyDTO
import me.ash.reader.infrastructure.rss.provider.feedly.FeedlyOutbox
import me.ash.reader.infrastructure.rss.provider.feedly.FeedlyPendingOp
import me.ash.reader.ui.ext.decodeHTML
import me.ash.reader.ui.ext.dollarLast
import me.ash.reader.ui.ext.getDefaultGroupId
import me.ash.reader.ui.ext.isFuture
import me.ash.reader.ui.ext.spacerDollar
import timber.log.Timber

private const val TAG = "FeedlyRssService"

private const val SYNC_PREFS = "feedly_sync_prefs"
private const val KEY_LAST_SYNC_PREFIX = "last_sync_"
private const val KEY_LAST_READ_MARKER_PREFIX = "last_read_marker_"

private const val INITIAL_NEW_PAGES = 3
private const val INCREMENTAL_NEW_PAGES = 2
private const val UNREAD_PAGES = 5
private const val SAVED_PAGES = 3
private const val EXTRA_FEED_PAGES = 2

private const val NEWER_THAN_BUFFER_MS = 5 * 60 * 1000L

class FeedlyRssService
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val articleDao: ArticleDao,
    private val feedDao: FeedDao,
    private val rssHelper: RssHelper,
    private val notificationHelper: NotificationHelper,
    private val groupDao: GroupDao,
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
    @MainDispatcher private val mainDispatcher: CoroutineDispatcher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
    private val workManager: WorkManager,
    private val accountService: AccountService,
    private val outbox: FeedlyOutbox,
    private val syncLogger: SyncLogger,
) :
    AbstractRssRepository(
        articleDao,
        groupDao,
        feedDao,
        workManager,
        rssHelper,
        notificationHelper,
        ioDispatcher,
        defaultDispatcher,
        accountService,
    ) {

    override val importSubscription: Boolean = false
    override val addSubscription: Boolean = true
    override val moveSubscription: Boolean = true
    override val deleteSubscription: Boolean = true
    override val updateSubscription: Boolean = true

    private fun getFeedlyAPI(accountId: Int = accountService.getCurrentAccountId()): FeedlyAPI =
        FeedlyAPI.getInstance(
            context = context,
            accountId = accountId,
            accountService = accountService,
        )

    private fun remoteIdOf(dbId: String): String = dbId.dollarLast()

    private fun dbId(accountId: Int, remoteId: String): String = accountId.spacerDollar(remoteId)

    private fun Long.toEpochMs(): Long =
        if (this in 1..9_999_999_999L) this * 1000L else this

    private fun isSystemCategory(category: FeedlyDTO.Category?): Boolean {
        val id = category?.id
        if (id.isNullOrBlank()) return true
        val lastSegment = id.substringAfterLast('/')
        return lastSegment.startsWith("global.")
    }

    private fun isSystemCategoryId(id: String?): Boolean {
        if (id.isNullOrBlank()) return true
        return id.substringAfterLast('/').startsWith("global.")
    }

    private suspend fun resolveFeedlyAccount(account: Account): Account? {
        if (account.id != null) {
            return accountService.getAccountById(account.id) ?: account
        }
        val accounts =
            accountService
                .getAccounts()
                .first()
                .filter { it.type.id == AccountType.Feedly.id }
        return accounts.firstOrNull { it.securityKey == account.securityKey }
            ?: accounts.lastOrNull()
    }

    override suspend fun validCredentials(account: Account): Boolean {
        val resolved = resolveFeedlyAccount(account) ?: return false
        val accountId = resolved.id ?: return false
        try {
            val api = getFeedlyAPI(accountId)
            val userId = api.ensureUserId()
            val profile = api.getProfile()
            val displayName =
                listOfNotNull(
                        profile.givenName?.takeIf { it.isNotBlank() },
                        profile.familyName?.takeIf { it.isNotBlank() },
                    )
                    .joinToString(" ")
                    .takeIf { it.isNotBlank() }
                    ?: profile.email?.takeIf { it.isNotBlank() }
                    ?: resolved.name
            accountService.update(accountId) {
                val existingKey = FeedlySecurityKey(securityKey)
                val updatedKey =
                    FeedlySecurityKey(
                        accessToken = existingKey.accessToken,
                        refreshToken = existingKey.refreshToken,
                        userId = existingKey.userId ?: userId,
                        expiresAt = existingKey.expiresAt,
                    )
                copy(name = displayName, securityKey = updatedKey.toString())
            }
            return true
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Feedly credential check failed for account, trying direct request")
        }
        return try {
            val key = FeedlySecurityKey(resolved.securityKey)
            val token = key.accessToken?.takeIf { it.isNotBlank() } ?: return false
            FeedlyAPI.fetchProfile(context, token)
            true
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Feedly credential fallback failed")
            false
        }
    }

    override suspend fun clearAuthorization() {
        FeedlyAPI.clearInstance()
    }

    override suspend fun subscribe(
        feedLink: String,
        searchedFeed: SyndFeed,
        groupId: String,
        isNotification: Boolean,
        isFullContent: Boolean,
        isBrowser: Boolean,
    ) {
        val accountId = accountService.getCurrentAccountId()
        val api = getFeedlyAPI(accountId)
        val remoteFeedId = if (feedLink.startsWith("feed/")) feedLink else "feed/$feedLink"
        val title = searchedFeed.title?.decodeHTML()?.takeIf { it.isNotBlank() }
        val categories = categoryForGroup(accountId, groupId)?.let { listOf(it) }
        api.addSubscription(id = remoteFeedId, title = title, categories = categories)

        val group =
            groupDao.queryById(groupId)
                ?: Group(
                        id = groupId,
                        name = context.getString(R.string.defaults),
                        accountId = accountId,
                    )
                    .also { groupDao.insertOrUpdate(listOf(it)) }
        val feedDbId = dbId(accountId, remoteFeedId)
        val feed =
            Feed(
                id = feedDbId,
                name = title ?: context.getString(R.string.empty),
                url = feedLink,
                groupId = group.id,
                accountId = accountId,
                icon = searchedFeed.icon?.link,
                isNotification = isNotification,
                isFullContent = isFullContent,
                isBrowser = isBrowser,
            )
        if (feedDao.queryById(feedDbId) == null) {
            feedDao.insert(feed)
        } else {
            feedDao.insertOrUpdate(listOf(feed))
        }
        doSyncOneTime(accountId = accountId, feedId = feedDbId)
    }

    override suspend fun addGroup(destFeed: Feed?, newGroupName: String): String {
        val accountId = accountService.getCurrentAccountId()
        val api = getFeedlyAPI(accountId)
        val userId = api.ensureUserId()
        val created = api.createCategory(newGroupName)
        val remoteCategoryId =
            created?.id?.takeIf { it.isNotBlank() } ?: "user/$userId/category/$newGroupName"
        val id = dbId(accountId, remoteCategoryId)
        val group = Group(id = id, name = newGroupName, accountId = accountId)
        if (groupDao.queryById(id) == null) {
            groupDao.insert(group)
        } else {
            groupDao.update(group)
        }
        return id
    }

    override suspend fun renameGroup(group: Group) {
        val accountId = accountService.getCurrentAccountId()
        getFeedlyAPI(accountId).updateCategory(remoteIdOf(group.id), group.name)
        super.renameGroup(group)
    }

    override suspend fun moveFeed(originGroupId: String, feed: Feed) {
        val accountId = accountService.getCurrentAccountId()
        val api = getFeedlyAPI(accountId)
        val categories =
            if (feed.groupId == accountId.getDefaultGroupId()) {
                emptyList()
            } else {
                val group = groupDao.queryById(feed.groupId)
                val label = group?.name ?: remoteIdOf(feed.groupId).substringAfterLast('/')
                listOf(FeedlyDTO.Category(id = remoteIdOf(feed.groupId), label = label))
            }
        api.addSubscription(id = remoteIdOf(feed.id), title = null, categories = categories)
        super.moveFeed(originGroupId, feed)
    }

    override suspend fun renameFeed(feed: Feed) {
        val accountId = accountService.getCurrentAccountId()
        getFeedlyAPI(accountId).addSubscription(id = remoteIdOf(feed.id), title = feed.name)
        super.renameFeed(feed)
    }

    override suspend fun changeFeedUrl(feed: Feed) {
        throw FeedlyAPIException("Unsupported")
    }

    override suspend fun deleteGroup(group: Group, onlyDeleteNoStarred: Boolean?) {
        val accountId = accountService.getCurrentAccountId()
        val api = getFeedlyAPI(accountId)
        val feeds = feedDao.queryByGroupId(accountId, group.id)
        feeds.forEach { feed ->
            api.deleteSubscription(remoteIdOf(feed.id))
            super.deleteFeed(feed, false)
        }
        if (group.id != accountId.getDefaultGroupId()) {
            val remoteCategoryId = remoteIdOf(group.id)
            if (remoteCategoryId.startsWith("user/")) {
                api.deleteCategory(remoteCategoryId)
            }
        }
        super.deleteGroup(group, false)
    }

    override suspend fun deleteFeed(feed: Feed, onlyDeleteNoStarred: Boolean?) {
        val accountId = accountService.getCurrentAccountId()
        getFeedlyAPI(accountId).deleteSubscription(remoteIdOf(feed.id))
        super.deleteFeed(feed, false)
    }

    private suspend fun categoryForGroup(
        accountId: Int,
        groupId: String,
    ): FeedlyDTO.Category? {
        if (groupId == accountId.getDefaultGroupId()) return null
        val remoteCategoryId = remoteIdOf(groupId)
        val label = groupDao.queryById(groupId)?.name ?: remoteCategoryId.substringAfterLast('/')
        return FeedlyDTO.Category(id = remoteCategoryId, label = label)
    }

    override suspend fun sync(
        accountId: Int,
        feedId: String?,
        groupId: String?,
    ): ListenableWorker.Result {
        val preTime = System.currentTimeMillis()
        val preDate = Date(preTime)
        return try {
            val account = accountService.getAccountById(accountId)
                ?: error("cannot find account")
            check(account.type.id == AccountType.Feedly.id) { "account type is invalid" }

            val api = getFeedlyAPI(accountId)
            val userId = api.ensureUserId()
            val prefs = context.getSharedPreferences(SYNC_PREFS, Context.MODE_PRIVATE)

            // 0. Flush pending local mutations first
            flushOutbox(accountId, api)

            // 1. Groups and subscriptions
            val subscriptions = api.getSubscriptions().filter { !it.id.isNullOrBlank() }
            val categories = api.getCategories().filter { !isSystemCategory(it) }

            val defaultGroup =
                Group(
                    id = accountId.getDefaultGroupId(),
                    name = context.getString(R.string.defaults),
                    accountId = accountId,
                )
            groupDao.insertOrUpdate(listOf(defaultGroup))

            val remoteGroups = LinkedHashMap<String, Group>()
            categories.forEach { category ->
                val categoryId = category.id?.takeIf { it.isNotBlank() } ?: return@forEach
                val label =
                    category.label?.takeIf { it.isNotBlank() }
                        ?: categoryId.substringAfterLast('/')
                val gid = dbId(accountId, categoryId)
                remoteGroups[gid] = Group(id = gid, name = label, accountId = accountId)
            }

            val remoteFeedIds = mutableSetOf<String>()
            val remoteFeeds = mutableListOf<Feed>()
            subscriptions.forEach { sub ->
                val remoteFeedId = sub.id?.takeIf { it.isNotBlank() } ?: return@forEach
                val feedUrl =
                    remoteFeedId.removePrefix("feed/").takeIf { it.isNotBlank() }
                        ?: sub.website?.takeIf { it.isNotBlank() }
                        ?: return@forEach
                val subCategory =
                    sub.categories.orEmpty().firstOrNull { !isSystemCategory(it) }
                val groupId =
                    if (subCategory != null && !subCategory.id.isNullOrBlank()) {
                        val categoryId = subCategory.id!!
                        val label =
                            subCategory.label?.takeIf { it.isNotBlank() }
                                ?: categoryId.substringAfterLast('/')
                        val gid = dbId(accountId, categoryId)
                        remoteGroups.putIfAbsent(
                            gid,
                            Group(id = gid, name = label, accountId = accountId),
                        )
                        gid
                    } else {
                        defaultGroup.id
                    }
                val feedDbId = dbId(accountId, remoteFeedId)
                remoteFeedIds.add(feedDbId)
                remoteFeeds.add(
                    Feed(
                        id = feedDbId,
                        name =
                            (sub.title ?: sub.website ?: feedUrl).decodeHTML()
                                ?: context.getString(R.string.empty),
                        url = feedUrl,
                        groupId = groupId,
                        accountId = accountId,
                        icon =
                            sub.iconUrl?.takeIf { it.isNotBlank() }
                                ?: sub.visualUrl?.takeIf { it.isNotBlank() },
                    )
                )
            }

            groupDao.insertOrUpdate(remoteGroups.values.toList())
            feedDao.insertOrUpdate(remoteFeeds.distinctBy { it.id })

            // 2. Local metadata snapshot
            val localAllItems = articleDao.queryMetadataAll(accountId)
            val localUnreadIds =
                localAllItems.filter { it.isUnread }.map { remoteIdOf(it.id) }.toSet()
            val localStarredIds =
                localAllItems.filter { it.isStarred }.map { remoteIdOf(it.id) }.toSet()
            val localItemIds = localAllItems.map { remoteIdOf(it.id) }.toSet()
            val localReadIds = localItemIds - localUnreadIds

            // 3. Remote id sets
            val lastSync = prefs.getLong(KEY_LAST_SYNC_PREFIX + accountId, 0L)

            val unreadResult =
                fetchStreamIds(
                    api = api,
                    streamId = "user/$userId/category/global.all",
                    maxPages = UNREAD_PAGES,
                    unreadOnly = true,
                )
            val unreadIds = unreadResult.first
            val unreadComplete = unreadResult.second

            val savedResult =
                fetchStreamIds(
                    api = api,
                    streamId = "user/$userId/tag/global.saved",
                    maxPages = SAVED_PAGES,
                )
            val savedIds = savedResult.first
            val savedComplete = savedResult.second

            val newResult =
                fetchStreamIds(
                    api = api,
                    streamId = "user/$userId/category/global.all",
                    maxPages = if (lastSync > 0L) INCREMENTAL_NEW_PAGES else INITIAL_NEW_PAGES,
                    newerThan =
                        if (lastSync > 0L) (lastSync - NEWER_THAN_BUFFER_MS).coerceAtLeast(0L)
                        else null,
                )
            val newIds = newResult.first

            val extraFeedIds =
                if (feedId != null) {
                    fetchStreamIds(
                            api = api,
                            streamId = remoteIdOf(feedId),
                            maxPages = EXTRA_FEED_PAGES,
                            unreadOnly = true,
                        )
                        .first
                } else {
                    emptySet()
                }

            // 4. Apply read/unread state
            if (unreadComplete) {
                val toBeRead = localUnreadIds - unreadIds
                if (toBeRead.isNotEmpty()) {
                    markReadLocal(accountId, toBeRead, isUnread = false)
                }
                val toBeUnread = localReadIds.intersect(unreadIds)
                if (toBeUnread.isNotEmpty()) {
                    markReadLocal(accountId, toBeUnread, isUnread = true)
                }
            } else {
                val lastMarker = prefs.getLong(KEY_LAST_READ_MARKER_PREFIX + accountId, 0L)
                try {
                    val markers = api.getMarkersRead(lastMarker)
                    val markerReadIds =
                        markers.entries.orEmpty().filter { it.isNotBlank() }.toSet()
                    if (markerReadIds.isNotEmpty()) {
                        markReadLocal(accountId, markerReadIds, isUnread = false)
                    }
                    val markerUnreadIds =
                        markers.unread.orEmpty().filter { it.isNotBlank() }.toSet()
                    if (markerUnreadIds.isNotEmpty()) {
                        markReadLocal(accountId, markerUnreadIds, isUnread = true)
                    }
                    markers.feeds.orEmpty().forEach { marker ->
                        val feedRemoteId = marker.id?.takeIf { it.isNotBlank() } ?: return@forEach
                        val asOf = marker.asOf ?: return@forEach
                        articleDao.markAllAsReadByFeedId(
                            accountId = accountId,
                            feedId = dbId(accountId, feedRemoteId),
                            isUnread = false,
                            before = Date(asOf),
                        )
                    }
                    markers.categories.orEmpty().forEach { marker ->
                        val categoryId = marker.id?.takeIf { it.isNotBlank() } ?: return@forEach
                        val asOf = marker.asOf ?: return@forEach
                        if (isSystemCategoryId(categoryId)) {
                            articleDao.markAllAsRead(accountId, false, Date(asOf))
                        } else {
                            articleDao.markAllAsReadByGroupId(
                                accountId = accountId,
                                groupId = dbId(accountId, categoryId),
                                isUnread = false,
                                before = Date(asOf),
                            )
                        }
                    }
                    prefs.edit()
                        .putLong(KEY_LAST_READ_MARKER_PREFIX + accountId, preTime)
                        .apply()
                } catch (e: Exception) {
                    Timber.tag(TAG).w(e, "Feedly markers/reads fallback failed")
                }
            }

            // 5. Apply saved state
            val toBeStarred = localItemIds.intersect(savedIds) - localStarredIds
            if (toBeStarred.isNotEmpty()) {
                markStarredLocal(accountId, toBeStarred, isStarred = true)
            }
            if (savedComplete) {
                val toBeUnstarred = localStarredIds - savedIds
                if (toBeUnstarred.isNotEmpty()) {
                    markStarredLocal(accountId, toBeUnstarred, isStarred = false)
                }
            }

            // 6. Fetch and insert unseen entries
            val toFetch = (newIds + unreadIds + savedIds + extraFeedIds) - localItemIds
            if (toFetch.isNotEmpty()) {
                val fetchedEntries = mutableListOf<FeedlyDTO.Entry>()
                toFetch.toList().chunked(1000).forEach { ids ->
                    fetchedEntries.addAll(api.getEntries(ids))
                }
                val articles =
                    fetchedEntries
                        .mapNotNull { entry ->
                            val entryId = entry.id?.takeIf { it.isNotBlank() }
                                ?: return@mapNotNull null
                            val streamId = entry.origin?.streamId?.takeIf { it.isNotBlank() }
                                ?: return@mapNotNull null
                            val localFeedId = dbId(accountId, streamId)
                            if (localFeedId !in remoteFeedIds) return@mapNotNull null
                            val raw =
                                entry.content?.content ?: entry.summary?.content ?: ""
                            val link =
                                entry.canonical?.firstOrNull()?.href?.takeIf { it.isNotBlank() }
                                    ?: entry.alternate?.firstOrNull()?.href?.takeIf {
                                        it.isNotBlank()
                                    }
                                    ?: entry.origin?.htmlUrl.orEmpty()
                            val dateValue = entry.crawled ?: entry.published ?: entry.updated
                            val date =
                                dateValue
                                    ?.let { Date(it.toEpochMs()) }
                                    ?.takeIf { !it.isFuture(preDate) } ?: preDate
                            val updateValue = entry.crawled ?: entry.updated
                            val isUnread =
                                if (unreadComplete) {
                                    entryId in unreadIds
                                } else {
                                    entryId in unreadIds ||
                                        (entry.unread?.toBooleanStrictOrNull() ?: true)
                                }
                            val isStarred =
                                if (savedComplete) {
                                    entryId in savedIds
                                } else {
                                    entryId in savedIds ||
                                        entry.tags.orEmpty().any {
                                            it.id?.endsWith("global.saved") == true
                                        }
                                }
                            Article(
                                id = dbId(accountId, entryId),
                                date = date,
                                title =
                                    entry.title.decodeHTML()
                                        ?: context.getString(R.string.empty),
                                author = entry.author,
                                rawDescription = raw,
                                shortDescription =
                                    Readability.parseToText(raw, link).take(280),
                                img =
                                    entry.visual?.url?.takeIf { it.isNotBlank() }
                                        ?: rssHelper.findThumbnail(raw),
                                link = link,
                                feedId = localFeedId,
                                accountId = accountId,
                                isUnread = isUnread,
                                isStarred = isStarred,
                                updateAt = updateValue?.let { Date(it.toEpochMs()) } ?: preDate,
                            )
                        }
                        .distinctBy { it.id }

                if (articles.isNotEmpty()) {
                    val notificationFeeds =
                        feedDao.queryNotificationEnabled(accountId).associateBy { it.id }
                    val articlesToNotify = mutableListOf<Article>()
                    articles.chunked(500).forEach { chunk ->
                        articleDao.insertOnConflictIgnore(*chunk.toTypedArray())
                        articlesToNotify.addAll(
                            chunk.filter {
                                it.isUnread && notificationFeeds.containsKey(it.feedId)
                            }
                        )
                    }
                    articlesToNotify.groupBy { it.feedId }.forEach { (fid, list) ->
                        notificationFeeds[fid]?.let { feed ->
                            notificationHelper.notify(feed, list)
                        }
                    }
                }
            }

            // 7. Re-apply remaining pending local mutations so local wins
            applyPendingLocally(accountId, outbox.peek(accountId))

            // 8. Remove orphaned groups and feeds (keep those with starred articles)
            val remoteGroupIds = remoteGroups.keys + defaultGroup.id
            groupDao.queryAll(accountId).forEach { localGroup ->
                if (localGroup.id !in remoteGroupIds) {
                    super.deleteGroup(localGroup, true)
                }
            }
            feedDao.queryAll(accountId).forEach { localFeed ->
                if (localFeed.id !in remoteFeedIds) {
                    super.deleteFeed(localFeed, true)
                }
            }

            accountService.update(accountId) { copy(updateAt = Date()) }
            prefs.edit().putLong(KEY_LAST_SYNC_PREFIX + accountId, preTime).apply()
            Timber.tag(TAG).i("Feedly sync completed in ${System.currentTimeMillis() - preTime}ms")
            ListenableWorker.Result.success()
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Feedly sync failed: ${e.message}")
            runCatching { syncLogger.log(e) }
            ListenableWorker.Result.retry()
        }
    }

    private suspend fun fetchStreamIds(
        api: FeedlyAPI,
        streamId: String,
        maxPages: Int,
        count: Int = 1000,
        newerThan: Long? = null,
        unreadOnly: Boolean? = null,
    ): Pair<Set<String>, Boolean> {
        val ids = LinkedHashSet<String>()
        var continuation: String? = null
        var pages = 0
        var complete = false
        while (pages < maxPages) {
            val result =
                api.getStreamIds(
                    streamId = streamId,
                    count = count,
                    newerThan = newerThan,
                    unreadOnly = unreadOnly,
                    continuation = continuation,
                )
            result.ids?.let { ids.addAll(it) }
            pages++
            continuation = result.continuation?.takeIf { it.isNotBlank() }
            if (continuation == null) {
                complete = true
                break
            }
            if (result.ids.isNullOrEmpty()) {
                break
            }
        }
        return ids to complete
    }

    private fun markReadLocal(accountId: Int, remoteIds: Set<String>, isUnread: Boolean) {
        remoteIds
            .map { dbId(accountId, it) }
            .chunked(500)
            .forEach { chunk -> articleDao.markAsReadByIdSet(accountId, chunk.toSet(), isUnread) }
    }

    private fun markStarredLocal(accountId: Int, remoteIds: Set<String>, isStarred: Boolean) {
        remoteIds
            .map { dbId(accountId, it) }
            .chunked(500)
            .forEach { chunk ->
                articleDao.markAsStarredByIdSet(accountId, chunk.toSet(), isStarred)
            }
    }

    private suspend fun flushOutbox(accountId: Int, api: FeedlyAPI) {
        val pending = outbox.peek(accountId)
        if (pending.isEmpty()) return
        val delivered = mutableSetOf<String>()
        for (op in pending) {
            try {
                sendOp(api, op)
                delivered.add(op.id)
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "Feedly outbox flush stopped at ${op.type}")
                break
            }
        }
        outbox.removeDelivered(accountId, delivered)
    }

    private suspend fun sendOp(api: FeedlyAPI, op: FeedlyPendingOp) {
        when (op.type) {
            FeedlyPendingOp.TYPE_ENTRIES_READ -> {
                val action = op.action ?: "markAsRead"
                op.ids.chunked(500).forEach { api.markEntries(action, it) }
            }
            FeedlyPendingOp.TYPE_ENTRIES_SAVED -> {
                val action = op.action ?: "markAsSaved"
                op.ids.chunked(500).forEach { api.markEntries(action, it) }
            }
            FeedlyPendingOp.TYPE_FEEDS_READ -> {
                val asOf = op.asOf ?: System.currentTimeMillis()
                op.ids.chunked(500).forEach { api.markFeedsRead(it, asOf) }
            }
            FeedlyPendingOp.TYPE_CATEGORIES_READ -> {
                val asOf = op.asOf ?: System.currentTimeMillis()
                op.ids.chunked(500).forEach { api.markCategoriesRead(it, asOf) }
            }
        }
    }

    private suspend fun pushOrQueue(
        accountId: Int,
        api: FeedlyAPI,
        ops: List<FeedlyPendingOp>,
    ) {
        if (ops.isEmpty()) return
        var failed = false
        for (op in ops) {
            if (failed) {
                outbox.append(accountId, op)
                continue
            }
            try {
                sendOp(api, op)
            } catch (e: Exception) {
                failed = true
                Timber.tag(TAG).w(e, "Feedly request failed; queueing ${op.type}")
                outbox.append(accountId, op)
            }
        }
    }

    private suspend fun applyPendingLocally(accountId: Int, pending: List<FeedlyPendingOp>) {
        for (op in pending) {
            when (op.type) {
                FeedlyPendingOp.TYPE_ENTRIES_READ -> {
                    val isUnread = op.action == "keepUnread"
                    val ids = op.ids.map { dbId(accountId, it) }.toSet()
                    if (ids.isNotEmpty()) {
                        articleDao.markAsReadByIdSet(accountId, ids, isUnread)
                    }
                }
                FeedlyPendingOp.TYPE_ENTRIES_SAVED -> {
                    val isStarred = op.action != "markAsUnsaved"
                    val ids = op.ids.map { dbId(accountId, it) }.toSet()
                    if (ids.isNotEmpty()) {
                        articleDao.markAsStarredByIdSet(accountId, ids, isStarred)
                    }
                }
                FeedlyPendingOp.TYPE_FEEDS_READ -> {
                    val before = Date(op.asOf ?: Long.MAX_VALUE)
                    op.ids.forEach { remoteFeedId ->
                        articleDao.markAllAsReadByFeedId(
                            accountId = accountId,
                            feedId = dbId(accountId, remoteFeedId),
                            isUnread = false,
                            before = before,
                        )
                    }
                }
                FeedlyPendingOp.TYPE_CATEGORIES_READ -> {
                    val before = Date(op.asOf ?: Long.MAX_VALUE)
                    op.ids.forEach { remoteCategoryId ->
                        if (isSystemCategoryId(remoteCategoryId)) {
                            articleDao.markAllAsRead(accountId, false, before)
                        } else {
                            articleDao.markAllAsReadByGroupId(
                                accountId = accountId,
                                groupId = dbId(accountId, remoteCategoryId),
                                isUnread = false,
                                before = before,
                            )
                        }
                    }
                }
            }
        }
    }

    override suspend fun markAsRead(
        groupId: String?,
        feedId: String?,
        articleId: String?,
        before: Date?,
        isUnread: Boolean,
    ) {
        val accountId = accountService.getCurrentAccountId()
        val api = getFeedlyAPI(accountId)
        val asOf = before?.time ?: System.currentTimeMillis()
        val ops = mutableListOf<FeedlyPendingOp>()

        if (!isUnread) {
            when {
                groupId != null -> {
                    if (groupId == accountId.getDefaultGroupId()) {
                        val feedIds =
                            feedDao.queryByGroupId(accountId, groupId).map { remoteIdOf(it.id) }
                        if (feedIds.isNotEmpty()) {
                            ops.add(
                                FeedlyPendingOp(
                                    type = FeedlyPendingOp.TYPE_FEEDS_READ,
                                    action = "markAsRead",
                                    ids = feedIds,
                                    asOf = asOf,
                                )
                            )
                        }
                    } else {
                        val remoteCategoryId = remoteIdOf(groupId)
                        if (remoteCategoryId.startsWith("user/")) {
                            ops.add(
                                FeedlyPendingOp(
                                    type = FeedlyPendingOp.TYPE_CATEGORIES_READ,
                                    action = "markAsRead",
                                    ids = listOf(remoteCategoryId),
                                    asOf = asOf,
                                )
                            )
                        } else {
                            val feedIds =
                                feedDao.queryByGroupId(accountId, groupId).map {
                                    remoteIdOf(it.id)
                                }
                            if (feedIds.isNotEmpty()) {
                                ops.add(
                                    FeedlyPendingOp(
                                        type = FeedlyPendingOp.TYPE_FEEDS_READ,
                                        action = "markAsRead",
                                        ids = feedIds,
                                        asOf = asOf,
                                    )
                                )
                            }
                        }
                    }
                }
                feedId != null -> {
                    ops.add(
                        FeedlyPendingOp(
                            type = FeedlyPendingOp.TYPE_FEEDS_READ,
                            action = "markAsRead",
                            ids = listOf(remoteIdOf(feedId)),
                            asOf = asOf,
                        )
                    )
                }
                articleId != null -> {
                    ops.add(
                        FeedlyPendingOp(
                            type = FeedlyPendingOp.TYPE_ENTRIES_READ,
                            action = "markAsRead",
                            ids = listOf(remoteIdOf(articleId)),
                        )
                    )
                }
                else -> {
                    val userId = runCatching { api.ensureUserId() }.getOrNull()
                    if (!userId.isNullOrBlank()) {
                        ops.add(
                            FeedlyPendingOp(
                                type = FeedlyPendingOp.TYPE_CATEGORIES_READ,
                                action = "markAsRead",
                                ids = listOf("user/$userId/category/global.all"),
                                asOf = asOf,
                            )
                        )
                    } else {
                        val feedIds = feedDao.queryAll(accountId).map { remoteIdOf(it.id) }
                        if (feedIds.isNotEmpty()) {
                            ops.add(
                                FeedlyPendingOp(
                                    type = FeedlyPendingOp.TYPE_FEEDS_READ,
                                    action = "markAsRead",
                                    ids = feedIds,
                                    asOf = asOf,
                                )
                            )
                        }
                    }
                }
            }
        } else {
            val targetRemoteIds: List<String> =
                when {
                    groupId != null -> {
                        val metas =
                            if (before == null) {
                                articleDao.queryMetadataByGroupIdWhenIsUnread(
                                    accountId,
                                    groupId,
                                    false,
                                )
                            } else {
                                articleDao.queryMetadataByGroupIdWhenIsUnread(
                                    accountId,
                                    groupId,
                                    false,
                                    before,
                                )
                            }
                        metas.map { remoteIdOf(it.id) }
                    }
                    feedId != null -> {
                        val metas =
                            if (before == null) {
                                articleDao.queryMetadataByFeedId(accountId, feedId, false)
                            } else {
                                articleDao.queryMetadataByFeedId(
                                    accountId,
                                    feedId,
                                    false,
                                    before,
                                )
                            }
                        metas.map { remoteIdOf(it.id) }
                    }
                    articleId != null -> listOf(remoteIdOf(articleId))
                    else -> {
                        val metas =
                            if (before == null) {
                                articleDao.queryMetadataAll(accountId, false)
                            } else {
                                articleDao.queryMetadataAll(accountId, false, before)
                            }
                        metas.map { remoteIdOf(it.id) }
                    }
                }
            if (targetRemoteIds.isNotEmpty()) {
                ops.add(
                    FeedlyPendingOp(
                        type = FeedlyPendingOp.TYPE_ENTRIES_READ,
                        action = "keepUnread",
                        ids = targetRemoteIds,
                    )
                )
            }
        }

        super.markAsRead(groupId, feedId, articleId, before, isUnread)
        pushOrQueue(accountId, api, ops)
    }

    override suspend fun markAsStarred(articleId: String, isStarred: Boolean) {
        super.markAsStarred(articleId, isStarred)
        val accountId = accountService.getCurrentAccountId()
        val api = getFeedlyAPI(accountId)
        val op =
            FeedlyPendingOp(
                type = FeedlyPendingOp.TYPE_ENTRIES_SAVED,
                action = if (isStarred) "markAsSaved" else "markAsUnsaved",
                ids = listOf(remoteIdOf(articleId)),
            )
        pushOrQueue(accountId, api, listOf(op))
    }

    override suspend fun syncReadStatus(articleIds: Set<String>, isUnread: Boolean): Set<String> {
        if (articleIds.isEmpty()) return emptySet()
        val accountId = accountService.getCurrentAccountId()
        val api = getFeedlyAPI(accountId)
        val action = if (isUnread) "keepUnread" else "markAsRead"
        val ops =
            articleIds
                .map { remoteIdOf(it) }
                .chunked(500)
                .map { FeedlyPendingOp(type = FeedlyPendingOp.TYPE_ENTRIES_READ, action = action, ids = it) }
        var failed = false
        for (op in ops) {
            if (failed) {
                outbox.append(accountId, op)
                continue
            }
            try {
                sendOp(api, op)
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "Feedly syncReadStatus failed; queueing remaining")
                failed = true
                outbox.append(accountId, op)
            }
        }
        return articleIds
    }
}
