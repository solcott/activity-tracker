package io.github.solcott.activitytracker.atproto.xrpc

/** One page of a cursor-paged XRPC list: its [items] and the cursor of the next page, if any. */
class CursorPage<out T>(val items: List<T>, val cursor: String?)

/** What [collectPagesRead] read: every page's items in order, and whether it stopped at its page limit with a cursor left unread. */
class PagesCollected<out T>(val items: List<T>, val truncated: Boolean)

/**
 * Every item of a cursor-paged XRPC list, up to [maxPages] pages: [page] reads the page at a cursor (null for the first). It stops at a
 * page without a cursor, and also at an empty page or a cursor that doesn't move, so a host that keeps answering a cursor can't loop it
 * forever.
 */
suspend fun <T> collectPages(maxPages: Int = Int.MAX_VALUE, page: suspend (cursor: String?) -> CursorPage<T>): List<T> =
    collectPagesRead(maxPages, page).items

/**
 * [collectPages], also saying whether it stopped at [maxPages] with a cursor left unread ([PagesCollected.truncated]). Stopping at an empty
 * page or a cursor that doesn't move doesn't count as truncated.
 */
suspend fun <T> collectPagesRead(maxPages: Int = Int.MAX_VALUE, page: suspend (cursor: String?) -> CursorPage<T>): PagesCollected<T> {
    val items = mutableListOf<T>()
    var cursor: String? = null
    var pages = 0
    do {
        val read = page(cursor)
        pages++
        items += read.items
        cursor = read.cursor?.takeIf { read.items.isNotEmpty() && it != cursor }
    } while (cursor != null && pages < maxPages)
    return PagesCollected(items, truncated = cursor != null)
}
