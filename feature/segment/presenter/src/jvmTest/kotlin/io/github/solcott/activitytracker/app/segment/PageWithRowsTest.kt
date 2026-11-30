package io.github.solcott.activitytracker.app.segment

import io.github.solcott.dataresult.Origin
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

/** Name search with a surface chosen reads past pages the filter empties (segments/segment-browse). */
class PageWithRowsTest {
    private fun pages(vararg items: List<String>): suspend (String?) -> Outcome<Page<String, Unit>> = { cursor ->
        val at = cursor?.toInt() ?: 0
        Outcome.Data(Page(items[at], Unit, (at + 1).takeIf { it < items.size }?.toString()), Origin.Network)
    }

    @Test
    fun aPageWithRowsIsReturnedAsItIs() = runTest {
        val page = (pageWithRows(null, pages(listOf("a"), listOf("b"))) as Outcome.Data).data
        assertEquals(listOf("a"), page.items)
        assertEquals("1", page.next)
    }

    @Test
    fun emptyPagesAreReadPast() = runTest {
        val page = (pageWithRows(null, pages(emptyList(), emptyList(), listOf("c"), listOf("d"))) as Outcome.Data).data
        assertEquals(listOf("c"), page.items)
        assertEquals("3", page.next)
    }

    @Test
    fun theLastPageEndsTheRead() = runTest {
        val page = (pageWithRows(null, pages(emptyList(), emptyList())) as Outcome.Data).data
        assertEquals(emptyList(), page.items)
        assertEquals(null, page.next)
    }

    @Test
    fun atMostFivePagesAreRead() = runTest {
        var reads = 0
        val all = pages(*Array(8) { emptyList<String>() })
        pageWithRows(null) { cursor ->
            reads++
            all(cursor)
        }
        assertEquals(5, reads)
    }
}
