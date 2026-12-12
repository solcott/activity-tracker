package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem

/**
 * The recording in progress as the shell shows it outside Record (ui/app-shell: iOS's tab bar accessory): the time recorded so far, pauses
 * left out, in whole seconds; the distance in metres; the sport's token (null for a recording kept before sports were); and whether it's
 * paused.
 */
@Immutable data class RecordingPill(val elapsedSeconds: Long, val distanceMeters: Double, val sport: String?, val paused: Boolean)

/**
 * What the recording pill says (ui/app-shell, dev/shared-display-text): the same figures Record's own sheet shows, the sport, its button
 * and the sentence a screen reader reads for it.
 */
object RecordingPillTexts {
    /** The time recorded: "24:31", "1:05:12". */
    fun time(pill: RecordingPill): AppText = AppText.written(StatText.duration(pill.elapsedSeconds))

    /** The distance in the athlete's units: "3.21 mi". */
    fun distance(pill: RecordingPill, units: UnitSystem): AppText = StatText.distance(pill.distanceMeters, units)

    /** The sport's name: "Run"; null for a recording with none. */
    fun sport(pill: RecordingPill): AppText? = pill.sport?.let(LabelText::sport)

    /** The pill's button: Pause, or Resume while paused. */
    fun action(pill: RecordingPill): AppText = AppText.named(if (pill.paused) "record_resume" else "record_pause")

    /** What the pill does when tapped, for a screen reader's hint. */
    val opensRecord: AppText = AppText.named("recording_pill_open")

    /** What a screen reader reads for the pill, its button apart: "Recording Run, 24 minutes 31 seconds, 3.2 miles". */
    fun spoken(pill: RecordingPill, units: UnitSystem): AppText =
        AppText.named(
            if (pill.paused) "recording_pill_spoken_paused" else "recording_pill_spoken",
            sport(pill) ?: AppText.named("recording_pill_activity"),
            StatText.spokenDuration(pill.elapsedSeconds),
            StatText.spokenDistance(pill.distanceMeters, units, SPOKEN_DECIMALS),
        )

    private const val SPOKEN_DECIMALS = 1
}
