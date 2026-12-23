package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.requireSpacesFor
import io.github.solcott.activitytracker.data.activity.selfSpace
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.GetRaceBoard
import io.github.solcott.activitytracker.lexicon.app.GetRaces
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.RaceResultsOptInRecord
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pageOf
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** The filters a race board is read with (segments/race-boards): the board type, the following scope and brackets, as on segment boards. */
data class RaceBoardFilters(
    val board: String? = null,
    val following: Boolean = false,
    val ageGroup: String? = null,
    val weightClass: String? = null,
    val gender: String? = null,
)

/** The athlete's choice for one race as this session last made it: shown, with the record that says so, or not. */
data class RaceChoice(val shown: Boolean, val record: AtUri?)

/**
 * Races (clubs/race-events, segments/race-boards): a race's board and a race organizer's races, read from the AppView, and the athlete's
 * choice to be shown on a race's results, a `feed.raceResultsOptIn` in their own `self` space, written and deleted through the outbox
 * (data/outbox) so a toggle offline goes out later. Every place that offers the choice (the RSVP bar, the board's notice, the activity's
 * Race card) writes through [setShown] and reads it back through [shownOn], which lays this session's choices over what the AppView said
 * until it says the same.
 */
@SingleIn(SessionScope::class)
@Inject
class RaceOptInRepository(private val clients: SessionClients, private val writer: OutboxWriter, private val clock: Clock) {
    /** This session's choices, by event, until the AppView agrees. */
    val choices: StateFlow<Map<AtUri, RaceChoice>>
        field = MutableStateFlow<Map<AtUri, RaceChoice>>(emptyMap())

    /** The records this session deleted to stop being shown, each with its event: what [discarded] finds a refused delete's choice by. */
    private val removed = MutableStateFlow<Map<AtUri, AtUri>>(emptyMap())

    /** Whether this session may make the choice: its `space:` grant lists the record. Without, the switch asks to sign in again. */
    val canChoose: Boolean
        get() = clients.canWriteToSpaces(Nsid.FEED_RACE_RESULTS_OPT_IN)

    /**
     * Whether the athlete is shown on [event]'s results, as this session last chose, else as the AppView said ([served], with its record
     * [servedRecord]). A choice the AppView now agrees with is forgotten.
     */
    @Suppress("ReturnCount") // The AppView's answer, this session's choice, or the choice forgotten once the AppView agrees.
    fun shownOn(event: AtUri, served: Boolean, servedRecord: AtUri? = null): RaceChoice {
        val chosen = choices.value[event] ?: return RaceChoice(served, servedRecord)
        if (chosen.shown == served && (!served || servedRecord == chosen.record)) {
            choices.update { it - event }
            return RaceChoice(served, servedRecord)
        }
        return chosen
    }

    /**
     * Shows the athlete on [event]'s results, or stops showing them, queued in the outbox and shown at once. Turning it on writes a new
     * record; turning it off deletes [current], the record the screen knows of (the AppView's, or one queued this session). Refused before
     * anything is queued when the session can't write the record.
     */
    suspend fun setShown(event: AtUri, shown: Boolean, current: AtUri?) {
        clients.requireSpacesFor(Visibility.SELF, Nsid.FEED_RACE_RESULTS_OPT_IN)
        if (shown) {
            val rkey = Tid.next(clock)
            val record = RaceResultsOptInRecord(event = event, createdAt = clock.now())
            writer.put(Nsid.FEED_RACE_RESULTS_OPT_IN, rkey, RaceResultsOptInRecord.serializer(), record, space = clients.selfSpace)
            choices.update { it + (event to RaceChoice(true, AtUri.of(clients.did, Nsid.FEED_RACE_RESULTS_OPT_IN, rkey))) }
        } else {
            val known = choices.value[event]?.record ?: current
            known?.rkey?.let { writer.delete(Nsid.FEED_RACE_RESULTS_OPT_IN, it, clients.selfSpace) }
            if (known != null) removed.update { it + (known to event) }
            choices.update { it + (event to RaceChoice(false, null)) }
        }
    }

    /** Forgets the choice the opt-in at [record] was written or deleted for, since that refused write was discarded. */
    fun discarded(record: AtUri) {
        val hidden = removed.value[record]
        removed.update { it - record }
        choices.update { all -> all.filterNot { (event, choice) -> choice.record == record || (event == hidden && !choice.shown) } }
    }

    /** A page of [event]'s race board with [filters]. */
    suspend fun board(event: AtUri, filters: RaceBoardFilters, cursor: String? = null, limit: Int? = null): GetRaceBoard.Output =
        clients.appView.query(
            GetRaceBoard.method,
            GetRaceBoard.Params(
                event,
                board = filters.board,
                scope = if (filters.following) LeaderboardScope.FOLLOWING else null,
                ageGroup = filters.ageGroup,
                weightClass = filters.weightClass,
                gender = filters.gender,
                limit = limit,
                cursor = cursor,
            ),
        )

    fun boardOutcome(event: AtUri, filters: RaceBoardFilters, limit: Int? = null): Flow<Outcome<GetRaceBoard.Output>> = outcomeFlow {
        board(event, filters, limit = limit)
    }

    /** A page of [actor]'s races: a race organizer account or club. */
    suspend fun racesPage(actor: Did, cursor: String?): Outcome<Page<ClubEventView, Unit>> = outcomeOf {
        val page = clients.appView.query(GetRaces.method, GetRaces.Params(actor, cursor = cursor))
        pageOf(page.races, page.cursor)
    }
}
