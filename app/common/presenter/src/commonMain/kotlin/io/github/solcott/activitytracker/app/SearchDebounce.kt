package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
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

/**
 * The results of [search] for [query], whole rather than a page at a time, a moment after typing pauses ([SEARCH_DEBOUNCE]), restarted by a
 * new [query] or one of [keys]: empty for a blank [query], and null while the search is on its way and after it failed, so a screen says No
 * results only for an answer.
 */
@Composable
fun <T> rememberSearchResults(query: String, vararg keys: Any?, search: suspend (query: String) -> List<T>): List<T>? {
    val latestSearch by rememberUpdatedState(search)
    val results by
        produceState<List<T>?>(emptyList(), query, *keys) {
            value = if (query.isEmpty()) emptyList() else null
            if (query.isEmpty()) return@produceState
            delay(SEARCH_DEBOUNCE)
            value = runSuspendCatching { latestSearch(query) }.getOrNull()
        }
    return results
}

/** A [rememberDebouncedSearch]: what the last search that finished answered, null when none is asked, and whether one is on its way. */
class DebouncedSearch<T>(val answer: T?, val searching: Boolean)

/**
 * [search] for [query], a moment after typing pauses ([SEARCH_DEBOUNCE]), restarted by a new [query] or one of [keys], for a box that shows
 * its last answer and a spinner while the next is on its way. A null [query] asks nothing and drops the answer. The answer is retained, and
 * [search] puts a failure in it: it isn't expected to throw.
 */
@Composable
fun <T> rememberDebouncedSearch(query: String?, vararg keys: Any?, search: suspend (query: String) -> T): DebouncedSearch<T> {
    val latestSearch by rememberUpdatedState(search)
    var answer by rememberRetained { mutableStateOf<T?>(null) }
    var searching by rememberRetained { mutableStateOf(false) }
    LaunchedEffect(query, *keys) {
        if (query == null) {
            answer = null
            // A search this cancelled never got to say it was over.
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(SEARCH_DEBOUNCE)
        answer = latestSearch(query)
        searching = false
    }
    return DebouncedSearch(answer, searching)
}
