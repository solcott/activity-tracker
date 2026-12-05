package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.location.RecordedSport
import io.github.solcott.activitytracker.location.RecordingState

/**
 * Keeps the recording's sport with it (record/gps-recording): a recovered recording chooses the sport it was recorded as, and the sport
 * chosen while recording (once a recovered one is resumed) is kept with the recording, so a killed app brings it back as that sport.
 */
@Composable
@NonRestartableComposable // Effects only: it never needs to restart or skip on its own, so its inputs' stability doesn't matter.
internal fun KeepRecordingSport(recorder: ActivityRecorder, recording: RecordingState, type: ActivityTypeChoice) {
    val kept by recorder.sport.collectAsState()
    // Chosen once as it's offered back; the athlete may still change it before resuming.
    SideEffect(recording.recovered, kept) { kept?.takeIf { recording.recovered }?.let { type.select(it.activityType) } }
    val recordingNow = recording.status != RecordingState.Status.Idle && !recording.recovered
    SideEffect(recordingNow, type.selected) { if (recordingNow) recorder.useSport(type.selected.recorded) }
}

/** The sport a recording of this type is kept as. */
internal val ActivityType.recorded: RecordedSport
    get() = RecordedSport(sport, subSport)

private val RecordedSport.activityType: ActivityType
    get() = ActivityType(sport, subSport)
