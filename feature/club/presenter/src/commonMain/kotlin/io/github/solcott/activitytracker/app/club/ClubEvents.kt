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
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubEventsScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubEventsWhen
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlinx.coroutines.flow.emptyFlow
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
    // What a sign-in as the club was for: turning events on, or a new event.
    var afterSignIn by rememberRetained(club) { mutableStateOf<ClubEvent?>(null) }
    val toggle =
        rememberClubSpaceToggle(
            club,
            reloadKey,
            flights,
            TurningOnEvents,
            UiError.Kind.TurnOnEvents,
            has = events::hasEvents,
            turnOn = clubs::turnOnEvents,
            isScopeMissing = { it is ClubEventsScopeMissingException },
            onError = onError,
            onScopeMissing = { afterSignIn = ClubEvent.TurnOnEvents },
        )
    val listReload = rememberReload()
    val readable = club?.takeIf { toggle.on == true && shown }
    // Until the club is known to have events, the list shows that being read, or why it couldn't be.
    val listed = club?.takeIf { toggle.on != false && shown }
    val upcoming =
        rememberRetainedPaging(
            pagingKey,
            listed,
            toggle.on,
            toggle.failure,
            reloadKey,
            listReload.key,
            idOf = { event: ClubEventView -> event.uri.value },
            enabled = listed != null,
        ) { cursor ->
            listed?.let { toggle.page { events.eventsPage(it, ClubEventsWhen.UPCOMING, cursor) } } ?: emptyFlow()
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

    fun newEvent() {
        val did = club ?: return
        flights.launch(ClubEvent.NewEvent) {
            if (events.canOrganise(did)) {
                toggle.setNeedsClubSignIn(false)
                navigator.goTo(ClubEventEditScreen(did.value))
            } else {
                toggle.setNeedsClubSignIn(true)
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
                    ClubEvent.TurnOnEvents -> toggle.turnOn()
                    ClubEvent.NewEvent -> newEvent()
                    else -> Unit
                }
            },
            onError = onError,
        )

    return ClubEvents(
        upcoming = upcoming.state,
        past = past.state,
        eventsOn = toggle.on,
        turningOn = toggle.turningOn || signInFlow.signingIn,
        needsClubSignIn = toggle.needsClubSignIn,
        openSeries = openSeries,
        seriesDates = seriesDates.state,
    ) { event ->
        when (event) {
            ClubEvent.LoadMoreEvents -> if (upcoming.state.canLoadMore) upcoming.loadMore() else past.loadMore()
            ClubEvent.RetryEvents ->
                if (toggle.failure != null) {
                    toggle.retry()
                } else {
                    upcoming.retry()
                    past.retry()
                }
            is ClubEvent.OpenEvent -> club?.let { did -> navigator.goTo(ClubEventScreen(did.value, event.uri.substringAfterLast('/'))) }
            ClubEvent.NewEvent -> if (toggle.needsClubSignIn) signInFlow.start() else newEvent()
            ClubEvent.TurnOnEvents -> if (toggle.needsClubSignIn) signInFlow.start() else toggle.turnOn()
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
