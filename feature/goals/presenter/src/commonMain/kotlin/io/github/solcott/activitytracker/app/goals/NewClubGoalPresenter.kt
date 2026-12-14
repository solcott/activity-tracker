package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.rememberClubSignInFlow
import io.github.solcott.activitytracker.app.edit.rememberDiscardGuard
import io.github.solcott.activitytracker.app.rememberFormSeed
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubGoalsScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.GroupSessionRefusedException
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.goals.ClubGoalDraft
import io.github.solcott.activitytracker.data.goals.ClubGoalRepository
import io.github.solcott.activitytracker.data.goals.HeldClubGoalForm
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ClubGoalMeasure
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.GetClubSpanTotals
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.clubGoalMeasureFits
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.isOpen
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.dataresult.Outcome
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.hasLoaded
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/**
 * The new club goal form (goals/club-goals), or Change for [NewClubGoalScreen.uri]: the club, the goal's name, sport, measure, target and
 * span, and who will see it by the club's visibility. Add goal writes it as the club through the owner's or admin's group session and
 * leaves; a goal whose span has passed can't be changed. Cancel asks before dropping entered fields.
 */
@CircuitInject(NewClubGoalScreen::class, SessionScope::class)
@Composable
@Suppress("CyclomaticComplexMethod", "LongMethod") // One branch per field's event.
fun NewClubGoalPresenter(
    screen: NewClubGoalScreen,
    navigator: Navigator,
    clubGoals: ClubGoalRepository,
    clubs: ClubRepository,
    unitsRepository: UnitsRepository,
    clubSignIn: ClubSignIn,
): NewClubGoalState {
    val uri = screen.uri?.let(::AtUri)
    val reload = rememberReload()
    val units by unitsRepository.units.collectAsState()
    val content =
        produceRetainedContentState<NewClubGoalSubject?>(null, reload.key) {
            val club = clubs.clubOutcome(screen.club).map { outcome -> outcome.mapData { it.basic } }
            if (uri == null) {
                club.map { outcome -> outcome.mapData { NewClubGoalSubject(it) } }
            } else {
                club.combine(clubGoals.goalOutcome(uri)) { c, g ->
                    when {
                        c !is Outcome.Data -> c.mapData { NewClubGoalSubject(it) }
                        g !is Outcome.Data -> g.mapData { NewClubGoalSubject(c.data) }
                        else ->
                            Outcome.Data(
                                NewClubGoalSubject(
                                    c.data,
                                    g.data.goal.record,
                                    ended = !ClubGoalStatus.isOpen(g.data.goal.status),
                                ),
                                g.origin,
                            )
                    }
                }
            }
        }
    var sport by rememberRetained { mutableStateOf<String?>(null) }
    var measure by rememberRetained { mutableStateOf(ClubGoalMeasure.DISTANCE) }
    var start by rememberRetained { mutableStateOf(goalDate(null)) }
    var end by rememberRetained { mutableStateOf(goalDate(null)) }
    val name = rememberTextFieldState()
    val target = rememberTextFieldState()
    var incomplete by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    // Set when saving needs a session as the club that this device lacks, or one from before goals (design D6): the form offers Sign in
    // as the club, and saves once it comes back signed in.
    var needsClubSignIn by rememberRetained { mutableStateOf(false) }
    // Set when a sign-in as the club comes back before the held form does (a new page on the web), so the form saves once restored.
    var clubSignedIn by rememberRetained { mutableStateOf(false) }
    val flights = rememberSingleFlight()
    val discard = rememberDiscardGuard(navigator)

    fun fields() = ClubGoalFormFields(name.text.toString(), sport, measure, target.text.toString(), start, end)

    // What the form is compared with for Cancel: the goal as read once seeded, or a new goal's blank form as first composed.
    val blank = rememberRetained { fields() }
    var seedValues by rememberRetained { mutableStateOf<ClubGoalFormFields?>(null) }
    val seed =
        rememberFormSeed(content) { subject ->
            val record = subject.goal ?: return@rememberFormSeed
            sport = record.sport
            measure = record.measure
            start = goalDate(record.start)
            end = goalDate(record.end)
            name.setTextAndPlaceCursorAtEnd(record.name)
            target.setTextAndPlaceCursorAtEnd(typedTarget(record, units))
            seedValues = fields()
        }
    val current = fields()
    val draft = current.draft(units)
    val edited = current != (seedValues ?: blank)
    val saving = flights.isRunning(NewClubGoalEvent.Save)

    // What the club did in the two spans as long as the goal's before it, asked once the sport and dates settle; the last answer stays
    // while a new one loads, and a failure or a span that doesn't fit a club goal shows nothing.
    var recentSpans by rememberRetained { mutableStateOf<GetClubSpanTotals.Output?>(null) }
    val clubDid = content.data?.club?.did
    LaunchedEffect(clubDid, sport, start, end) {
        val club = clubDid ?: return@LaunchedEffect
        val first = start
        val last = end
        if (first == null || last == null || !NewClubGoalTexts.spanFits(first, last)) {
            recentSpans = null
            return@LaunchedEffect
        }
        delay(RECENT_SPANS_DEBOUNCE)
        recentSpans = runSuspendCatching { clubGoals.recentSpans(club, sport, first, last) }.getOrNull()
    }

    fun save() {
        val chosen = draft
        val subject = content.data
        if (chosen == null || subject == null) {
            incomplete = true
            return
        }
        if (subject.ended) return
        error = null
        flights.launch(NewClubGoalEvent.Save) {
            runSuspendCatching {
                if (uri == null) {
                    clubGoals.create(subject.club.did, chosen, shownAs = subject.club)
                } else {
                    clubGoals.goal(uri).goal.let { clubGoals.edit(it, chosen) }
                }
            }
                .onSuccess {
                    needsClubSignIn = false
                    runSuspendCatching { clubGoals.dropHeldForm() }
                    navigator.pop()
                }
                .onFailure {
                    if (it is GroupSessionRefusedException || it is ClubGoalsScopeMissingException) {
                        needsClubSignIn = true
                        clubSignedIn = false
                    } else error = uiErrorOf(UiError.Kind.SaveGoal, it)
                }
        }
    }

    val signInFlow =
        rememberClubSignInFlow(
            content.data?.club?.did,
            clubSignIn,
            flights,
            onSignedIn = {
                if (needsClubSignIn) {
                    needsClubSignIn = false
                    save()
                } else clubSignedIn = true
            },
            onError = { error = it },
        )

    // The form as typed when the browser left to sign in as the club, which on the web comes back as a new page: laid over the seed once
    // the goal has loaded, still needing that sign-in, so the save goes on once it lands.
    LaunchedEffect(content.hasLoaded) {
        val club = content.data?.club?.did ?: return@LaunchedEffect
        val held = runSuspendCatching { clubGoals.takeHeldForm(club, uri) }.getOrNull() ?: return@LaunchedEffect
        name.setTextAndPlaceCursorAtEnd(held.name)
        sport = held.sport
        measure = held.measure
        target.setTextAndPlaceCursorAtEnd(held.target)
        start = held.start
        end = held.end
        // The sign-in may have come back before the form did: then save now, else when it lands.
        if (clubSignedIn) {
            clubSignedIn = false
            save()
        } else needsClubSignIn = true
    }
    return NewClubGoalState(
        content = content,
        isNew = uri == null,
        name = name,
        sport = sport,
        measure = measure,
        target = target,
        start = start,
        end = end,
        units = units,
        draft = draft?.let { recordOf(it, seed?.goal) },
        incomplete = incomplete,
        saving = saving,
        confirmDiscard = discard.confirming,
        edited = edited,
        error = error,
        needsClubSignIn = needsClubSignIn,
        signingIn = signInFlow.signingIn,
        recentSpans = recentSpans,
    ) { event ->
        when (event) {
            NewClubGoalEvent.Back -> discard.back(edited, saving = saving)
            NewClubGoalEvent.Discard -> discard.discard()
            NewClubGoalEvent.KeepEditing -> discard.keepEditing()
            NewClubGoalEvent.Retry -> reload.retry()
            is NewClubGoalEvent.SportChosen -> {
                sport = event.sport
                if (!clubGoalMeasureFits(measure, sport)) measure = ClubGoalMeasure.MOVING_TIME
            }
            is NewClubGoalEvent.MeasureChosen -> if (clubGoalMeasureFits(event.measure, sport)) measure = event.measure
            is NewClubGoalEvent.StartChanged -> start = event.date
            is NewClubGoalEvent.EndChanged -> end = event.date
            NewClubGoalEvent.Save -> save()
            NewClubGoalEvent.SignInAsClub -> {
                val club = content.data?.club?.did
                clubSignedIn = false
                if (club != null) {
                    flights.launch(HoldForm) {
                        runSuspendCatching {
                            clubGoals.holdForm(
                                HeldClubGoalForm(club, uri, name.text.toString(), sport, measure, target.text.toString(), start, end),
                            )
                        }
                        signInFlow.start()
                    }
                }
            }
            NewClubGoalEvent.DismissError -> error = null
        }
    }
}

