package io.github.solcott.activitytracker.app.edit

import io.github.solcott.activitytracker.app.record.StoredLengths
import io.github.solcott.activitytracker.app.record.StoredRecordedDive
import io.github.solcott.activitytracker.data.activity.DiveChange
import io.github.solcott.activitytracker.data.activity.FiguresChange
import io.github.solcott.activitytracker.data.activity.LengthCorrections
import io.github.solcott.activitytracker.data.activity.LengthsChange
import io.github.solcott.activitytracker.data.activity.corrected
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord

/** A recording as last saved, every correction still waiting to upload included: its [record] and the [data] that goes with it. */
internal class SavedRecording(val record: ActivityRecord, val data: ActivityStreamData?) {
    /** The record with [change] typed into it. */
    fun corrected(change: FiguresChange?): ActivityRecord =
        // A track found when it loaded has left distance out of the form, so of any change too.
        if (change == null) record else record.corrected(change, hasTrack = false, data).record

    /** Its lengths and pool, when its athlete can correct them (feed/length-editor): all of them, as the record counts them. */
    val lengths: StoredLengths? =
        data
            ?.takeIf { LengthCorrections.offered(record, it) }
            ?.let { StoredLengths(LengthCorrections.shown(record, it), LengthCorrections.recorded(record, it)) }
            ?.takeIf { record.lengthCount == null || record.lengthCount == it.shown.count }

    companion object {
        /** The recording [view] shows, whose charts are [data] now, with what of [load] is still queued. */
        fun of(load: EditActivityLoad, view: ActivityView, data: ActivityStreamData?): SavedRecording {
            val record = view.effectiveRecord()
            val queued = load.queuedFigures ?: return SavedRecording(record, data)
            return record.corrected(queued, hasTrack = false, data).let { SavedRecording(it.record, it.data) }
        }
    }
}

/**
 * The lengths of [saved], a recording [EditActivityLoad] read, for the Lengths strip; null when they can't be corrected now, which is
 * [lengthsUnreadable] when it has some.
 */
internal fun EditActivityLoad.lengths(saved: SavedRecording): StoredLengths? = saved.lengths.takeIf { isManual == false && figuresRead }

/** Whether [saved] is a swim recorded with lengths that couldn't be read whole. */
internal fun EditActivityLoad.lengthsUnreadable(saved: SavedRecording): Boolean {
    val record = saved.record
    if (record.sport != Sport.SWIM || record.combined != null || lengths(saved) != null) return false
    // A manual entry's count has no times, and a triathlon's lengths are only part of it.
    val counted = record.lengthTimes != null && saved.data?.legs.orEmpty().size <= 1
    return counted || (isManual == false && record.poolLength != null && !streamsAnswered)
}

/** The dive of [saved], a recording [EditActivityLoad] read, for the Dive strip (feed/dive-editor); null when it can't be corrected now. */
internal fun EditActivityLoad.dive(saved: SavedRecording): StoredRecordedDive? =
    if (isManual == false && figuresRead && streamsAnswered) StoredRecordedDive.of(saved.record, saved.data) else null

/** This change with a recorded swim's corrected [lengths], or a recorded dive's [dive] figures, beside it. */
internal fun FiguresChange?.with(lengths: LengthsChange?, dive: DiveChange?): FiguresChange? =
    if (lengths == null && dive == null) this else (this ?: FiguresChange()).copy(lengths = lengths, dive = dive)
