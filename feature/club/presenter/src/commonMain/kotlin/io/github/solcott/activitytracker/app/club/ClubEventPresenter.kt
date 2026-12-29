package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.rememberActivityListEventSink
import io.github.solcott.activitytracker.app.activitylist.showLocalLike
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.isNotFound
import io.github.solcott.activitytracker.app.launchOrSignInAgain
import io.github.solcott.activitytracker.app.moderation.rememberRevealed
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubEventsScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.RaceBoardFilters
import io.github.solcott.activitytracker.data.clubs.RaceOptInRepository
import io.github.solcott.activitytracker.data.clubs.RsvpAnswer
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.GetEvent
import io.github.solcott.activitytracker.lexicon.app.RaceState
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlin.time.Clock
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * A club event's page (clubs/club-events): the event, its club and, for members, who's coming; the member's answer, sent at once into their
 * copy of the club's events space and shown ahead of the AppView, undone with the sign-in note when the session's scope refuses it, and
 * asking for a pace group first when the event has groups and none is chosen; Who went after the event; and Edit, Cancel and Delete for
 * organisers, as the club, signing in as it again first when their session predates events. A deleted event's page says it isn't available.
 */
@CircuitInject(ClubEventScreen::class, SessionScope::class)
@Composable
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // Metro injects each repository; one event each.
fun ClubEventPresenter(
    screen: ClubEventScreen,
    navigator: Navigator,
    events: ClubEventRepository,
    clubs: ClubRepository,
    feed: FeedRepository,
    activities: ActivityRepository,
    auth: AuthRepository,
    signIn: ClubSignIn,
    races: RaceOptInRepository,
    clock: Clock,
): ClubEventState {
    val reload = rememberReload()
    val flights = rememberSingleFlight()
    val content =
        produceRetainedContentState<ClubEventPage?>(null, reload.key) {
            events.eventOutcome(screen.uri).map { outcome -> outcome.mapData { it.toPage() } }
        }
    val page = content.data
    val event = page?.event
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    // The answer and group as sent from this page, ahead of the AppView; null to go by what it says.
    var sentAnswer by rememberRetained { mutableStateOf<String?>(null) }
    var sentGroup by rememberRetained { mutableStateOf<String?>(null) }
    var choosingGroupFor by rememberRetained { mutableStateOf<RsvpAnswer?>(null) }
    var refused by rememberRetained { mutableStateOf(false) }
    var confirm by rememberRetained { mutableStateOf<ClubEventConfirm?>(null) }
    var showingAll by rememberRetained { mutableStateOf(false) }
    var needsClubSignIn by rememberRetained { mutableStateOf(false) }
    var pendingAction by rememberRetained { mutableStateOf<ClubEventConfirm?>(null) }

    // A race's band reads the clock the presenter ticks (clubs/race-events), and its Results card the board's first three once it's open.
    val race = event?.race
    val now = rememberRaceNow(clock, race)
    val raceState = race?.let { ClubEventTexts.raceState(it, now) }
    val choices by races.choices.collectAsState()
    val choice = race?.let { r -> choices.let { races.shownOn(screen.uri, r.viewer?.shownOnResults == true, r.viewer?.optIn) } }
    var raceRefused by rememberRetained { mutableStateOf(false) }
    val resultsOpen = raceState == RaceState.LIVE || raceState == RaceState.RESULTS
    var raceBoardError by rememberRetained { mutableStateOf<UiError?>(null) }
    val raceBoard =
        rememberRetainedExtra(screen.uri, resultsOpen, reload.key, choice?.shown, enabled = resultsOpen) {
            raceBoardError = null
            runSuspendCatching { races.board(screen.uri, RaceBoardFilters(), limit = ClubEventState.RESULTS_SHOWN) }
                .onFailure { raceBoardError = uiErrorOf(UiError.Kind.LoadRaceBoard, it) }
                .getOrNull()
        }

    val answer = sentAnswer ?: event?.viewer?.rsvp
    val group = sentGroup ?: event?.viewer?.paceGroup
    val past = event != null && clock.now() >= event.endsAt
    val member = page?.attendees != null
    val organiser = member && page.club.viewer?.roles.orEmpty().any { it in ClubRole.MANAGERS }

    val whoWentFor = screen.uri.takeIf { past && member }
    val whoWent =
        rememberRetainedPaging(screen, whoWentFor, reload.key, idOf = ActivityView::uri, enabled = whoWentFor != null) { cursor ->
            flow { whoWentFor?.let { emit(events.activitiesPage(it, cursor)) } }
        }
    val activityEvents = rememberActivityListEventSink(navigator, activities, onLike = { whoWent.showLocalLike(feed, it) }) { error = it }

    fun send(to: RsvpAnswer, chosen: String?) {
        val shown = event ?: return
        val before = sentAnswer to sentGroup
        sentAnswer = to.status
        sentGroup = chosen
        refused = false
        error = null
        flights.launch(EventAnswering) {
            runSuspendCatching { events.rsvp(shown, to, chosen) }
                .onFailure { e ->
                    // A refusal undoes the answer; the scope's shows the sign-in note over the bar.
                    sentAnswer = before.first
                    sentGroup = before.second
                    val shownError = uiErrorOf(UiError.Kind.AnswerClubEvent, e)
                    if (shownError.kind == UiError.Kind.SignInAgain) refused = true else error = shownError
                }
        }
    }

    fun act(action: ClubEventConfirm) {
        val shown = event ?: return
        error = null
        val kind = if (action == ClubEventConfirm.Cancel) UiError.Kind.CancelClubEvent else UiError.Kind.DeleteClubEvent
        flights.launchAsClub(
            EventActing,
            kind,
            ClubSignInNeed({ it is ClubEventsScopeMissingException }) {
                needsClubSignIn = it
                if (it) pendingAction = action
            },
            onError = { error = it },
        ) {
            when (action) {
                ClubEventConfirm.Cancel -> events.cancel(shown)
                ClubEventConfirm.Delete -> events.delete(shown)
            }
            pendingAction = null
            if (action == ClubEventConfirm.Delete) navigator.pop() else reload.retry()
        }
    }

    val signInFlow =
        rememberClubSignInFlow(
            Did(screen.club),
            signIn,
            flights,
            onSignedIn = { pendingAction?.let(::act) },
            onError = { error = it },
        )

    return ClubEventState(
        club = screen.club,
        rkey = screen.rkey,
        content = content,
        activities = whoWent.state,
        viewerDid = clubs.athlete.value,
        revealed = rememberRevealed(),
        past = past,
        answer = answer,
        paceGroup = group,
        answering = flights.isRunning(EventAnswering),
        choosingGroupFor = choosingGroupFor,
        refused = refused,
        canAnswerHere = events.canRsvp,
        error = error,
        confirm = confirm,
        showingAll = showingAll,
        needsClubSignIn = needsClubSignIn,
        acting = flights.isRunning(EventActing) || signInFlow.signingIn,
        organiser = organiser,
        notFound = content.isNotFound,
        now = now,
        raceBoard = raceBoard,
        raceBoardError = raceBoardError,
        raceShown = choice?.shown == true,
        raceChoosing = flights.isRunning(RaceChoosing),
        raceRefused = raceRefused,
        canChooseRace = races.canChoose,
    ) { e ->
        when (e) {
            ClubEventEvent.Back -> navigator.pop()
            ClubEventEvent.Retry -> reload.retry()
            is ClubEventEvent.Answer -> {
                val groups = event?.paceGroups.orEmpty()
                if (e.answer != RsvpAnswer.NOT_GOING && groups.isNotEmpty() && groups.none { it.id == group }) {
                    choosingGroupFor = e.answer
                } else {
                    send(e.answer, group)
                }
            }
            ClubEventEvent.ChooseGroup ->
                choosingGroupFor = RsvpAnswer.of(answer)?.takeIf { it != RsvpAnswer.NOT_GOING } ?: RsvpAnswer.GOING
            is ClubEventEvent.GroupChosen -> {
                // From the ask-first sheet, the answer it waited on; from the bar's chip, the answer already given.
                val waiting = choosingGroupFor ?: RsvpAnswer.of(answer)?.takeIf { it != RsvpAnswer.NOT_GOING }
                choosingGroupFor = null
                if (e.group != null && waiting != null) send(waiting, e.group)
            }
            ClubEventEvent.SignInAgain -> flights.launch(ClubEventEvent.SignInAgain) { auth.signInAgain() }
            ClubEventEvent.ShowAll -> showingAll = true
            is ClubEventEvent.OpenMember -> navigator.goTo(ProfileScreen(e.did))
            ClubEventEvent.OpenClub -> navigator.goTo(ClubScreen(screen.club))
            ClubEventEvent.Edit -> navigator.goTo(ClubEventEditScreen(screen.club, screen.rkey))
            is ClubEventEvent.Ask -> confirm = e.confirm
            is ClubEventEvent.Confirmed -> {
                val asked = confirm
                confirm = null
                if (e.yes && asked != null) act(asked)
            }
            ClubEventEvent.SignInAsClub -> signInFlow.start()
            ClubEventEvent.LoadMoreActivities -> whoWent.loadMore()
            ClubEventEvent.RetryActivities -> whoWent.retry()
            is ClubEventEvent.Activity -> activityEvents(e.event)
            ClubEventEvent.DismissError -> error = null
            is ClubEventEvent.ShowOnResults -> {
                raceRefused = false
                error = null
                flights.launchOrSignInAgain(RaceChoosing, UiError.Kind.SaveRaceChoice, { raceRefused = true }, { error = it }) {
                    races.setShown(screen.uri, e.shown, choice?.record)
                }
            }
            ClubEventEvent.OpenRaceBoard -> navigator.goTo(RaceBoardScreen(screen.club, screen.rkey, event?.name))
            is ClubEventEvent.OpenSegment -> navigator.goTo(SegmentScreen(e.uri))
            is ClubEventEvent.OpenResult -> navigator.goTo(ActivityDetailScreen(e.activity))
        }
    }
}

private fun GetEvent.Output.toPage() = ClubEventPage(event, club, clubCover, attendees?.toImmutableList())

/** An answer on its way. */
private object EventAnswering

/** A choice to be shown on a race's results on its way. */
private object RaceChoosing

/** Cancel or Delete on its way. */
private object EventActing