/** The form's fields as typed, compared for Cancel and read into a [ClubGoalDraft]. */
/** Keeping the form before the browser leaves to sign in as the club. */
private object HoldForm

/** How long the sport and dates stay unchanged before the form asks what the club did in spans as long as the goal's. */
internal val RECENT_SPANS_DEBOUNCE = 400.milliseconds

private data class ClubGoalFormFields(
    val name: String,
    val sport: String?,
    val measure: String,
    val target: String,
    val start: LocalDate?,
    val end: LocalDate?,
) {
    /** The draft, or null while a field is missing or breaks a rule the AppView holds a club goal to. */
    fun draft(units: UnitSystem): ClubGoalDraft? {
        val kind = if (measure == ClubGoalMeasure.COUNT) GoalKind.SESSIONS else GoalKind.VOLUME
        val stored = GoalFormTexts.target(kind, measure, target, units)
        if (start == null || end == null || stored == null) return null
        return ClubGoalDraft(name.trim(), measure, stored, start, end, sport).takeIf { it.isValid }
    }
}

/** The record the draft saves as, for the save bar's name; the repository builds its own from the draft. */
private fun recordOf(draft: ClubGoalDraft, base: ClubGoalRecord?): ClubGoalRecord =
    ClubGoalRecord(
        draft.name,
        measure = draft.measure,
        target = draft.target,
        start = draft.start.toString(),
        end = draft.end.toString(),
        createdAt = base?.createdAt ?: Instant.fromEpochMilliseconds(0),
        sport = draft.sport,
    )

/** A stored target as the field shows it, in the athlete's units. */
private fun typedTarget(record: ClubGoalRecord, units: UnitSystem): String =
    GoalFormTexts.typedAmount(record.target, record.measure, sessions = record.measure == ClubGoalMeasure.COUNT, units)
