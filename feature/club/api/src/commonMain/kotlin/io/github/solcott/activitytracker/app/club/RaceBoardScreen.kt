package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.boards.BoardChoice
import io.github.solcott.activitytracker.app.boards.BoardLeader
import io.github.solcott.activitytracker.app.boards.RankBoardTexts
import io.github.solcott.activitytracker.app.boards.RankBoards
import io.github.solcott.activitytracker.app.boards.RowGap
import io.github.solcott.activitytracker.app.segment.BoardFilterEvent
import io.github.solcott.activitytracker.app.segment.LeaderboardBracketTexts
import io.github.solcott.activitytracker.app.segment.SegmentBoardTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.RaceEntry
import io.github.solcott.activitytracker.lexicon.app.RaceFinish
import io.github.solcott.activitytracker.lexicon.app.RaceViewerState
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.pagedStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * A race's board (segments/race-boards, design 2A): the event [rkey] of the club [club] (its DID), titled [name], its event's name, loaded
 * when null (opened by link, ui/deep-links).
 */
@CircuitSerializable(SessionScope::class)
data class RaceBoardScreen(val club: String, val rkey: String, val name: String? = null) : Screen {
    /** The race's event, as the AppView names it. */
    val uri: AtUri
        get() = AtUri.of(Did(club), Nsid.CALENDAR_EVENT, rkey)
}

/** What each page of a race board carries beside its entries: the viewer's own choice and finish, and the board types. */
@Immutable
data class RaceBoardMeta(
    val viewer: RaceViewerState? = null,
    /** The board type served; null when there are no finishes to list. */
    val board: String? = null,
    /** The types the viewer may choose, most finishes first. */
    val boards: ImmutableList<String> = persistentListOf(),
)

/**
 * A race board's choices (segments/race-boards): the segment board's, without a date range, since the race's window is the range. The
 * holder that owns it fills [eventSink], with the segment board's own events.
 */
@Immutable
data class RaceBoardFilterFields(
    /** The board type shown (a `SegmentBoard` value), as the AppView served it. */
    val board: String? = null,
    /** The types the viewer may choose; a menu when there are two or more. */
    val boards: ImmutableList<String> = persistentListOf(),
    /** A [LeaderboardScope] value. */
    val scope: String = LeaderboardScope.EVERYONE,
    val ageGroup: String? = null,
    val weightClass: String? = null,
    val gender: String? = null,
    val eventSink: (BoardFilterEvent) -> Unit = {},
) {
    /** The choice of board type, or null unless the race lists two or more. */
    val typeChoice: BoardChoice?
        get() = SegmentBoardTexts.type(board, boards)

    val scopeChoice: BoardChoice
        get() = RankBoardTexts.scope(scope)

    val ageGroupChoice: BoardChoice
        get() = LeaderboardBracketTexts.ageGroup(ageGroup)

    val genderChoice: BoardChoice
        get() = LeaderboardBracketTexts.gender(gender)

    /** The weight classes in [units], the viewer's. */
    fun weightClassChoice(units: UnitSystem): BoardChoice = LeaderboardBracketTexts.weightClass(weightClass, units)
}

