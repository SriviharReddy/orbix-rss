package me.ash.reader.domain.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.paging.ItemSnapshotList
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingDataEvent
import androidx.paging.PagingDataPresenter
import androidx.paging.cachedIn
import javax.inject.Inject
import kotlin.text.trim
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import me.ash.reader.domain.model.article.ArticleFlowItem
import me.ash.reader.domain.model.article.mapPagingFlowItem
import me.ash.reader.domain.service.AccountService
import me.ash.reader.domain.service.RssService
import me.ash.reader.infrastructure.android.AndroidStringsHelper
import me.ash.reader.infrastructure.di.ApplicationScope
import me.ash.reader.infrastructure.di.IODispatcher
import me.ash.reader.infrastructure.preference.SettingsProvider

class ArticlePagingListUseCase
@Inject
constructor(
    private val rssService: RssService,
    private val androidStringsHelper: AndroidStringsHelper,
    @ApplicationScope private val applicationScope: CoroutineScope,
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
    private val settingsProvider: SettingsProvider,
    private val filterStateUseCase: FilterStateUseCase,
    private val accountService: AccountService,
) {

    private val mutablePagerFlow =
        MutableStateFlow<PagerData>(
            PagerData(filterState = filterStateUseCase.filterStateFlow.value)
        )
    val pagerFlow: StateFlow<PagerData> = mutablePagerFlow

    var itemSnapshotList by
        mutableStateOf(
            ItemSnapshotList<ArticleFlowItem>(
                placeholdersBefore = 0,
                placeholdersAfter = 0,
                items = emptyList(),
            )
        )
        private set

    val pagingDataPresenter =
        object : PagingDataPresenter<ArticleFlowItem>() {
            override suspend fun presentPagingDataEvent(event: PagingDataEvent<ArticleFlowItem>) {
                itemSnapshotList = snapshot()
            }
        }

    private data class CacheContext(
        val accountId: Int?,
        val filterIndex: Int,
        val sortAscending: Boolean,
        val isStarred: Boolean,
        val isUnread: Boolean,
    )

    private class CachedCategoryPager(
        val scope: CoroutineScope,
        val flow: Flow<PagingData<ArticleFlowItem>>,
    )

    private val categoryCacheLock = Any()
    private var categoryCacheContext: CacheContext? = null
    private val categoryPagerCache =
        object : LinkedHashMap<String, CachedCategoryPager>(8, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, CachedCategoryPager>?
            ): Boolean {
                if (size > MAX_CACHED_CATEGORIES) {
                    eldest?.value?.scope?.cancel()
                    return true
                }
                return false
            }
        }

    fun categoryPagerFlow(
        groupId: String?,
        filterState: FilterState,
    ): Flow<PagingData<ArticleFlowItem>> {
        val accountId = accountService.getCurrentAccountId()
        val sortAscending =
            filterState.filter.isUnread() &&
                settingsProvider.settings.flowSortUnreadArticles.value
        val context =
            CacheContext(
                accountId = accountId,
                filterIndex = filterState.filter.index,
                sortAscending = sortAscending,
                isStarred = filterState.filter.isStarred(),
                isUnread = filterState.filter.isUnread(),
            )
        return getOrCreateCategoryPager(groupId, context)
    }

    private fun getOrCreateCategoryPager(
        groupId: String?,
        context: CacheContext,
    ): Flow<PagingData<ArticleFlowItem>> {
        val key = groupId ?: ALL_GROUP_CACHE_KEY
        synchronized(categoryCacheLock) {
            if (categoryCacheContext != context) {
                categoryPagerCache.values.forEach { it.scope.cancel() }
                categoryPagerCache.clear()
                categoryCacheContext = context
            }
            categoryPagerCache[key]?.let { return it.flow }

            val entryScope = CoroutineScope(applicationScope.coroutineContext + SupervisorJob())
            val flow =
                Pager(
                        config =
                            PagingConfig(
                                pageSize = 30,
                                initialLoadSize = 30,
                                prefetchDistance = 12,
                                enablePlaceholders = false,
                            )
                    ) {
                        rssService
                            .get()
                            .pullArticles(
                                groupId = groupId,
                                feedId = null,
                                isStarred = context.isStarred,
                                isUnread = context.isUnread,
                                sortAscending = context.sortAscending,
                            )
                    }
                    .flow
                    .map { it.mapPagingFlowItem(androidStringsHelper) }
                    .cachedIn(entryScope)
            categoryPagerCache[key] = CachedCategoryPager(scope = entryScope, flow = flow)
            return flow
        }
    }

    init {
        applicationScope.launch(ioDispatcher) {
            combine(
                filterStateUseCase.filterStateFlow,
                accountService.currentAccountIdFlow,
                settingsProvider.settingsFlow.map { it.flowSortUnreadArticles.value }.distinctUntilChanged(),
            ) { filterState, accountId, sortAscending ->
                Triple(filterState, accountId, sortAscending)
            }.collect { (filterState, accountId, sortAscending) ->
                val searchContent = filterState.searchContent
                val effectiveSortAsc = filterState.filter.isUnread() && sortAscending

                val pagerFlow =
                    if (searchContent.isNullOrBlank() && filterState.feed == null) {
                        getOrCreateCategoryPager(
                            groupId = filterState.group?.id,
                            context =
                                CacheContext(
                                    accountId = accountId,
                                    filterIndex = filterState.filter.index,
                                    sortAscending = effectiveSortAsc,
                                    isStarred = filterState.filter.isStarred(),
                                    isUnread = filterState.filter.isUnread(),
                                ),
                        )
                    } else {
                        Pager(
                                config = PagingConfig(
                                    pageSize = 30,
                                    initialLoadSize = 40,
                                    prefetchDistance = 15,
                                    enablePlaceholders = false,
                                )
                            ) {
                                if (!searchContent.isNullOrBlank()) {
                                    rssService
                                        .get()
                                        .searchArticles(
                                            content = searchContent.trim(),
                                            groupId = filterState.group?.id,
                                            feedId = filterState.feed?.id,
                                            isStarred = filterState.filter.isStarred(),
                                            isUnread = filterState.filter.isUnread(),
                                            sortAscending = sortAscending,
                                        )
                                } else {
                                    rssService
                                        .get()
                                        .pullArticles(
                                            groupId = filterState.group?.id,
                                            feedId = filterState.feed?.id,
                                            isStarred = filterState.filter.isStarred(),
                                            isUnread = filterState.filter.isUnread(),
                                            sortAscending = sortAscending,
                                        )
                                }
                            }
                            .flow
                            .map { it.mapPagingFlowItem(androidStringsHelper) }
                            .cachedIn(applicationScope)
                    }

                mutablePagerFlow.value = PagerData(pager = pagerFlow, filterState = filterState)
            }
        }
        applicationScope.launch {
            pagerFlow.collectLatest { (pager, _) ->
                pager.collectLatest { pagingDataPresenter.collectFrom(it) }
            }
        }
    }

    private companion object {
        const val ALL_GROUP_CACHE_KEY = "__all__"
        const val MAX_CACHED_CATEGORIES = 6
    }
}

data class PagerData(
    val pager: Flow<PagingData<ArticleFlowItem>> = emptyFlow(),
    val filterState: FilterState = FilterState(),
)
