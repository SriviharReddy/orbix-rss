package me.ash.reader.ui.page.home.flow

import java.util.Date
import me.ash.reader.domain.model.article.Article
import me.ash.reader.domain.model.article.ArticleWithFeed
import me.ash.reader.domain.model.feed.Feed
import me.ash.reader.ui.page.adaptive.FlowScrollPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FlowScrollPositionTest {

    private fun articleWithFeed(id: String): ArticleWithFeed {
        val article = Article(
            id = id,
            date = Date(0L),
            title = "Title $id",
            rawDescription = "",
            shortDescription = "",
            link = "https://example.com/$id",
            feedId = "feed-1",
            accountId = 1,
        )
        val feed = Feed(
            id = "feed-1",
            name = "Feed",
            icon = null,
            url = "https://example.com/rss",
            groupId = "group-1",
            accountId = 1,
        )
        return ArticleWithFeed(article = article, feed = feed)
    }

    private fun indexed(index: Int, id: String) =
        IndexedArticle(pagingIndex = index, articleWithFeed = articleWithFeed(id))

    private val sampleRows: List<MagazineRow> = listOf(
        MagazineRow.Pair(left = indexed(0, "a1"), right = indexed(1, "a2")),
        MagazineRow.Horizontal(item = indexed(2, "a3")),
        MagazineRow.Hero(item = indexed(3, "a4")),
    )

    @Test
    fun captureFlowScrollPosition_capturesPrimaryArticleAccountingForHeader() {
        val captured = captureFlowScrollPosition(
            firstVisibleItemIndex = 1,
            firstVisibleItemScrollOffset = 120,
            rows = sampleRows,
            headerItemCount = 1,
        )

        assertEquals(1, captured.firstVisibleItemIndex)
        assertEquals(120, captured.firstVisibleItemScrollOffset)
        assertEquals("a1", captured.anchorArticleId)
    }

    @Test
    fun captureFlowScrollPosition_returnsNullAnchorWhenOnTopGutter() {
        val captured = captureFlowScrollPosition(
            firstVisibleItemIndex = 0,
            firstVisibleItemScrollOffset = 24,
            rows = sampleRows,
            headerItemCount = 1,
        )

        assertEquals(0, captured.firstVisibleItemIndex)
        assertEquals(24, captured.firstVisibleItemScrollOffset)
        assertNull(captured.anchorArticleId)
    }

    @Test
    fun resolveFlowScrollTarget_returnsNullWhenAnchorAlreadyAtExpectedIndex() {
        val saved = FlowScrollPosition(
            firstVisibleItemIndex = 2,
            firstVisibleItemScrollOffset = 88,
            anchorArticleId = "a3",
        )

        assertNull(resolveFlowScrollTarget(saved = saved, rows = sampleRows, headerItemCount = 1))
    }

    @Test
    fun resolveFlowScrollTarget_findsShiftedAnchorAfterPrependedArticles() {
        val saved = FlowScrollPosition(
            firstVisibleItemIndex = 1,
            firstVisibleItemScrollOffset = 64,
            anchorArticleId = "a3",
        )
        val shiftedRows = listOf(
            MagazineRow.Horizontal(item = indexed(0, "new1")),
            MagazineRow.Horizontal(item = indexed(1, "new2")),
        ) + sampleRows

        // "a3" was row 1 (item 2), now row 3 (item 4)
        assertEquals(4 to 64, resolveFlowScrollTarget(saved = saved, rows = shiftedRows, headerItemCount = 1))
    }

    @Test
    fun resolveFlowScrollTarget_matchesSecondArticleInPairRow() {
        val saved = FlowScrollPosition(
            firstVisibleItemIndex = 5,
            firstVisibleItemScrollOffset = 40,
            anchorArticleId = "a2",
        )

        assertEquals(1 to 40, resolveFlowScrollTarget(saved = saved, rows = sampleRows, headerItemCount = 1))
    }

    @Test
    fun resolveFlowScrollTarget_returnsNullWhenSavedMissingOrAnchorGone() {
        assertNull(resolveFlowScrollTarget(saved = null, rows = sampleRows))
        assertNull(
            resolveFlowScrollTarget(
                saved = FlowScrollPosition(firstVisibleItemIndex = 2, firstVisibleItemScrollOffset = 10, anchorArticleId = "missing"),
                rows = sampleRows,
            )
        )
    }
}
