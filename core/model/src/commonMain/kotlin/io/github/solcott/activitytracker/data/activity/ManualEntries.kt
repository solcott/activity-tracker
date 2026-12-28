package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData

/** Which activities their athlete typed in rather than recorded (record/manual-entry), so every figure is theirs to correct. */
object ManualEntries {
    private val NOTHING = ActivityStreamData(time = emptyList())

    /** Whether [streams] hold anything a device recorded: samples, laps, lengths or a set with a start. Sets typed by hand aren't. */
    fun holdsRecording(streams: ActivityStreamData?): Boolean =
        streams != null && (streams.copy(sets = null, setsEdited = null) != NOTHING || streams.sets.orEmpty().any { it.start != null })

    /** Whether nothing recorded stands behind an activity: no source file, no track and nothing recorded in its [streams]. */
    fun nothingRecorded(hasSource: Boolean, hasTrack: Boolean, streams: ActivityStreamData?): Boolean =
        !hasSource && !hasTrack && !holdsRecording(streams)

    /** Whether [record] is a manual entry: not combined, with [nothingRecorded] behind it. */
    fun isManual(record: ActivityRecord, hasSource: Boolean, hasTrack: Boolean, streams: ActivityStreamData?): Boolean =
        record.combined == null && nothingRecorded(hasSource, hasTrack || record.polyline != null, streams)
}
