package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.atproto.xrpc.CursorPage
import io.github.solcott.activitytracker.atproto.xrpc.collectPagesRead
import io.github.solcott.uistate.Page

/** What [readPages] read: every page's items in order, and whether it stopped at its page limit with a cursor left unread. */
internal class PagesRead<T>(val items: List<T>, val truncated: Boolean)

/**
 * Follows a list's cursors from its first page ([page] of a null cursor), reading at most [maxPages] pages, with [collectPagesRead]'s stop
 * rules: the last page, an empty page or a cursor that doesn't move (neither of the last two counts as [PagesRead.truncated]). For a search
 * whose pages may hold none with a cursor (a browse area), use [readArea].
 */
internal suspend fun <T> readPages(
    maxPages: Int = Int.MAX_VALUE,
    page: suspend (cursor: String?) -> Page<T, Unit>,
): PagesRead<T> {
    val read =
        collectPagesRead(maxPages) { cursor ->
            val next = page(cursor)
            CursorPage(next.items, next.next)
        }
    return PagesRead(read.items, read.truncated)
}
