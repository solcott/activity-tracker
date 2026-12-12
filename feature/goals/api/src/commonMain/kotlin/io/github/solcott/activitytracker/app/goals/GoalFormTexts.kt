package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatClock
import io.github.solcott.activitytracker.data.units.parseClock
import io.github.solcott.activitytracker.data.units.parseDecimal
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.BEST_EFFORT_DISTANCES
import io.github.solcott.activitytracker.lexicon.app.GoalEvent
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMark
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalTarget
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.firstDay
import io.github.solcott.activitytracker.lexicon.app.repeats
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.math.roundToInt
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject

/** The fields of the new goal form, as typed (goals/goals-page). */
data class GoalFormFields(
    val kind: String,
    val sports: ImmutableList<String>,
    val measure: String,
    val span: GoalSpan,
    val every: String,
    val start: LocalDate?,
    val end: LocalDate?,
    val eventDate: LocalDate?,
    val target: String,
    val eventDistance: String,
    val eventTime: String,
    val name: String,
    /** Say when it's met (goals/goal-met-marks): off unless the athlete turns it on. */
    val sayWhenMet: Boolean = false,
    /** A mark's `MarkSubject` (goals/goal-marks). */
    val subject: String = MarkSubject.SEGMENT_TIME,
    /** A segment time's segment. */
    val segment: MarkSegment? = null,
    /** A distance time's meters, one of [ActivityRecord.BEST_EFFORT_DISTANCES]. */
    val distance: Int = DEFAULT_MARK_DISTANCE,
)

/** A distance time's distance until one is chosen: 5 km. */
const val DEFAULT_MARK_DISTANCE = 5_000

/** A segment a segment time may be set on: the athlete's starred segments and those they have efforts on. */
@Immutable data class MarkSegment(val uri: String, val cid: String, val name: String)

/** The new goal form's rules: the record its fields make, and the lines it shows. */
@Suppress("TooManyFunctions") // One builder per kind of goal and one per field it reads back, so both UIs and the presenter ask the same.
object GoalFormTexts {
    private const val SECONDS_PER_HOUR = 3600
    private const val FEET_PER_METER = 3.28084

    /** The target field's label in the goal's unit. */
    fun targetLabel(kind: String, measure: String, units: UnitSystem, subject: String? = null): AppText =
        when {
            kind == GoalKind.MARK -> AppText.named(if (subject == MarkSubject.FTP) "goal_target_watts" else "goal_target_time")
            kind == GoalKind.SESSIONS -> AppText.named("goal_target_sessions")
            measure == GoalMeasure.MOVING_TIME -> AppText.named("goal_target_hours")
            measure == GoalMeasure.ELEVATION_GAIN ->
                AppText.named(if (units == UnitSystem.Imperial) "goal_target_feet" else "goal_target_meters")
            else -> AppText.named(if (units == UnitSystem.Imperial) "goal_target_miles" else "goal_target_kilometers")
        }

    /** The target in the record's unit (meters, seconds or sessions) from what was typed in the athlete's [units]; null unless positive. */
    fun target(kind: String, measure: String, typed: String, units: UnitSystem): Int? {
        val value = parseDecimal(typed)?.takeIf { it > 0 } ?: return null
        val stored =
            when {
                kind == GoalKind.SESSIONS -> value
                measure == GoalMeasure.MOVING_TIME -> value * SECONDS_PER_HOUR
                measure == GoalMeasure.ELEVATION_GAIN -> if (units == UnitSystem.Imperial) value / FEET_PER_METER else value
                else -> UnitConversions.fromDistanceUnit(value, units)
            }
        return stored.roundToInt().takeIf { it > 0 }
    }

    /** What a stored target shows as in the field. */
    fun typedTarget(record: GoalRecord, units: UnitSystem): String {
        val value = record.targets?.lastOrNull()?.value ?: return ""
        return if (record.kind == GoalKind.MARK) typedMark(record, value)
        else typedAmount(value, record.measure, sessions = record.kind == GoalKind.SESSIONS, units)
    }

    /** A mark's stored target as typed: an FTP's watts, else a time as m:ss or h:mm:ss. */
    private fun typedMark(record: GoalRecord, value: Int): String =
        if (record.mark?.subject == MarkSubject.FTP) value.toString() else formatClock(value.toLong())

