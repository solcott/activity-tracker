package io.github.solcott.activitytracker.atproto.xrpc

/** One page of a cursor-paged XRPC list: its [items] and the cursor of the next page, if any. */
class CursorPage<out T>(val items: List<T>, val cursor: String?)

/**
 * Every item of a cursor-paged XRPC list: [page] reads the page at a cursor (null for the first). It stops at a page without a cursor, and
 * at an empty one, so a host that keeps answering a cursor can't loop it forever.
 */
suspend fun <T> collectPages(page: suspend (cursor: String?) -> CursorPage<T>): List<T> = buildList {
    var cursor: String? = null
    do {
        val next = page(cursor)
        addAll(next.items)
        cursor = next.cursor?.takeIf { next.items.isNotEmpty() }
    } while (cursor != null)
}
