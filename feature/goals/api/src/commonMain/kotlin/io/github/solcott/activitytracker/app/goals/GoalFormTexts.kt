package io.github.solcott.activitytracker.app.goals

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.parseClock
import io.github.solcott.activitytracker.data.units.parseDecimal
import io.github.solcott.activitytracker.lexicon.app.GoalEvent
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalTarget
import io.github.solcott.activitytracker.lexicon.app.firstDay
import io.github.solcott.activitytracker.lexicon.app.repeats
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
)

/** The new goal form's rules: the record its fields make, and the lines it shows. */
object GoalFormTexts {
    private const val SECONDS_PER_HOUR = 3600
    private const val FEET_PER_METER = 3.28084

    /** The target field's label in the goal's unit. */
    fun targetLabel(kind: String, measure: String, units: UnitSystem): AppText =
        when {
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
        val shown =
            when {
                record.kind == GoalKind.SESSIONS -> value.toDouble()
                record.measure == GoalMeasure.MOVING_TIME -> value.toDouble() / SECONDS_PER_HOUR
                record.measure == GoalMeasure.ELEVATION_GAIN -> UnitConversions.toElevationUnit(value.toDouble(), units)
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
        if (fields.kind == GoalKind.EVENT) event(fields, units, today, now, base) else volume(fields, units, today, now, base)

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
