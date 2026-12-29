package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Tells the athlete's manual entries from their recordings ([ManualEntries], record/manual-entry), by what their `self` space and the
 * outbox hold. An answer lasts the session: nothing turns one into the other.
 */
@SingleIn(SessionScope::class)
@Inject
class ManualEntryRule(private val sources: ActivitySourceStore, private val tracks: ActivityTrackStore) {
    private val answers = MutableStateFlow<Map<AtUri, Boolean>>(emptyMap())

    /**
     * What's known of [activity] without its streams, for when they can't be read: false when its record alone says it was recorded, an
     * answer from earlier in the session, else null.
     */
    fun known(activity: ActivityView): Boolean? =
        if (!ManualEntries.isManual(activity.effectiveRecord(), hasSource = false, hasTrack = false, streams = null)) false
        else answers.value[activity.uri]

    /**
     * Whether [activity], the athlete's own, is a manual entry, given its [streams] as read (null for none). Throws when what's stored
     * can't be read, which must never be taken for a yes: its figures would be overwritten.
     */
    suspend fun isManual(activity: ActivityView, streams: ActivityStreamData?): Boolean {
        val record = activity.effectiveRecord()
        if (!ManualEntries.isManual(record, hasSource = false, hasTrack = false, streams)) return false
        return answers.value[activity.uri] ?: read(activity.uri).also { manual -> answers.update { it + (activity.uri to manual) } }
    }

    /**
     * The figures of [activity], a recording of the athlete's with its [streams] as read, that they may type (feed/figure-corrections).
     * Whether it has a track is read only where that decides anything. Throws when it can't be, which is never taken for having none.
     */
    suspend fun correctable(activity: ActivityView, streams: ActivityStreamData?): Set<String> {
        val record = activity.effectiveRecord()
        val offered = FigureCorrections.offered(record, hasTrack = false, streams)
        val distance = TypedFigure.DISTANCE in offered && !record.isTyped(TypedFigure.DISTANCE)
        return if (distance && tracks.has(activity.uri)) offered - TypedFigure.DISTANCE else offered
    }

    private suspend fun read(uri: AtUri): Boolean = sources.info(uri) == null && !tracks.has(uri)
}