    /**
     * A stored amount as its field shows it, in [units]: a count of [sessions] as it is, else [measure]'s hours, climb or distance, to a
     * tenth at most. A goal's target and a club goal's.
     */
    fun typedAmount(value: Int, measure: String?, sessions: Boolean, units: UnitSystem): String {
        val shown =
            when {
                sessions -> value.toDouble()
                measure == GoalMeasure.MOVING_TIME -> value.toDouble() / SECONDS_PER_HOUR
                measure == GoalMeasure.ELEVATION_GAIN -> UnitConversions.toElevationUnit(value.toDouble(), units)
                else -> UnitConversions.toDistanceUnit(value.toDouble(), units)
            }
        val whole = shown.roundToInt()
        return if (kotlin.math.abs(shown - whole) < ROUNDING) whole.toString() else ((shown * TENTHS).roundToInt() / TENTHS).toString()
    }

    private const val ROUNDING = 0.05
    private const val TENTHS = 10.0

    /**
     * The goal [fields] make on [today], or null while one it needs is missing or invalid. A changed goal keeps [base]'s pauses, skips and
     * past targets and the fields a newer client added, adding the new target from the current period when it differs.
     */
    fun record(fields: GoalFormFields, units: UnitSystem, today: LocalDate, now: Instant, base: GoalRecord? = null): GoalRecord? =
        when (fields.kind) {
            GoalKind.EVENT -> event(fields, units, today, now, base)
            GoalKind.MARK -> mark(fields, today, now, base)
            else -> volume(fields, units, today, now, base)
        }

    /** A mark's target from what was typed: a time as m:ss or h:mm:ss, an FTP in whole watts; null unless positive. */
    fun markTarget(subject: String, typed: String): Int? =
        if (subject == MarkSubject.FTP) {
            parseDecimal(typed)?.takeIf { it > 0 }?.roundToInt()
        } else {
            parseClock(typed)?.takeIf { it > 0 }?.toInt()
        }

    /**
     * A mark goal (goals/goal-marks): its subject with a segment time's segment or a distance time's distance, a target, and an optional By
     * date. A changed mark whose subject this version doesn't know keeps [base]'s mark as it was.
     */
    @Suppress("ReturnCount") // Each missing field returns as soon as it shows.
    private fun mark(fields: GoalFormFields, today: LocalDate, now: Instant, base: GoalRecord?): GoalRecord? {
        val kept = base?.mark?.takeIf { it.subject !in MarkSubject.all }
        val subject = kept?.subject ?: fields.subject
        val keptTarget = base?.targets?.lastOrNull()?.value
        val target = (if (kept != null) keptTarget else markTarget(subject, fields.target)) ?: return null
        val mark = kept ?: markOf(subject, fields)?.copy(unknownFields = base?.mark?.unknownFields ?: JsonObject(emptyMap())) ?: return null
        val start = base?.start?.let(LocalDate::parse) ?: today
        val end = fields.end?.let { if (it >= start) it else return null }
        return GoalRecord(
            kind = GoalKind.MARK,
            createdAt = base?.createdAt ?: now,
            name = fields.name.trim().ifEmpty { null },
            sports = listOf(Sport.RUN).takeIf { subject == MarkSubject.DISTANCE_TIME },
            start = start.toString(),
            end = end?.toString(),
            targets = targets(base, target, start),
            mark = mark,
            sayWhenMet = fields.sayWhenMet.takeIf { it && MarkTexts.canSayWhenMet(subject) },
            endedAt = base?.endedAt,
            unknownFields = base?.unknownFields ?: JsonObject(emptyMap()),
        )
    }

    /** A known [subject]'s mark from [fields]: a segment time's segment, a distance time's standard distance; null while one is missing. */
    private fun markOf(subject: String, fields: GoalFormFields): GoalMark? =
        when (subject) {
            MarkSubject.SEGMENT_TIME -> fields.segment?.let { GoalMark(subject, segment = StrongRef(AtUri(it.uri), Cid(it.cid))) }
            MarkSubject.DISTANCE_TIME ->
                fields.distance.takeIf { it in ActivityRecord.BEST_EFFORT_DISTANCES }?.let { GoalMark(subject, distance = it) }
            else -> GoalMark(subject)
        }

