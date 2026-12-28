package io.github.solcott.activitytracker.app.trim

import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.activity.trim.TrimPreview
import io.github.solcott.activitytracker.data.units.DistanceFieldValue
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.parseClock

/**
 * The exact value of one end of a trim (feed/activity-trim), as typed and stepped: a time into the activity by time, and a distance in the
 * athlete's unit by distance.
 */
internal object TrimValues {
    /** The [start] or the end's value as the field shows it. */
    fun format(editor: TrimEditor, start: Boolean, units: UnitSystem): String {
        val seconds = if (start) editor.from else editor.to
        val meters = if (start) editor.fromMeters else editor.toMeters
        return when {
            editor.byDistance && meters != null -> {
                DistanceFieldValue.format(meters, units, DISTANCE_DECIMALS, separator = '.')
            }
            else -> StatText.duration(seconds.toLong())
        }
    }

    /** The second [text] puts the [start] or the end at, or null when it doesn't read as the field's value. */
    fun parse(text: String, editor: TrimEditor, preview: TrimPreview, start: Boolean, units: UnitSystem): Int? {
        val typed = text.trim()
        val distance = preview.distance
        return when {
            editor.byDistance && distance != null -> {
                val meters = DistanceFieldValue.parse(typed, units)?.takeIf { it >= 0 } ?: return null
                if (start) distance.startAt(meters) else distance.endAt(meters)
            }
            else -> durationSeconds(typed)
        }
    }

    /** The second one step [later] or earlier moves the [start] or the end to: 10 s by time, a tenth of a km or mi by distance. */
    fun step(editor: TrimEditor, preview: TrimPreview, start: Boolean, later: Boolean, units: UnitSystem): Int {
        val sign = if (later) 1 else -1
        val distance = preview.distance
        val meters = if (start) editor.fromMeters else editor.toMeters
        if (editor.byDistance && distance != null && meters != null) {
            val target = (meters + sign * TrimTexts.distanceStepMeters(units)).coerceIn(0.0, distance.total)
            return if (start) distance.startAt(target) else distance.endAt(target)
        }
        return (if (start) editor.from else editor.to) + sign * TrimTexts.TIME_STEP_SECONDS
    }

    /**
     * The second the [nudge] (its `repeat`-th step of a held button) moves the start or the end to, later or earlier:
     * [TrimTexts.nudgeSeconds] by time, [TrimTexts.nudgeMeters] by distance, always reaching another sample there.
     */
    fun nudge(editor: TrimEditor, preview: TrimPreview, nudge: TrimEvent.Nudge): Int {
        val seconds = if (nudge.start) editor.from else editor.to
        val distance = preview.distance
        if (editor.byDistance && distance != null) {
            return distance.nudge(seconds, nudge.start, nudge.later, TrimTexts.nudgeMeters(nudge.repeat, nudge.units))
        }
        val step = TrimTexts.nudgeSeconds(nudge.repeat)
        return if (nudge.later) seconds + step else seconds - step
    }

    /** `h:mm:ss`, `m:ss` or whole seconds as seconds. */
    private fun durationSeconds(text: String): Int? = parseClock(text)?.takeIf { it <= Int.MAX_VALUE }?.toInt()

    private const val DISTANCE_DECIMALS = 2
}
