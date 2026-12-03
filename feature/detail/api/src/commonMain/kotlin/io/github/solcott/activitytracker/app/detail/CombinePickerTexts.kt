package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.activityType
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.TimeZone

/**
 * What the combine picker says (feed/combined-activities, dev/shared-display-text): its title, the explanation, the empty message, and each
 * candidate's lines. The Compose picker and the native one ask these.
 */
object CombinePickerTexts {
    val title: AppText = AppText.named("combine_title")
    val explained: AppText = AppText.named("combine_explained")

    /** The explanation as one line, with the rest under More (DESIGN.md "Explanations"). */
    val explanation: ExplanationText = ExplanationText(AppText.named("combine_explained_line"), AppText.named("combine_explained"))

    /** Each candidate's action. */
    val combine: AppText = AppText.named("combine_pick_action")
    val none: AppText = AppText.named("combine_none")

    /** A candidate's title, else its type's name. */
    fun heading(activity: ActivityView): AppText =
        activity.record.title?.let(AppText::written) ?: LabelText.activityType(activity.record.activityType)

    /** "Today at 7:05 AM · 1:02:03": when it started, on its own clock, and how long it took. */
    fun detail(activity: ActivityView, now: Instant, zone: TimeZone): AppText {
        val record = activity.record
        val start = FigureValue.StartTime(record.startedAt.epochSeconds, record.utcOffset, dateOnly = false)
        return AppText.named(
            "combine_row",
            FigureTexts.value(start, UnitSystem.Metric, now, zone),
            AppText.written(StatText.duration(record.elapsedTime)),
        )
    }

    /** Its type, for its icon. */
    fun type(activity: ActivityView): ActivityType = activity.record.activityType

    /** The device it was recorded on, when it named one. */
    fun device(activity: ActivityView): AppText? = activity.record.device?.let(AppText::written)

    /** [activity] is the one being combined, and shows a spinner. */
    fun isCombining(state: CombinePickerState, activity: ActivityView): Boolean = state.combining == activity.uri

    /** Candidates can be picked: none is being combined. */
    fun picks(state: CombinePickerState): Boolean = state.combining == null

    /**
     * How [activity] sits beside this one ([own]): "Overlaps 7:12 AM to 8:15 AM" on this one's clock, else how long after this one ends it
     * starts, or before this one starts it ends.
     */
    fun overlap(own: ActivitySpan, activity: ActivityView): AppText {
        val other = ActivitySpan.of(activity.record)
        val from = maxOf(own.startEpochSeconds, other.startEpochSeconds)
        val to = minOf(own.endEpochSeconds, other.endEpochSeconds)
        return when {
            to > from -> {
                AppText.named(
                    "combine_overlaps",
                    AppText.Time(from, own.utcOffsetMinutes),
                    AppText.Time(to, own.utcOffsetMinutes),
                )
            }

            other.startEpochSeconds >= own.endEpochSeconds -> {
                AppText.named("combine_starts_after", DurationText.approximate((other.startEpochSeconds - own.endEpochSeconds).seconds))
            }

            else -> {
                AppText.named("combine_ends_before", DurationText.approximate((own.startEpochSeconds - other.endEpochSeconds).seconds))
            }
        }
    }

    /** [activity]'s lanes on the picker's axis, beside this one; null until this one's span is known. */
    fun lanes(state: CombinePickerState, activity: ActivityView): CombineLane? =
        state.span?.let { CombineLanes.of(it, state.candidates, activity) }

    /** [activity]'s overlap in words ([overlap]); null until this one's span is known. */
    fun overlap(state: CombinePickerState, activity: ActivityView): AppText? = state.span?.let { overlap(it, activity) }

    /** What picking [activity] sends. */
    fun pick(activity: ActivityView): CombinePickerEvent = CombinePickerEvent.Pick(activity.uri)
}
