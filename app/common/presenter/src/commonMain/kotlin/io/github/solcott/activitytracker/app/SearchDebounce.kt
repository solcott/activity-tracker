package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.OnKeyChange
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.circuit.Paging
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow

/** How long typing must pause before a search runs, so each keystroke isn't a request: every search box waits this long. */
val SEARCH_DEBOUNCE = 300.milliseconds

/**
 * Search results for [query] a page at a time ([rememberRetainedPaging]), restarted by a new [query] or one of [keys]. A new search keeps
 * the last results until its first page answers, and the first page for a typed [query] waits for typing to pause ([SEARCH_DEBOUNCE]), so
 * typing again cancels it; later pages, and a search with nothing typed, don't wait. A search whose every answer costs more may wait longer
 * ([debounce]). Nothing loads while [enabled] is false, which by default is while [query] is empty. [load] reads the page after the cursor,
 * or the first for null.
 */
@Composable
fun <T, M> rememberSearchPaging(
    query: String,
    vararg keys: Any?,
    idOf: (T) -> Any?,
    enabled: Boolean = query.isNotEmpty(),
    debounce: Duration = SEARCH_DEBOUNCE,
    load: suspend (cursor: String?) -> Outcome<Page<T, M>>,
): Paging<T, M> =
    rememberRetainedPaging(query, *keys, idOf = idOf, onKeyChange = OnKeyChange.KeepItems, enabled = enabled) { cursor ->
        flow {
            if (cursor == null && query.isNotEmpty()) delay(debounce)
            emit(load(cursor))
        }
    }
