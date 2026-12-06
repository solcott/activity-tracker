package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.SEARCH_DEBOUNCE
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.clubs.ClubEventDraft
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubEventsScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.MeetingPointDraft
import io.github.solcott.activitytracker.data.clubs.PaceGroupDraft
import io.github.solcott.activitytracker.data.clubs.SeriesScope
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.MIN_QUERY_LENGTH
import io.github.solcott.activitytracker.lexicon.app.PlaceView
import io.github.solcott.activitytracker.lexicon.app.SearchPlaces
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * The create and edit sheet (clubs/club-events): a new event in the club, or one of its events edited, saved as the club. The meeting point
 * comes from place search or the pin, its zone the device's until the organiser picks another; the route from their starred segments.
 * Saving a date of a series asks This event or This and following first. A refused save keeps everything entered; a session as the club
 * from before events signs in as it again, then saves.
 */
@CircuitInject(ClubEventEditScreen::class, SessionScope::class)
@Composable
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // Metro injects each repository; one event per field.
fun ClubEventEditPresenter(
    screen: ClubEventEditScreen,
    navigator: Navigator,
    events: ClubEventRepository,
    clubs: ClubRepository,
    signIn: ClubSignIn,
    embedSources: ClubThreadEmbedSources,
    clock: Clock,
): ClubEventEditState {
    val flights = rememberSingleFlight()
    val club = Did(screen.club)
    val title = rememberTextFieldState()
    val about = rememberTextFieldState()
    val meetingName = rememberTextFieldState()
    val placeQuery = rememberTextFieldState()
    // The device's region zone ("America/Denver"), which the AppView keeps; a legacy alias would read back as UTC.
    val deviceZone = remember { TimeZones.device().id.takeIf { it in TimeZones.ids } ?: "UTC" }
    // A new event starts tomorrow at the next whole hour, on the device's clock.
    val start = remember { (clock.now() + 1.days).toLocalDateTime(TimeZones.device()) }
    var kind by rememberSaveable { mutableStateOf(ClubEventKind.WORKOUT) }
    var sportGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var date by rememberRetained { mutableStateOf(start.date) }
    var startMinute by rememberSaveable { mutableStateOf((start.hour + 1).coerceAtMost(HOURS - 1) * MINUTES) }
    var duration by rememberSaveable { mutableStateOf(ClubEventEditState.DEFAULT_DURATION_MINUTES) }
    var zone by rememberSaveable { mutableStateOf(deviceZone) }
    var pin by rememberRetained { mutableStateOf<Pair<Int, Int>?>(null) }
    var places by rememberRetained { mutableStateOf(emptyList<PlaceView>()) }
    var attribution by rememberRetained { mutableStateOf<String?>(null) }
    var searching by rememberRetained { mutableStateOf(false) }
    var routes by rememberRetained { mutableStateOf(emptyList<EventRouteChoice>()) }
    var route by rememberRetained { mutableStateOf<EventRouteChoice?>(null) }
    var paceGroups by rememberRetained { mutableStateOf(emptyList<PaceGroupField>()) }
    var cap by rememberSaveable { mutableStateOf<Int?>(null) }
    var weekly by rememberSaveable { mutableStateOf(false) }
    var editing by rememberRetained { mutableStateOf<ClubEventView?>(null) }
    var loaded by rememberRetained { mutableStateOf(screen.rkey == null) }
    var askingScope by rememberRetained { mutableStateOf(false) }
    var pendingScope by rememberRetained { mutableStateOf<SeriesScope?>(null) }
    var needsClubSignIn by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    var placeSearchUnavailable by rememberRetained { mutableStateOf(false) }
    var loadAttempt by rememberRetained { mutableIntStateOf(0) }

    // The edited event, once: its fields fill the form. Coming back to the screen keeps what was typed; a failed load retries on Retry.
    LaunchedEffect(screen.rkey, loadAttempt) {
        val rkey = screen.rkey ?: return@LaunchedEffect
        if (loaded) return@LaunchedEffect
        runSuspendCatching { events.event(AtUri.of(club, Nsid.CALENDAR_EVENT, rkey)).event }
            .onSuccess { view ->
                val eventZone = ClubEventTexts.zone(view)
                val local = view.startsAt.toLocalDateTime(eventZone)
                editing = view
                title.setTextAndPlaceCursorAtEnd(view.name)
                about.setTextAndPlaceCursorAtEnd(view.description.orEmpty())
                kind = ClubEventKind.of(view.kind)
                sportGroup = view.sportGroup
                date = local.date
                startMinute = local.hour * MINUTES + local.minute
                duration = (view.endsAt - view.startsAt).inWholeMinutes.toInt()
                zone = eventZone.id
                view.meetingPoint?.let { point ->
                    pin = point.lat to point.lng
                    meetingName.setTextAndPlaceCursorAtEnd(point.name.orEmpty())
                }
                route = view.route?.let { EventRouteChoice(it.uri.value, "", it.name.orEmpty()) }
                paceGroups =
                    view.paceGroups.map { group ->
                        PaceGroupField(group.id, textFieldStateOf(group.name), group.pace)
                    }
                cap = view.cap
                loaded = true
            }
            .onFailure { error = uiErrorOf(UiError.Kind.LoadClubEvent, it) }
    }
    // The route choices: the organiser's starred segments.
    LaunchedEffect(Unit) {
        runSuspendCatching { embedSources.segments() }
            .onSuccess { found ->
                routes = found.map { EventRouteChoice(it.segment.uri.value, it.segment.cid.value, it.segment.currentName) }
            }
    }

    val query = placeQuery.text.trim().toString()
    LaunchedEffect(query) {
        if (placeSearchUnavailable || query.length < SearchPlaces.MIN_QUERY_LENGTH) {
            places = emptyList()
            return@LaunchedEffect
        }
        delay(SEARCH_DEBOUNCE)
        searching = true
        runSuspendCatching { clubs.searchPlaces(query) }
            .onSuccess {
                places = it.places
                attribution = it.attribution
            }
            .onFailure { e ->
                places = emptyList()
                // As on Create club: with no place search on this AppView the pin is the way; any other failure is said.
                if (e is XrpcException && e.error == SearchPlaces.PLACE_SEARCH_UNAVAILABLE) {
                    placeSearchUnavailable = true
                } else {
                    error = uiErrorOf(UiError.Kind.SearchPlaces, e)
                }
            }
        searching = false
    }

    fun draft(): ClubEventDraft {
        val local = LocalDateTime(date, LocalTime(startMinute / MINUTES, startMinute % MINUTES))
        val (lat, lng) = checkNotNull(pin)
        return ClubEventDraft(
            name = title.text.toString(),
            description = about.text.toString(),
            kind = kind,
            sportGroup = sportGroup,
            startsAt = local.toInstant(ClubEventRepository.zoneOf(zone)),
            duration = duration.minutes,
            timeZone = zone,
            meetingPoint = MeetingPointDraft(lat, lng, meetingName.text.toString()),
            route = route?.let { StrongRef(AtUri(it.uri), Cid(it.cid)) },
            paceGroups = paceGroups.map { PaceGroupDraft(it.id, it.name.text.toString(), it.pace) },
            cap = cap,
            weekly = weekly && editing == null,
        )
    }

    fun save(scope: SeriesScope) {
        error = null
        flights.launch(Saving) {
            runSuspendCatching { events.save(club, draft(), editing, scope) }
                .onSuccess {
                    needsClubSignIn = false
                    pendingScope = null
                    navigator.pop()
                }
                .onFailure { e ->
                    if (e is ClubEventsScopeMissingException) {
                        needsClubSignIn = true
                        pendingScope = scope
                    } else {
                        error = uiErrorOf(UiError.Kind.SaveClubEvent, e)
                    }
                }
        }
    }

    val signInFlow = rememberClubSignInFlow(club, signIn, flights, onSignedIn = { pendingScope?.let(::save) }, onError = { error = it })

    val state =
        ClubEventEditState(
            club = screen.club,
            editing = screen.rkey != null,
            loaded = loaded,
            title = title,
            about = about,
            kind = kind,
            sportGroup = sportGroup,
            date = date,
            startMinute = startMinute,
            durationMinutes = duration,
            timeZone = zone,
            zones = remember { TimeZones.ids.toImmutableList() },
            pinLat = pin?.first,
            pinLng = pin?.second,
            meetingName = meetingName,
            placeQuery = placeQuery,
            places = places.toImmutableList(),
            searchingPlaces = searching,
            placeAttribution = attribution,
            routes = routes.toImmutableList(),
            route = route,
            paceGroups = paceGroups.toImmutableList(),
            cap = cap,
            weekly = weekly,
            inSeries = editing?.seriesId != null,
            askingScope = askingScope,
            saving = flights.isRunning(Saving) || signInFlow.signingIn,
            error = error,
            needsClubSignIn = needsClubSignIn,
        )
    // Reading the typed text here keeps Save's limits live as the athlete types.
    title.text
    about.text
    meetingName.text
    paceGroups.forEach { it.name.text }
    return state.copy(
        eventSink = { event ->
            when (event) {
                ClubEventEditEvent.Back -> navigator.pop()
                is ClubEventEditEvent.KindChanged -> kind = event.kind
                is ClubEventEditEvent.SportChanged -> sportGroup = event.sport
                is ClubEventEditEvent.DateChanged -> date = event.date
                is ClubEventEditEvent.StartChanged -> startMinute = event.minuteOfDay.coerceIn(0, ClubEventEditState.MINUTES_PER_DAY - 1)
                is ClubEventEditEvent.DurationChanged ->
                    duration = event.minutes.coerceIn(ClubEventEditState.DURATION_STEP, ClubEventEditState.MAX_DURATION_MINUTES)
                is ClubEventEditEvent.ZoneChanged -> zone = event.zone
                is ClubEventEditEvent.PlaceChosen ->
                    places.getOrNull(event.index)?.let { place ->
                        pin = place.lat to place.lng
                        meetingName.setTextAndPlaceCursorAtEnd(place.name)
                    }
                is ClubEventEditEvent.PinMoved -> pin = event.lat to event.lng
                is ClubEventEditEvent.RouteChosen -> route = event.uri?.let { uri -> routes.firstOrNull { it.uri == uri } ?: route }
                ClubEventEditEvent.AddPaceGroup ->
                    if (state.canAddPaceGroup) {
                        paceGroups = paceGroups + PaceGroupField(Tid.next(clock), textFieldStateOf(""))
                    }
                is ClubEventEditEvent.RemovePaceGroup -> paceGroups = paceGroups.filterIndexed { index, _ -> index != event.index }
                is ClubEventEditEvent.PaceChanged -> paceGroups = paceGroups.mapIndexed { index, field ->
                        if (index == event.index) field.copy(pace = event.pace) else field
                    }
                is ClubEventEditEvent.CapChanged -> cap = event.cap
                is ClubEventEditEvent.WeeklyChanged -> weekly = event.weekly
                ClubEventEditEvent.Save ->
                    if (state.canSave) {
                        if (state.inSeries) askingScope = true else save(SeriesScope.THIS)
                    }
                is ClubEventEditEvent.ScopeChosen -> {
                    askingScope = false
                    event.following?.let { save(if (it) SeriesScope.THIS_AND_FOLLOWING else SeriesScope.THIS) }
                }
                ClubEventEditEvent.SignInAsClub -> signInFlow.start()
                ClubEventEditEvent.Retry ->
                    if (!loaded) {
                        error = null
                        loadAttempt++
                    }
                ClubEventEditEvent.DismissError -> error = null
            }
        },
    )
}

private const val MINUTES = 60
private const val HOURS = 24

/** A save on its way. */
private object Saving
