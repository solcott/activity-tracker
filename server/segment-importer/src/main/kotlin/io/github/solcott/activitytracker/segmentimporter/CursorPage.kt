package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.atproto.ListRecords
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** One page of a cursor-paged listing: its [items] and the [cursor] of the next, null after the last. */
internal class CursorPage<T>(val items: List<T>, val cursor: String?)

/**
 * Every page [fetch] lists, from no cursor on, a page's items at a time: it stops after the last page or at an empty one, so a service that
 * keeps answering with a cursor and nothing in it can't keep a run going.
 */
internal fun <T> cursorPages(fetch: suspend (cursor: String?) -> CursorPage<T>): Flow<List<T>> = flow {
    var cursor: String? = null
    do {
        val page = fetch(cursor)
        if (page.items.isEmpty()) break
        emit(page.items)
        cursor = page.cursor
    } while (cursor != null)
}

/** How many records a `listRecords` page asks for: the most it allows. */
private const val RECORDS_PAGE = 100

/** Every record of [collection] in [repo] on the service account's PDS, a page at a time. */
internal fun listedRecords(clients: Clients, repo: String, collection: String): Flow<List<ListRecords.Record>> = cursorPages { cursor ->
    val page = clients.pds.query(ListRecords.method, ListRecords.Params(repo, collection, RECORDS_PAGE, cursor))
    CursorPage(page.records, page.cursor)
}
