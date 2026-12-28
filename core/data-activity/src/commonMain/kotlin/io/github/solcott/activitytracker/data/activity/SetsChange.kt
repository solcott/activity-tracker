package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.data.activity.CardPreviewData.withSets
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** An activity's sets as an edit leaves them (feed/set-editor), rests included and in order; the whole list, empty when none are left. */
@Serializable
data class SetsChange(
    val sets: List<WorkoutSet>,
    /**
     * The activity's streams as the edit read them, null for none, so the athlete's own page shows the sets at once; never queued, since
     * only the page needs them and the AppView serves them once it catches up.
     */
    @Transient val shown: GetActivityStreams.Output? = null,
    /** Whether the edit could read the streams, so a null [shown] means there are none rather than that nobody knows. */
    @Transient val streamsRead: Boolean = true,
) {
    /**
     * [data] (null for an activity with no streams, a manual entry) with these sets in place of its own; null when nothing is left. A
     * [combined] activity keeps an empty list too, marked edited, so a rebuild doesn't take its members' again.
     */
    fun over(data: ActivityStreamData?, combined: Boolean): ActivityStreamData? {
        val kept = sets.takeIf { all -> all.any { it.rest != true } }.orEmpty()
        val base = data ?: ActivityStreamData(time = emptyList())
        val changed = base.copy(sets = kept.takeIf { it.isNotEmpty() || combined }, setsEdited = true.takeIf { combined })
        return changed.takeIf { it != EMPTY }
    }

    private companion object {
        val EMPTY = ActivityStreamData(time = emptyList())
    }
}

/** This record with [change]'s set summaries in place of its own, or as it is when [change] is null. */
internal fun ActivityRecord.withSetsChange(change: SetsChange?): ActivityRecord =
    if (change == null) this else withSets(change.over(null, combined = combined != null))
