package io.github.solcott.activitytracker.data.activity.trim

import io.github.solcott.activitytracker.data.activity.ManualEntries
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.Sport

/** Which activities can be trimmed (feed/activity-trim). */
object TrimRules {
    /** Why an activity can't be trimmed. */
    enum class Refusal {
        NotOwner,
        Combined,
        CombinedMember,
        Multisport,
        Dive,
        Sets,
        NothingRecorded,
    }

    /**
     * Why [record] can't be trimmed, or null when it can: only its owner trims it, and never a combined activity, one of its members, a
     * multisport activity, a dive, a workout with a set that has a recorded start, or one with nothing recorded to cut (a manual entry):
     * neither [streams], its streams when known, nor a track ([hasTrack], or [record]'s line).
     */
    fun refusal(
        record: ActivityRecord,
        isOwner: Boolean,
        isCombinedMember: Boolean,
        streams: ActivityStreamData?,
        hasTrack: Boolean = false,
    ): Refusal? =
        when {
            !isOwner -> Refusal.NotOwner
            record.combined != null -> Refusal.Combined
            isCombinedMember -> Refusal.CombinedMember
            record.sport == Sport.MULTISPORT || !streams?.legs.isNullOrEmpty() -> Refusal.Multisport
            record.dive != null -> Refusal.Dive
            hasRecordedSets(streams) -> Refusal.Sets
            !hasSomethingToCut(streams, hasTrack || record.polyline != null) -> Refusal.NothingRecorded
            else -> null
        }

    /** Whether [record] can be trimmed ([refusal]). */
    fun canTrim(
        record: ActivityRecord,
        isOwner: Boolean,
        isCombinedMember: Boolean,
        streams: ActivityStreamData?,
        hasTrack: Boolean = false,
    ): Boolean = refusal(record, isOwner, isCombinedMember, streams, hasTrack) == null

    /** Whether a trim has anything to cut: a track, or something recorded in [streams]. */
    fun hasSomethingToCut(streams: ActivityStreamData?, hasTrack: Boolean): Boolean = hasTrack || ManualEntries.holdsRecording(streams)

    /** Whether any of [streams]' sets has a place in the recording; one the athlete typed has none, and a trim keeps it. */
    fun hasRecordedSets(streams: ActivityStreamData?): Boolean = streams?.sets.orEmpty().any { it.start != null }
}
