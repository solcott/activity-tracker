package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubEventsScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubEventsWhen
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlinx.coroutines.flow.flow

/** The club page's Events as the presenter fills [ClubState] with them, and its handler for their events. */
@Suppress("LongParameterList") // What the club page's Events show, and the presenter's handler.
internal class ClubEvents(
    val upcoming: PagedState<ClubEventView, Unit>,
    val past: PagedState<ClubEventView, Unit>,
    val eventsOn: Boolean?,
    val turningOn: Boolean,
    val needsClubSignIn: Boolean,
    val openSeries: ClubEventView?,
    val seriesDates: PagedState<ClubEventView, Unit>,
    /** Handles an Events event; false for any other. */
    val on: (ClubEvent) -> Boolean,
)

/**
 * The club page's Events (clubs/club-events): whether the club has them, its upcoming events (each series once) and then its past ones,
 * loaded while Events is [shown]; a series' dates, opened from its card; Turn on events for owners and admins; and New event for
 * [organiser]s, each signing in as the club again first when their session as it predates events. While an organiser has Events open, each
 * of the club's series is topped up to eight weeks ahead, and the list read again when that wrote anything. [club] is null until the club
 * loads or while the viewer may not read its events.
 */
@Composable
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // The repositories it reads and writes through; one event each.
internal fun rememberClubEvents(
    pagingKey: Any,
    club: Did?,
    shown: Boolean,
    organiser: Boolean,
    reloadKey: Int,
    navigator: Navigator,
    events: ClubEventRepository,
    clubs: ClubRepository,
    signIn: ClubSignIn,
    flights: SingleFlight,
    onError: (UiError?) -> Unit,
): ClubEvents {
    var on by rememberRetained(club) { mutableStateOf<Boolean?>(null) }
    val listReload = rememberReload()
    LaunchedEffect(club, reloadKey) {
        val did = club ?: return@LaunchedEffect
        runSuspendCatching { events.hasEvents(did) }.onSuccess { on = it }
    }
    val readable = club?.takeIf { on == true && shown }
    val upcoming =
        rememberRetainedPaging(
            pagingKey,
            readable,
            reloadKey,
            listReload.key,
            idOf = { event: ClubEventView -> event.uri.value },
            enabled = readable != null,
        ) { cursor ->
            flow { readable?.let { emit(events.eventsPage(it, ClubEventsWhen.UPCOMING, cursor)) } }
        }
    // Past follows once upcoming has no more to load, so it never interleaves with an upcoming page still to come.
    val pastFor = readable?.takeIf { upcoming.state.endReached }
    val past =
        rememberRetainedPaging(
            pagingKey,
            pastFor,
            reloadKey,
            listReload.key,
            idOf = { event: ClubEventView -> event.uri.value },
            enabled = pastFor != null,
        ) { cursor ->
            flow { pastFor?.let { emit(events.eventsPage(it, ClubEventsWhen.PAST, cursor)) } }
        }

    // A series' dates, opened from its card.
    var openSeries by rememberRetained(club) { mutableStateOf<ClubEventView?>(null) }
    val seriesFor = readable?.let { did -> openSeries?.seriesId?.let { did to it } }
    val seriesDates =
        rememberRetainedPaging(
            pagingKey,
            seriesFor,
            reloadKey,
            listReload.key,
            idOf = { event: ClubEventView -> event.uri.value },
            enabled = seriesFor != null,
        ) { cursor ->
            flow { seriesFor?.let { (did, series) -> emit(events.seriesPage(did, series, cursor)) } }
        }

    // Series are topped up by whoever organises and looks: once per opening of Events, quietly.
    LaunchedEffect(readable, organiser) {
        val did = readable ?: return@LaunchedEffect
        if (!organiser) return@LaunchedEffect
        val written = runSuspendCatching { events.topUpSeries(did) }.getOrDefault(0)
        if (written > 0) listReload.retry()
    }

    var needsClubSignIn by rememberRetained(club) { mutableStateOf(false) }
    // What a sign-in as the club was for: turning events on, or a new event.
    var afterSignIn by rememberRetained(club) { mutableStateOf<ClubEvent?>(null) }

    fun turnOn() {
        val did = club ?: return
        onError(null)
        flights.launch(TurningOnEvents) {
            runSuspendCatching { clubs.turnOnEvents(did) }
                .onSuccess {
                    needsClubSignIn = false
                    on = true
                }
                .onFailure { e ->
                    if (e is ClubEventsScopeMissingException) {
                        needsClubSignIn = true
                        afterSignIn = ClubEvent.TurnOnEvents
                    } else {
                        onError(uiErrorOf(UiError.Kind.TurnOnEvents, e))
                    }
                }
        }
    }

    fun newEvent() {
        val did = club ?: return
        flights.launch(ClubEvent.NewEvent) {
            if (events.canOrganise(did)) {
                needsClubSignIn = false
                navigator.goTo(ClubEventEditScreen(did.value))
            } else {
                needsClubSignIn = true
                afterSignIn = ClubEvent.NewEvent
            }
        }
    }

    val signInFlow =
        rememberClubSignInFlow(
            club,
            signIn,
            flights,
            onSignedIn = {
                when (afterSignIn) {
                    ClubEvent.TurnOnEvents -> turnOn()
                    ClubEvent.NewEvent -> newEvent()
                    else -> Unit
                }
            },
            onError = onError,
        )

    return ClubEvents(
        upcoming = upcoming.state,
        past = past.state,
        eventsOn = on,
        turningOn = flights.isRunning(TurningOnEvents) || signInFlow.signingIn,
        needsClubSignIn = needsClubSignIn,
        openSeries = openSeries,
        seriesDates = seriesDates.state,
    ) { event ->
        when (event) {
            ClubEvent.LoadMoreEvents -> if (upcoming.state.canLoadMore) upcoming.loadMore() else past.loadMore()
            ClubEvent.RetryEvents -> {
                upcoming.retry()
                past.retry()
            }
            is ClubEvent.OpenEvent -> club?.let { did -> navigator.goTo(ClubEventScreen(did.value, event.uri.substringAfterLast('/'))) }
            ClubEvent.NewEvent -> if (needsClubSignIn) signInFlow.start() else newEvent()
            ClubEvent.TurnOnEvents -> if (needsClubSignIn) signInFlow.start() else turnOn()
            is ClubEvent.OpenSeries -> openSeries = upcoming.state.items.firstOrNull { it.seriesId == event.seriesId }
            ClubEvent.CloseSeries -> openSeries = null
            ClubEvent.LoadMoreSeries -> seriesDates.loadMore()
            else -> return@ClubEvents false
        }
        true
    }
}

/** Turning events on, in flight. */
private object TurningOnEvents
