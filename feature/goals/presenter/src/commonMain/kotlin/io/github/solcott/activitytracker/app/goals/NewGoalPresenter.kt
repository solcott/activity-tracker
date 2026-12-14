package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.rememberDiscardGuard
import io.github.solcott.activitytracker.app.formContent
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.readyFormContent
import io.github.solcott.activitytracker.app.rememberFormSeed
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.segments.SegmentStars
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.data.units.formatClock
import io.github.solcott.activitytracker.data.units.formatDecimal
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.GetMarkPreview
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.app.repeats
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.dataresult.Outcome
import io.github.solcott.dataresult.dataOrNull
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlin.time.Clock
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/**
 * The new goal form (goals/goals-page), or Change the goal for [NewGoalScreen.uri]. The record is built from the fields as typed
 * ([GoalFormTexts.record]); a repeating volume or sessions goal compares its target with the athlete's last 8 periods, read again as the
 * kind, measure, period and sports change. Add goal queues the goal at Only me unless the athlete chose otherwise, and leaves.
 */
@CircuitInject(NewGoalScreen::class, SessionScope::class)
@Composable
@Suppress("CyclomaticComplexMethod", "LongMethod", "LongParameterList") // One branch per field's event.
fun NewGoalPresenter(
    screen: NewGoalScreen,
    navigator: Navigator,
    goals: GoalRepository,
    unitsRepository: UnitsRepository,
    stars: SegmentStars,
    segmentRepository: SegmentRepository,
    clock: Clock,
): NewGoalState {
    val uri = screen.uri?.let(::AtUri)
    val reload = rememberReload()
    val units by unitsRepository.units.collectAsState()
    val today = remember { goals.today() }
    val loaded =
        produceRetainedContentState<GoalView?>(null, reload.key) {
            uri?.let { goals.goalOutcome(it).map { outcome -> outcome.mapData { it.goal } } } ?: emptyFlow()
        }
    val presetSegment = screen.segment.takeIf { uri == null }
    var kind by rememberRetained {
        mutableStateOf(if (presetSegment != null) GoalKind.MARK else screen.kind?.takeIf { it in goalKinds } ?: GoalKind.VOLUME)
    }
    var sports by rememberRetained { mutableStateOf(emptyList<String>()) }
    var measure by rememberRetained { mutableStateOf(GoalMeasure.DISTANCE) }
    var span by rememberRetained { mutableStateOf(GoalSpan.Repeating) }
    var every by rememberRetained { mutableStateOf(GoalEvery.WEEK) }
    var start by rememberRetained { mutableStateOf<LocalDate?>(null) }
    var end by rememberRetained { mutableStateOf<LocalDate?>(null) }
    var eventDate by rememberRetained { mutableStateOf<LocalDate?>(null) }
    var visibility by rememberRetained { mutableStateOf(Visibility.SELF) }
    var sayWhenMet by rememberRetained { mutableStateOf(false) }
    var subject by rememberRetained { mutableStateOf(MarkSubject.SEGMENT_TIME) }
    var segment by rememberRetained { mutableStateOf<MarkSegment?>(null) }
    var distance by rememberRetained { mutableStateOf(DEFAULT_MARK_DISTANCE) }
    val target = rememberTextFieldState()
    val eventDistance = rememberTextFieldState()
    val eventTime = rememberTextFieldState()
    val name = rememberTextFieldState()
    var incomplete by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val discard = rememberDiscardGuard(navigator)

    fun fields() =
        GoalFormFields(
            kind = kind,
            sports = sports.toImmutableList(),
            measure = measure,
            span = span,
            every = every,
            start = start,
            end = end,
            eventDate = eventDate,
            target = target.text.toString(),
            eventDistance = eventDistance.text.toString(),
            eventTime = eventTime.text.toString(),
            name = name.text.toString(),
            sayWhenMet = sayWhenMet,
            subject = subject,
            segment = segment,
            distance = distance,
        )

    // What the form is compared with for Cancel: the goal as read once seeded, or a new goal's blank form as first composed.
    val blank = rememberRetained { fields() to visibility }
    var seedValues by rememberRetained { mutableStateOf<Pair<GoalFormFields, String>?>(null) }
    val seed =
        rememberFormSeed(loaded) { goal ->
            val record = goal.record
            kind = record.kind
            sports = record.sports.orEmpty()
            measure = record.measure ?: GoalMeasure.DISTANCE
            span = if (record.repeats || record.kind == GoalKind.EVENT) GoalSpan.Repeating else GoalSpan.Once
            every = record.every ?: GoalEvery.WEEK
            start = goalDate(record.start)
            end = goalDate(record.end)
            eventDate = goalDate(record.event?.date)
            visibility = goal.visibility ?: Visibility.SELF
            sayWhenMet = record.sayWhenMet == true
            record.mark?.let { mark ->
                subject = mark.subject
                // The record names no segment: its name is looked up below ([named]).
                segment = mark.segment?.let { MarkSegment(it.uri.value, it.cid.value, name = "") }
                distance = mark.distance ?: DEFAULT_MARK_DISTANCE
            }
            target.setTextAndPlaceCursorAtEnd(GoalFormTexts.typedTarget(record, units))
            eventDistance.setTextAndPlaceCursorAtEnd(
                record.event?.distance?.let { formatDecimal(UnitConversions.toDistanceUnit(it.toDouble(), units), 1) }.orEmpty(),
            )
            eventTime.setTextAndPlaceCursorAtEnd(record.event?.time?.let { formatClock(it.toLong()) }.orEmpty())
            name.setTextAndPlaceCursorAtEnd(record.name.orEmpty())
            seedValues = fields() to visibility
        }
    val current = fields()
    val draft = GoalFormTexts.record(current, units, today, clock.now(), seed?.record)
    val edited = (current to visibility) != (seedValues ?: blank)
    val compares = kind != GoalKind.EVENT && span == GoalSpan.Repeating
    val history by
        produceState(emptyList<Int>(), compares, kind, measure, every, sports) {
            value = emptyList()
            if (!compares) return@produceState
            value =
                runSuspendCatching { goals.historyPreview(kind, measure.takeIf { kind == GoalKind.VOLUME }, every, sports) }
                    .getOrDefault(emptyList())
        }
    val isMark = kind == GoalKind.MARK
    // The athlete's starred segments, looked up a few at a time, read once the form turns to a mark.
    val starred by
        produceState(emptyList<MarkSegment>(), isMark) {
            if (!isMark || !stars.canUse) return@produceState
            val refs = (stars.starredOutcome() as? Outcome.Data)?.data.orEmpty().take(MAX_STARRED_CHOICES)
            value = refs.mapNotNull { star -> segmentRepository.markSegment(star.segment.uri) }
        }
    // Their best for the mark as it stands and the segments they have efforts on, asked again as the subject, segment or distance changes.
    val preview by
        produceState<GetMarkPreview.Output?>(null, isMark, subject, segment?.uri, distance) {
            value = null
            if (!isMark) return@produceState
            value =
                runSuspendCatching {
                    goals.markPreview(
                        subject,
                        segment?.uri?.takeIf { subject == MarkSubject.SEGMENT_TIME }?.let(::AtUri),
                        distance.takeIf { subject == MarkSubject.DISTANCE_TIME },
                    )
                }
                    .getOrNull()
        }
    // A changed goal's segment, whose record keeps no name, as the AppView names it now.
    val named by
        produceState<MarkSegment?>(null, segment?.uri) {
            value = null
            val unnamed = segment?.takeIf { it.name.isEmpty() } ?: return@produceState
            value = segmentRepository.markSegment(AtUri(unnamed.uri))
        }
    val offered = starred + preview?.segments.orEmpty().map { MarkSegment(it.uri.value, it.cid.value, it.name) }
    // The chosen segment with its live name once known, always among the choices so every picker shows it: first when it's the preset
    // one or none of the others.
    val chosenSegment = segment?.let { chosen ->
        named?.takeIf { it.uri == chosen.uri } ?: offered.firstOrNull { it.uri == chosen.uri } ?: chosen
    }
    val leading = chosenSegment?.takeIf { it.name.isNotEmpty() && (presetSegment != null || offered.none { o -> o.uri == it.uri }) }
    val segments = (listOfNotNull(leading) + offered).distinctBy { it.uri }.toImmutableList()
    LaunchedEffect(presetSegment) {
        if (presetSegment == null || segment != null) return@LaunchedEffect
        segmentRepository.markSegment(AtUri(presetSegment))?.let { segment = it }
    }
    val saving = flights.isRunning(NewGoalEvent.Save)

    return NewGoalState(
        content = if (uri == null) readyFormContent() else loaded.formContent(seeded = seed != null),
        isNew = uri == null,
        kind = kind,
        sports = sports.toImmutableList(),
        measure = measure,
        span = span,
        every = every,
        start = start,
        end = end,
        eventDate = eventDate,
        target = target,
        eventDistance = eventDistance,
        eventTime = eventTime,
        name = name,
        visibility = visibility,
        units = units,
        sayWhenMet = sayWhenMet,
        subject = subject,
        segment = chosenSegment,
        distance = distance,
        segments = segments,
        markBest = preview?.best,
        draft = draft,
        history = (if (compares) history else emptyList()).toImmutableList(),
        incomplete = incomplete && draft == null,
        saving = saving,
        confirmDiscard = discard.confirming,
        edited = edited,
        error = error,
    ) { event ->
        when (event) {
            NewGoalEvent.Back -> discard.back(edited, saving = saving)
            NewGoalEvent.Discard -> discard.discard()
            NewGoalEvent.KeepEditing -> discard.keepEditing()
            NewGoalEvent.Retry -> reload.retry()
            is NewGoalEvent.KindChosen -> if (uri == null) kind = event.kind
            is NewGoalEvent.SportToggled -> sports = if (event.sport in sports) sports - event.sport else sports + event.sport
            is NewGoalEvent.MeasureChosen -> measure = event.measure
            is NewGoalEvent.SpanChosen -> span = event.span
            is NewGoalEvent.EveryChosen -> every = event.every
            is NewGoalEvent.StartChanged -> start = event.date
            is NewGoalEvent.EndChanged -> end = event.date
            is NewGoalEvent.EventDateChanged -> eventDate = event.date
            is NewGoalEvent.VisibilityChosen -> visibility = event.visibility
            is NewGoalEvent.SayWhenMetChanged -> sayWhenMet = event.on
            is NewGoalEvent.SubjectChosen -> if (uri == null) subject = event.subject
            is NewGoalEvent.SegmentChosen -> segment = event.segment
            is NewGoalEvent.DistanceChosen -> distance = event.meters
            NewGoalEvent.Save -> {
                val record = draft
                if (record == null) {
                    incomplete = true
                    return@NewGoalState
                }
                error = null
                flights.launchAction(NewGoalEvent.Save, UiError.Kind.SaveGoal, { error = it }) {
                    val goal = seed
                    if (goal == null) goals.add(record, visibility) else goals.edit(goal, record, visibility)
                    navigator.pop()
                }
            }
            NewGoalEvent.DismissError -> error = null
        }
    }
}

/** The segment at [uri] as a mark's choice, with its current name; null when it can't be read. */
private suspend fun SegmentRepository.markSegment(uri: AtUri): MarkSegment? = runSuspendCatching {
    segmentLookup(uri).dataOrNull()
}
    .getOrNull()
    ?.let { MarkSegment(it.uri.value, it.cid.value, it.name ?: it.record.name) }

/** How many starred segments the form looks up. */
private const val MAX_STARRED_CHOICES = 20
