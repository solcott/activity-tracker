package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.dataresult.Outcome
import io.github.solcott.dataresult.dataOrNull
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.circuit.Paging
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlinx.coroutines.flow.flow

/**
 * A rank board's paged [entries] and the viewer's own entry apart from them (segments' leaderboards and Mayors, a dive site's Regulars).
 */
@Stable
class RankBoard<E, M>
internal constructor(private val paging: Paging<E, M>, private val viewerOf: (M) -> E?, private val athleteOf: (E) -> ProfileViewBasic) {
    /** The board's entries, a page at a time (ui/content-loading), with the viewer's own entry in its meta. */
    val entries: PagedState<E, M>
        get() = paging.state

    /** The viewer's own entry, shown apart from [entries] when it isn't among them ([viewerApart]); null when they aren't on the board. */
    val viewerEntry: E?
        get() = entries.viewerApart(viewerOf, athleteOf = { athleteOf(it).did })

    fun loadMore() = paging.loadMore()

    fun retry() = paging.retry()
}

/**
 * The board at [uri] for [filters], the board's choices: each choice is its own list, so a new one starts from nothing in the same frame
 * (another board's ranks under its heading would be wrong, not just old), and the viewer's own entry, which [viewerOf] reads from each
 * page's meta, changes with it. Entries are told apart by their [athleteOf]; [page] loads the page after a cursor.
 */
@Composable
fun <E, M> rememberRankBoard(
    uri: AtUri,
    filters: Any?,
    viewerOf: (M) -> E?,
    athleteOf: (E) -> ProfileViewBasic,
    page: suspend (cursor: String?) -> Outcome<Page<E, M>>,
): RankBoard<E, M> {
    val paging =
        key(filters) { rememberRetainedPaging(uri, idOf = { entry: E -> athleteOf(entry).did }) { cursor -> flow { emit(page(cursor)) } } }
    return RankBoard(paging, viewerOf, athleteOf)
}

/**
 * A board in brief on its place's page, its first entry and the viewer's own, which [viewerOf] reads from the page meta, made into a
 * summary by [summary]: read by [page], one entry's page, each time [keys] change while [enabled] (the place is active). Extra, as
 * [rememberRetainedExtra] is: a failed read leaves the last one shown, or none.
 */
@Composable
fun <E, M, S : Any> rememberBoardSummary(
    vararg keys: Any?,
    enabled: Boolean,
    viewerOf: (M) -> E?,
    summary: (leader: E?, viewer: E?) -> S,
    page: suspend () -> Outcome<Page<E, M>>,
): S? = rememberRetainedExtra(*keys, enabled = enabled) { page().dataOrNull()?.let { summary(it.items.firstOrNull(), viewerOf(it.meta)) } }