@Immutable
data class RaceBoardState(
    val name: String,
    val filters: RaceBoardFilterFields = RaceBoardFilterFields(),
    /** The chosen board's racers, fastest first, a page at a time (ui/content-loading); a new filter starts from nothing. */
    val entries: PagedState<RaceEntry, RaceBoardMeta> = pagedStateOf(),
    val viewerDid: String = "",
    /** Whether the viewer is shown on the race's results, as they last chose here or the AppView said. */
    val shown: Boolean = false,
    /** Whether their choice is on its way. */
    val choosing: Boolean = false,
    /** Whether the last choice was refused for the session's scope. */
    val refused: Boolean = false,
    /** Why the last choice failed for any other reason; null once they choose again. */
    val error: UiError? = null,
    /** Whether the session's scope covers the choice at all. */
    val canChoose: Boolean = true,
    val eventSink: (RaceBoardEvent) -> Unit = {},
) : CircuitUiState {
    /** The screen's title, the race's name. */
    val title: AppText
        get() = AppText.written(name)

    /** The viewer's own choice, finish and place, as the board's first page said. */
    val viewer: RaceViewerState?
        get() = entries.meta?.viewer

    /** Whether [entry]'s rank is drawn in the accent colour: the first three. */
    fun accents(entry: RaceEntry): Boolean = RankBoardTexts.isPodium(entry.rank)

    /** Whether [entry] is the viewer's own. */
    fun isOwn(entry: RaceEntry): Boolean = entry.athlete.did.value == viewerDid

    /** [entry]'s rank, its time and the day it started. */
    fun rank(entry: RaceEntry): AppText = RankBoardTexts.rank(entry.rank)

    fun time(entry: RaceEntry): AppText = RaceTexts.time(entry.finish)

    fun day(entry: RaceEntry): AppText = day(entry.finish)

    /** The day every finish loaded started on, said once in the board's header when the race ran on one day; null otherwise. */
    val sharedDay: AppText?
        get() = RaceTexts.sharedDay(entries.items.map { it.finish } + listOfNotNull(ownPlace?.finish))

    /** [entry]'s day line: none while [sharedDay] says it once. */
    fun rowDay(entry: RaceEntry): AppText? = RaceTexts.rowDay(entry.finish, sharedDay)

    /** The pinned place's day line: none while [sharedDay] says it once. */
    val ownDay: AppText?
        get() = ownPlace?.finish?.let { RaceTexts.rowDay(it, sharedDay) }

    /** The day [finish] started. */
    fun day(finish: RaceFinish): AppText = RaceTexts.day(finish)

    /** How far [entry] is behind the board's first, under its time; null when it is level with it. */
    fun rowGap(entry: RaceEntry): RowGap? = entries.items.firstOrNull()?.let { RaceTexts.rowGap(entry.finish, it.finish) }

    /** The winner's band, the board's first finish; null while it lists none. */
    val leader: BoardLeader?
        get() {
            val first = entries.items.firstOrNull() ?: return null
            return BoardLeader.of(first.rank, first.athlete, rowDay(first), time(first), isOwn(first))
        }

    /**
     * The viewer's own place, pinned under the list while it isn't among the rows loaded: their rank and finish, with its gap to first;
     * null when they aren't listed here.
     */
    val ownPlace: RaceViewerState?
        get() {
            val own = viewer?.takeIf { it.rank != null && it.finish != null && shown } ?: return null
            return own.takeIf { entries.items.none(::isOwn) }
        }

    /** The pinned place's rank. */
    val ownRank: AppText?
        get() = ownPlace?.rank?.let(RankBoardTexts::rank)

    /** "+16:12": how far the pinned place is behind the first; null when there's none, or it is first. */
    val gap: AppText?
        get() {
            val own = ownPlace ?: return null
            val first = entries.items.firstOrNull()?.takeIf { RankBoards.showsGap(own.rank ?: 1, it.rank) } ?: return null
            return own.finish?.let { RaceTexts.gap(it, first.finish) }
        }

    /** Whether the board leads with "You're not on the results": the viewer has a finish but isn't shown. */
    val showsNotice: Boolean
        get() = viewer?.finish != null && !shown

    /** The notice's line naming their time, or null without the notice. */
    val noticeLine: AppText?
        get() = viewer?.finish?.takeIf { showsNotice }?.let(RaceTexts::notShownLine)

    /** Whether the board says a finish of the viewer's is left out because they changed its start: while no other of theirs counts. */
    val showsMoved: Boolean
        get() = viewer?.movedFinish == true && viewer?.finish == null

    /** Whether Show me takes a tap: not while a choice is on its way, nor while the sign-in note shows. */
    val canShowMe: Boolean
        get() = !choosing && signInNotice == null

    /** The sign-in-again note in the notice, after a refusal or for a session whose scope can't make the choice. */
    val signInNotice: SignInAgainNotice?
        get() = SignInAgainNotice.of(null, showsNotice && (refused || !canChoose), UiError.Kind.SignInAgain)
}

sealed interface RaceBoardEvent {
    data object Back : RaceBoardEvent

    /** Loads the next page; ignored while a page is loading or when there are no more. */
    data object LoadMore : RaceBoardEvent

    data object Retry : RaceBoardEvent

    /** Opens a finish's activity. */
    data class OpenActivity(val uri: AtUri) : RaceBoardEvent

    /** The notice's Show me: writes the viewer's choice to be shown. */
    data object ShowMe : RaceBoardEvent

    data object SignInAgain : RaceBoardEvent
}