    @Suppress("ReturnCount") // Each missing field returns as soon as it shows.
    private fun event(fields: GoalFormFields, units: UnitSystem, today: LocalDate, now: Instant, base: GoalRecord?): GoalRecord? {
        val date = fields.eventDate ?: return null
        val distance =
            parseDecimal(fields.eventDistance)?.takeIf { it > 0 }?.let { UnitConversions.fromDistanceUnit(it, units).roundToInt() }
        if (fields.eventDistance.isNotBlank() && distance == null) return null
        val time = fields.eventTime.takeIf { it.isNotBlank() }?.let { parseClock(it)?.toInt() ?: return null }
        return GoalRecord(
            kind = GoalKind.EVENT,
            createdAt = base?.createdAt ?: now,
            name = fields.name.trim().ifEmpty { null },
            sports = fields.sports.ifEmpty { null },
            start = base?.start ?: today.toString(),
            event = GoalEvent(date = date.toString(), distance = distance, time = time),
            pauses = base?.pauses,
            sayWhenMet = fields.sayWhenMet.takeIf { it },
            endedAt = base?.endedAt,
            unknownFields = base?.unknownFields ?: JsonObject(emptyMap()),
        )
    }

    @Suppress("ReturnCount") // Each missing field returns as soon as it shows.
    private fun volume(fields: GoalFormFields, units: UnitSystem, today: LocalDate, now: Instant, base: GoalRecord?): GoalRecord? {
        val target = target(fields.kind, fields.measure, fields.target, units) ?: return null
        val repeating = fields.span == GoalSpan.Repeating
        val start = if (repeating) base?.start?.let(LocalDate::parse) ?: today else fields.start ?: return null
        val end = if (repeating) null else fields.end?.takeIf { it >= start } ?: return null
        return GoalRecord(
            kind = fields.kind,
            createdAt = base?.createdAt ?: now,
            name = fields.name.trim().ifEmpty { null },
            sports = fields.sports.ifEmpty { null },
            measure = fields.measure.takeIf { fields.kind == GoalKind.VOLUME },
            every = fields.every.takeIf { repeating },
            start = start.toString(),
            end = end?.toString(),
            targets = targets(base, target, if (repeating) today else start),
            pauses = base?.pauses,
            skips = base?.skips?.takeIf { repeating },
            sayWhenMet = fields.sayWhenMet.takeIf { it },
            endedAt = base?.endedAt,
            unknownFields = base?.unknownFields ?: JsonObject(emptyMap()),
        )
    }

    private fun targets(base: GoalRecord?, target: Int, from: LocalDate): List<GoalTarget> {
        val kept = base?.targets.orEmpty()
        if (kept.lastOrNull()?.value == target) return kept
        val firstDay = base?.takeIf { it.repeats }?.firstDay
        val since = if (firstDay != null && from < firstDay) firstDay else from
        return kept.filter { LocalDate.parse(it.from) < since } + GoalTarget(from = since.toString(), value = target)
    }

    /**
     * How the [draft]'s target compares with what the athlete did in their last periods ([history], oldest first): "You'd have met it 3 of
     * the last 8 weeks", or "Nothing counted in the last 8 weeks" when none of them had anything. Null for an event, a one-span goal, or
     * with no history.
     */
    @Suppress("ReturnCount") // Each missing part returns as soon as it shows.
    fun historyLine(draft: GoalRecord?, history: List<Int>, units: UnitSystem): AppText? {
        draft?.takeIf { it.repeats } ?: return null
        if (history.isEmpty()) return null
        val target = draft.targets?.lastOrNull()?.value ?: return null
        val met = history.count { it >= target }
        val best = history.max()
        val period = AppText.count("goal_periods_${draft.every}", history.size)
        return if (best == 0) {
            AppText.named("goal_history_nothing", period)
        } else if (met == 0) {
            AppText.named("goal_history_never", period, GoalTexts.value(draft, best.toLong(), units))
        } else {
            AppText.named("goal_history_would_meet", AppText.whole(met), period)
        }
    }
}
