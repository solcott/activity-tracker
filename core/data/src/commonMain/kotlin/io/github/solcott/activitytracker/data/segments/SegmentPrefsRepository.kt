package io.github.solcott.activitytracker.data.segments

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.SelfRecordSaves
import io.github.solcott.activitytracker.data.activity.requireSpacesFor
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SegmentPrefsRecord
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
 * (again after a failed read); anything unknown counts as off for writing. Saves are queued ([SelfRecordSaves]) and shown at once, each
 * sending only the setting it changed; Segments & groups says one is waiting to upload. A session that can't write the record is refused
 * before anything is queued.
 */
@SingleIn(SessionScope::class)
@Inject
class SegmentPrefsRepository(private val clients: SessionClients, private val clock: Clock, private val saves: SelfRecordSaves) {
    private val mutex = Mutex()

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
    suspend fun load(): SegmentMatching? = mutex.withLock { current.value ?: read()?.let(::remember) }

    /**
     * Whether to ask the athlete once whether to turn matching on: this session can use it, they've never chosen (no record, as read, not
     * just unreadable), and they have at least one activity with a track to match.
     */
    suspend fun shouldAsk(): Boolean {
        if (!canUse || load() != SegmentMatching.NEVER_ASKED) return false
        return clients.hasActivityTrack()
    }

    /** The setting read again, as Settings shows it on opening: another device may have changed it. Null when it can't be read now. */
    suspend fun refresh(): SegmentMatching? = mutex.withLock { read()?.let(::remember) ?: current.value }

    /**
     * Saves [matching] and returns it: queued, sending only the setting itself, so the leaderboard choice stays as stored when it's sent.
     * Refuses a session that can't write it. Each save sets [saved], after which [SegmentTrackSweeper.sweep] writes or deletes the segment
     * tracks.
     */
    suspend fun save(matching: Boolean): SegmentMatching = mutex.withLock {
        known()
        val record = write(matching = matching, hidden = hiddenFromLeaderboards.value == true)
        (if (matching) SegmentMatching.ON else SegmentMatching.OFF).also {
            current.value = it
            saved.value = record.updatedAt
        }
    }

    /**
     * Saves whether the athlete hides from every leaderboard: queued, sending only that choice, so matching stays as stored when it's sent.
     * Offered only while matching is on, so it never needs a sweep.
     */
    suspend fun saveLeaderboards(hidden: Boolean) = mutex.withLock {
        known()
        write(matching = current.value?.isOn == true, hidden = hidden)
        hiddenFromLeaderboards.value = hidden
    }

    /**
     * The setting as this session knows it, read first if it hasn't been. A save needs it, since a change from an unknown setting can't say
     * what changed: refused when it can't be read (throws, or [IllegalStateException] when the space refuses the session).
     */
    private suspend fun known(): SegmentMatching {
        clients.requireSpacesFor(Visibility.SELF, Nsid.ACTOR_SEGMENT_PREFS)
        return current.value ?: read()?.let(::remember) ?: error("Segment matching can't be read now")
    }

    /** Queues the change from the settings as last shown to [matching] and [hidden]: only the one that differs is sent. */
    private suspend fun write(matching: Boolean, hidden: Boolean): SegmentPrefsRecord {
        clients.requireSpacesFor(Visibility.SELF, Nsid.ACTOR_SEGMENT_PREFS)
        val now = clock.now()
        val before =
            current.value
                ?.takeIf { it != SegmentMatching.NEVER_ASKED }
                ?.let {
                    SegmentPrefsRecord(
                        matching = it.isOn,
                        updatedAt = now,
                        hideFromLeaderboards = hiddenFromLeaderboards.value?.takeIf { h -> h },
                    )
                }
        val record = SegmentPrefsRecord(matching = matching, updatedAt = now, hideFromLeaderboards = hidden.takeIf { it })
        saves.save(
            Nsid.ACTOR_SEGMENT_PREFS,
            SegmentPrefsRecord.serializer(),
            before,
            record,
            RejectedChange.SettingsPage.SegmentsAndGroups,
        )
        return record
    }

    private fun remember(read: Read): SegmentMatching {
        current.value = read.matching
        hiddenFromLeaderboards.value = read.hidden
        return read.matching
    }

    /** The record as read: its setting and leaderboard choice. */
    private class Read(val matching: SegmentMatching, val hidden: Boolean)

    /** The record's settings; null when it can't be read now. A record that doesn't decode counts as off: any client can write it. */
    private suspend fun read(): Read? =
        if (!canUse) null
        else
            saves.readSetting(
                Nsid.ACTOR_SEGMENT_PREFS,
                SegmentPrefsRecord.RKEY,
                SegmentPrefsRecord.serializer(),
                notFound = Read(SegmentMatching.NEVER_ASKED, hidden = false),
            ) { record ->
                record?.let { Read(if (it.matching) SegmentMatching.ON else SegmentMatching.OFF, it.hideFromLeaderboards == true) }
                    ?: Read(SegmentMatching.OFF, hidden = false)
            }
}
