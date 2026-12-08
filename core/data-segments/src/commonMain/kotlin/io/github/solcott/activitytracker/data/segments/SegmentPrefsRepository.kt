package io.github.solcott.activitytracker.data.segments

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.SelfRecordSaves
import io.github.solcott.activitytracker.data.activity.SelfSetting
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SegmentPrefsRecord
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The athlete's segment matching setting as read: never chosen (no record), on, or off. */
enum class SegmentMatching {
    NEVER_ASKED,
    ON,
    OFF;

    val isOn: Boolean
        get() = this == ON
}

/**
 * The athlete's segment matching setting: the `actor.segmentPrefs` record in their `self` space. While it's on, each activity with a track
 * gets a segment track the AppView may match against ([SegmentTracks]); it's off until the athlete turns it on. Read once per session
 * (again after a failed read; [SelfSetting]); anything unknown counts as off for writing. Saves are queued ([SelfRecordSaves]) and shown at
 * once, each sending only the setting it changed; Segments & groups says one is waiting to upload. A session that can't write the record is
 * refused before anything is queued.
 */
@SingleIn(SessionScope::class)
@Inject
class SegmentPrefsRepository(private val clients: SessionClients, private val clock: Clock, saves: SelfRecordSaves) {
    private val setting =
        SelfSetting(
            clients,
            saves,
            Nsid.ACTOR_SEGMENT_PREFS,
            SegmentPrefsRecord.serializer(),
            canUse = { canUse },
            notFound = Prefs(SegmentMatching.NEVER_ASKED, hidden = false),
            shown = { prefs ->
                current.value = prefs.matching
                hiddenFromLeaderboards.value = prefs.hidden
            },
        ) { record ->
            // A record that doesn't decode counts as off: any client can write it.
            record?.let { Prefs(if (it.matching) SegmentMatching.ON else SegmentMatching.OFF, it.hideFromLeaderboards == true) }
                ?: Prefs(SegmentMatching.OFF, hidden = false)
        }

    /** Whether a change is waiting to upload. */
    val waiting: Flow<Boolean> = saves.waiting(Nsid.ACTOR_SEGMENT_PREFS)

    /** The setting as last read or saved this session; null until it has been read. */
    val current: StateFlow<SegmentMatching?>
        field = MutableStateFlow<SegmentMatching?>(null)

    /**
     * Whether the athlete hides from every segment leaderboard (segments/segment-leaderboards), as last read or saved with [current]; null
     * until read. Kept by every save of either setting.
     */
    val hiddenFromLeaderboards: StateFlow<Boolean?>
        field = MutableStateFlow<Boolean?>(null)

    /**
     * When this session last saved the setting; null before a save.
     * [ActivityRepository.repairRoutesOnSave][io.github.solcott.activitytracker.data.activity.ActivityRepository.repairRoutesOnSave] sweeps
     * after each.
     */
    val saved: StateFlow<Instant?>
        field = MutableStateFlow<Instant?>(null)

    /** Whether this session can use segment matching: not one signed in before its `space:` grant listed the setting and segment tracks. */
    val canUse: Boolean
        get() = clients.canWriteToSpaces(Nsid.ACTOR_SEGMENT_PREFS) && clients.canWriteToSpaces(Nsid.FEED_SEGMENT_TRACK)

    /** Whether segment tracks may be written now: the setting was read this session and says on. */
    val isOn: Boolean
        get() = canUse && current.value == SegmentMatching.ON

    /** The setting, read once per session; null when it can't be read now (or this session can't use it). */
    suspend fun load(): SegmentMatching? = setting.load()?.matching

    /**
     * Whether to ask the athlete once whether to turn matching on: this session can use it, they've never chosen (no record, as read, not
     * just unreadable), and they have at least one activity with a track to match.
     */
    suspend fun shouldAsk(): Boolean {
        if (!canUse || load() != SegmentMatching.NEVER_ASKED) return false
        return clients.hasActivityTrack()
    }

    /** The setting read again, as Settings shows it on opening: another device may have changed it. Null when it can't be read now. */
    suspend fun refresh(): SegmentMatching? = setting.refresh()?.matching

    /**
     * Saves [matching] and returns it: queued, sending only the setting itself, so the leaderboard choice stays as stored when it's sent.
     * Refuses a session that can't write it, or when the setting can't be read (a change from an unknown setting can't say what changed).
     * Each save sets [saved], after which [SegmentTrackSweeper.sweep] writes or deletes the segment tracks.
     */
    suspend fun save(matching: Boolean): SegmentMatching = setting.save {
        val before = known()
        val record = write(before, matching = matching, hidden = before.hidden)
        val now = if (matching) SegmentMatching.ON else SegmentMatching.OFF
        show(before.copy(matching = now))
        saved.value = record.updatedAt
        now
    }

    /**
     * Saves whether the athlete hides from every leaderboard: queued, sending only that choice, so matching stays as stored when it's sent.
     * Offered only while matching is on, so it never needs a sweep.
     */
    suspend fun saveLeaderboards(hidden: Boolean) = setting.save {
        val before = known()
        write(before, matching = before.matching.isOn, hidden = hidden)
        show(before.copy(hidden = hidden))
    }

    /** Queues the change from [before] to [matching] and [hidden]: only the one that differs is sent. */
    private suspend fun SelfSetting<SegmentPrefsRecord, Prefs>.Saving.write(
        before: Prefs,
        matching: Boolean,
        hidden: Boolean,
    ): SegmentPrefsRecord {
        val now = clock.now()
        val old =
            before
                .takeIf { it.matching != SegmentMatching.NEVER_ASKED }
                ?.let {
                    SegmentPrefsRecord(matching = it.matching.isOn, updatedAt = now, hideFromLeaderboards = it.hidden.takeIf { h -> h })
                }
        val record = SegmentPrefsRecord(matching = matching, updatedAt = now, hideFromLeaderboards = hidden.takeIf { it })
        queue(old, record, RejectedChange.SettingsPage.SegmentsAndGroups)
        return record
    }

    /** The record as read or saved: its setting and leaderboard choice. */
    private data class Prefs(val matching: SegmentMatching, val hidden: Boolean)
}
