package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.formContent
import io.github.solcott.activitytracker.app.of
import io.github.solcott.activitytracker.app.readyFormContent
import io.github.solcott.activitytracker.app.rememberFormSeed
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubEventDraft
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubEventTimes
import io.github.solcott.activitytracker.data.clubs.ClubEventsScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.MeetingPointDraft
import io.github.solcott.activitytracker.data.clubs.PaceGroupDraft
import io.github.solcott.activitytracker.data.clubs.RaceDraft
import io.github.solcott.activitytracker.data.clubs.SeriesScope
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.CourseGrantRequest
import io.github.solcott.activitytracker.lexicon.app.CourseGrantView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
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
    segments: SegmentRepository,
    clock: Clock,
): ClubEventEditState {
    val flights = rememberSingleFlight()
    val club = Did(screen.club)
    val title = rememberTextFieldState()
    val about = rememberTextFieldState()
    val meetingName = rememberTextFieldState()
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
    var routes by rememberRetained { mutableStateOf(emptyList<EventRouteChoice>()) }
    var route by rememberRetained { mutableStateOf<EventRouteChoice?>(null) }
    var paceGroups by rememberRetained { mutableStateOf(emptyList<PaceGroupField>()) }
    var cap by rememberSaveable { mutableStateOf<Int?>(null) }
    var weekly by rememberSaveable { mutableStateOf(false) }
    var askingScope by rememberRetained { mutableStateOf(false) }
    var pendingScope by rememberRetained { mutableStateOf<SeriesScope?>(null) }
    var needsClubSignIn by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    // The race (clubs/race-events): whether the club may hold one, the switch, the course in order and the window in the event's zone.
    var raceAllowed by rememberRetained { mutableStateOf(false) }
    var race by rememberSaveable { mutableStateOf(false) }
    var course by rememberRetained { mutableStateOf(emptyList<RaceCourseField>()) }
    var windowStart by rememberRetained { mutableStateOf<LocalDateTime?>(null) }
    var windowEnd by rememberRetained { mutableStateOf<LocalDateTime?>(null) }
    // The race's course grant (segments/trail-updates): the organization's verification, what the AppView says of the grant, whether the
    // race asks, the request's text, the course and window as loaded (a change sets a decided grant back to waiting), and the sheet.
    var organizerVerified by rememberRetained { mutableStateOf(false) }
    var servedGrant by rememberRetained { mutableStateOf<CourseGrantView?>(null) }
    var grantAsked by rememberRetained { mutableStateOf(false) }
    val grantContact = rememberTextFieldState()
    val grantAbout = rememberTextFieldState()
    var loadedRace by rememberRetained { mutableStateOf<LoadedRace?>(null) }
    var grantSheetOpen by rememberRetained { mutableStateOf(false) }
    var crossings by rememberRetained { mutableStateOf<List<CourseCrossingRow>?>(null) }
    var crossingsError by rememberRetained { mutableStateOf<UiError?>(null) }
    val crossingsReload = rememberReload()
    val reload = rememberReload()

    // The edited event, once: its fields fill the form. Coming back to the screen keeps what was typed; a failed load retries on Retry.
    val rkey = screen.rkey
    val loaded =
        produceRetainedContentState<ClubEventView?>(null, reload.key) {
            if (rkey == null) emptyFlow()
            else events.eventOutcome(AtUri.of(club, Nsid.CALENDAR_EVENT, rkey)).map { outcome -> outcome.mapData { it.event } }
        }
    val editing =
        rememberFormSeed(loaded) { view ->
            val eventZone = ClubEventTexts.zone(view)
            val local = view.startsAt.toLocalDateTime(eventZone)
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
            raceAllowed = view.canRace == true
            view.race?.let { served ->
                race = true
                course = served.course.map { RaceCourseField(it.uri.value, "", it.name, it.distanceMeters.toLong()) }
                windowStart = served.windowStart.toLocalDateTime(eventZone)
                windowEnd = served.windowEnd.toLocalDateTime(eventZone)
                loadedRace = LoadedRace(course.map { it.uri }, windowStart, windowEnd)
                servedGrant = served.courseGrant
                grantAsked = served.courseGrant != null
            }
        }
    val content = if (rkey == null) readyFormContent() else loaded.formContent(seeded = editing != null)
    // A new event may be a race when the club is a race organizer; an edited one when the AppView says so (canRace). Either way the club's
    // view says whether its organization is verified, which a course grant needs.
    LaunchedEffect(Unit) {
        runSuspendCatching { clubs.club(screen.club) }
            .onSuccess {
                if (rkey == null) raceAllowed = RaceTexts.isRaceOrganizer(it.basic)
                organizerVerified = CourseGrantTexts.isVerified(it.basic)
            }
    }
    // The request's contact and note, which the AppView serves to no client: read from the club's own copy of the event's details.
    val asksGrant = editing != null && servedGrant != null
    LaunchedEffect(asksGrant) {
        if (asksGrant && rkey != null && grantContact.text.isEmpty()) {
            runSuspendCatching { events.courseGrantRequest(club, rkey) }
                .onSuccess { request ->
                    request?.let {
                        grantContact.setTextAndPlaceCursorAtEnd(it.contact)
                        grantAbout.setTextAndPlaceCursorAtEnd(it.about.orEmpty())
                    }
                }
        }
    }
    // Who the course crosses, while the sheet is open, for the course as it stands; Retry reads it again.
    val courseUris = course.map { it.uri }
    LaunchedEffect(grantSheetOpen, courseUris, crossingsReload.key) {
        if (!grantSheetOpen) return@LaunchedEffect
        crossings = null
        crossingsError = null
        runSuspendCatching { clubs.courseCrossings(courseUris.map(::AtUri)) }
            .onSuccess { found -> crossings = found.map(CourseCrossingRow::of) }
            .onFailure { crossingsError = UiError.of(UiError.Kind.LoadCourseCrossings, it) }
    }
    val courseSearch = rememberRaceCourseSearch(segments, sportGroup, pin?.first, pin?.second)
    // The route choices: the organiser's starred segments.
    LaunchedEffect(Unit) {
        runSuspendCatching { embedSources.segments() }
            .onSuccess { found ->
                routes = found.map { EventRouteChoice(it.segment.uri.value, it.segment.cid.value, it.segment.currentName) }
            }
    }

    // The event's start and end on its own clock: where the race window opens and closes until the organiser moves them.
    val eventStart = LocalDateTime(date, LocalTime(startMinute / MINUTES, startMinute % MINUTES))
    val eventEnd = (eventStart.toInstant(ClubEventTimes.zoneOf(zone)) + duration.minutes).toLocalDateTime(ClubEventTimes.zoneOf(zone))
    val placeSearch =
        rememberPlaceSearch(
            clubs,
            onChoose = { place ->
                pin = place.lat to place.lng
                meetingName.setTextAndPlaceCursorAtEnd(place.name)
            },
            onError = { error = it },
        )

    fun draft(): ClubEventDraft {
        val local = LocalDateTime(date, LocalTime(startMinute / MINUTES, startMinute % MINUTES))
        val (lat, lng) = checkNotNull(pin)
        val raceDraft =
            RaceDraft(
                    course = course.map { StrongRef(AtUri(it.uri), Cid(it.cid)) },
                    windowStart = (windowStart ?: eventStart).toInstant(ClubEventTimes.zoneOf(zone)),
                    windowEnd = (windowEnd ?: eventEnd).toInstant(ClubEventTimes.zoneOf(zone)),
                    courseGrant =
                        CourseGrantRequest(grantContact.text.toString(), about = grantAbout.text.toString()).takeIf { grantAsked },
                )
                .takeIf { race && raceAllowed && kind == ClubEventKind.WORKOUT && sportGroup != null }
        return ClubEventDraft(
            name = title.text.toString(),
            description = about.text.toString(),
            kind = kind,
            sportGroup = sportGroup,
            startsAt = local.toInstant(ClubEventTimes.zoneOf(zone)),
            duration = duration.minutes,
            timeZone = zone,
            meetingPoint = MeetingPointDraft(lat, lng, meetingName.text.toString()),
            route = route?.let { StrongRef(AtUri(it.uri), Cid(it.cid)) },
            paceGroups = paceGroups.map { PaceGroupDraft(it.id, it.name.text.toString(), it.pace) },
            cap = cap,
            // A race is held once, so Repeats weekly (hidden while one is on) never makes it a series.
            weekly = weekly && editing == null && raceDraft == null,
            race = raceDraft,
        )
    }

    fun save(scope: SeriesScope) {
        error = null
        flights.launchAsClub(
            Saving,
            UiError.Kind.SaveClubEvent,
            ClubSignInNeed({ it is ClubEventsScopeMissingException }) {
                needsClubSignIn = it
                if (it) pendingScope = scope
            },
            onError = { error = it },
        ) {
            events.save(club, draft(), editing, scope)
            pendingScope = null
            navigator.pop()
        }
    }

    val signInFlow = rememberClubSignInFlow(club, signIn, flights, onSignedIn = { pendingScope?.let(::save) }, onError = { error = it })

    val state =
        ClubEventEditState(
            club = screen.club,
            editing = screen.rkey != null,
            content = content,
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
            placeSearch = placeSearch,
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
            raceAllowed = raceAllowed,
            race = race,
            course = course.toImmutableList(),
            courseSearch = courseSearch.query,
            courseResults = courseSearch.results.filter { found -> course.none { it.uri == found.uri } }.toImmutableList(),
            courseSearching = courseSearch.searching,
            courseSearchError = courseSearch.error,
            windowStartDate = (windowStart ?: eventStart).date,
            windowStartMinute = (windowStart ?: eventStart).let { it.hour * MINUTES + it.minute },
            windowEndDate = (windowEnd ?: eventEnd).date,
            windowEndMinute = (windowEnd ?: eventEnd).let { it.hour * MINUTES + it.minute },
            organizerVerified = organizerVerified,
            courseGrant = servedGrant,
            grantAsked = grantAsked,
            grantContact = grantContact,
            grantAbout = grantAbout,
            grantChanged = loadedRace?.let { it.course != courseUris || it.start != windowStart || it.end != windowEnd } == true,
            grantSheetOpen = grantSheetOpen,
            crossings = crossings.orEmpty().toImmutableList(),
            crossingsLoading = grantSheetOpen && crossings == null && crossingsError == null,
            crossingsError = crossingsError,
        )
    // Reading the typed text here keeps Save's limits live as the athlete types.
    title.text
    about.text
    meetingName.text
    paceGroups.forEach { it.name.text }
    grantContact.text
    grantAbout.text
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
                ClubEventEditEvent.Retry -> if (rkey != null && editing == null) reload.retry()
                ClubEventEditEvent.DismissError -> error = null
                is ClubEventEditEvent.RaceChanged -> {
                    race = event.race && state.offersRace
                    if (race && windowStart == null) {
                        windowStart = eventStart
                        windowEnd = eventEnd
                    }
                }
                is ClubEventEditEvent.AddCourseSegment ->
                    if (state.canAddCourse) {
                        state.courseResults
                            .firstOrNull { it.uri == event.uri }
                            ?.let { added ->
                                course = course + added
                                courseSearch.query.clearText()
                            }
                    }
                is ClubEventEditEvent.MoveCourseSegment -> {
                    val to = if (event.up) event.index - 1 else event.index + 1
                    if (event.index in course.indices && to in course.indices) {
                        course = course.toMutableList().apply { add(to, removeAt(event.index)) }
                    }
                }
                is ClubEventEditEvent.RemoveCourseSegment -> course = course.filterIndexed { index, _ -> index != event.index }
                ClubEventEditEvent.OpenCourseGrant -> if (state.raceOn) grantSheetOpen = true
                ClubEventEditEvent.CloseCourseGrant -> grantSheetOpen = false
                is ClubEventEditEvent.CourseGrantAsked ->
                    grantAsked =
                        when {
                            !event.asked -> false
                            state.offersAskGrant -> true
                            else -> grantAsked
                        }
                ClubEventEditEvent.RetryCrossings -> crossingsReload.retry()
                is ClubEventEditEvent.WindowDateChanged ->
                    if (event.end) {
                        windowEnd = LocalDateTime(event.date, (windowEnd ?: eventEnd).time)
                    } else {
                        windowStart = LocalDateTime(event.date, (windowStart ?: eventStart).time)
                    }
                is ClubEventEditEvent.WindowTimeChanged -> {
                    val minute = event.minuteOfDay.coerceIn(0, ClubEventEditState.MINUTES_PER_DAY - 1)
                    val time = LocalTime(minute / MINUTES, minute % MINUTES)
                    if (event.end) {
                        windowEnd = LocalDateTime((windowEnd ?: eventEnd).date, time)
                    } else {
                        windowStart = LocalDateTime((windowStart ?: eventStart).date, time)
                    }
                }
            }
        },
    )
}

private const val MINUTES = 60

/** The course and window as the edited event loaded them, so a change to either shows a decided grant as asking again. */
private data class LoadedRace(val course: List<String>, val start: LocalDateTime?, val end: LocalDateTime?)

private const val HOURS = 24

/** A save on its way. */
private object Saving
