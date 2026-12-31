package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.boards.BoardChoice
import io.github.solcott.activitytracker.app.boards.BoardLeader
import io.github.solcott.activitytracker.app.boards.RankBoardTexts
import io.github.solcott.activitytracker.app.boards.RankBoards
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.sites.RegularsMeta
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.RegularsPeriod
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRegularEntry
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.pagedStateOf

/**
 * The Regulars board of the active site at [uri] (sites/site-regulars), titled [name] (its current name, loaded, when null: opened by link,
 * ui/deep-links): athletes by how many visits they have there, counted as [kind]'s visits ("31 dives" at a dive site, "31 visits" at a
 * summit or pass). Like [name], [kind] only says how the board was reached, so a link leaves it out and the board counts dives. [sport]
 * narrows a venue's board to one activity sport (sites/venues), as its page's sport choice did; a link leaves it out and counts every
 * sport.
 */
@CircuitSerializable(SessionScope::class)
data class SiteRegularsScreen(val uri: String, val name: String? = null, val kind: String? = null, val sport: String? = null) : Screen

@Immutable
data class SiteRegularsState(
    val name: String,
    /** The site's kind, which words the counts; a dive site's when the board was opened by link. */
    val kind: String = SiteKind.DIVE,
    /** A [RegularsPeriod] value: the window the board counts. */
    val period: String = RegularsPeriod.ALL_TIME,
    /** A [LeaderboardScope] value. */
    val scope: String = LeaderboardScope.EVERYONE,
    /**
     * The board's entries, most visits first, a page at a time, with the viewer's own entry as its meta; a new choice starts from nothing.
     */
    val entries: PagedState<SiteRegularEntry, RegularsMeta> = pagedStateOf(),
    /** The viewer's own entry, shown apart from [entries] when it isn't among them; null when they aren't on the board. */
    val viewerEntry: SiteRegularEntry? = null,
    val eventSink: (SiteRegularsEvent) -> Unit = {},
) : CircuitUiState {
    val periodChoice: BoardChoice
        get() = SiteRegularsTexts.period(period)

    val scopeChoice: BoardChoice
        get() = RankBoardTexts.scope(scope)

    /** [entry]'s count, worded for the site's [kind]: "31 dives", or "31 visits" at a summit or pass. */
    fun visits(entry: SiteRegularEntry): AppText = SiteRegularsTexts.visits(entry.visits, kind)

    /** The winner's band, the top regular; null while the board lists no one. */
    val leader: BoardLeader?
        get() {
            val first = entries.items.firstOrNull() ?: return null
            return BoardLeader.of(
                first.rank,
                first.athlete,
                SiteRegularsTexts.reached(first),
                visits(first),
                isOwn(first),
                figure = AppText.whole(first.visits),
                unit = SiteRegularsTexts.visitsUnit(first.visits, kind),
            )
        }

    /** What the board says with no one on it, worded for the site's [kind]. */
    val empty: AppText
        get() = SiteRegularsTexts.empty(kind)

    /** Whether [entry]'s rank is drawn in the accent colour: the top regular alone. */
    fun accents(entry: SiteRegularEntry): Boolean = entry.rank == 1

    /** Whether [entry] is the viewer's own, marked as theirs wherever it shows. */
    fun isOwn(entry: SiteRegularEntry): Boolean = RankBoards.isOwn(entries.meta?.viewer?.athlete, viewerEntry?.athlete, entry.athlete)
}

sealed interface SiteRegularsEvent {
    data object Back : SiteRegularsEvent

    /** Shows the board for [period], a [RegularsPeriod] value, from its first page. */
    data class PeriodChanged(val period: String) : SiteRegularsEvent

    /** Shows the board for [scope], a [LeaderboardScope] value, from its first page. */
    data class ScopeChanged(val scope: String) : SiteRegularsEvent

    /** Loads the next page; ignored while a page is loading or when there are no more. */
    data object LoadMore : SiteRegularsEvent

    /** Tries the page that failed to load again. */
    data object Retry : SiteRegularsEvent

    /** Opens an entry's diver's profile. */
    data class OpenAthlete(val did: Did) : SiteRegularsEvent
}
