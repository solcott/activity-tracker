package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.location.LocationSample

/**
 * Keeps each activity's segment track with its full track as `activity` publishes, combines, trims and deletes it (`segments`'
 * `SegmentTracks`). Each call is made within the same step as the activity's own writes, so a failure fails that step.
 */
interface SegmentTrackWrites {
    /** Whether a segment track was queued this session by zones not read fresh, cleared by asking: the caller sweeps once they're read. */
    fun takeStale(): Boolean

    /**
     * Queues [activity]'s segment track from [route], its full track, trimmed by [trim] (a [combined] route broken per member), keeping
     * [marks]; when one can't be written and the activity may have one already ([replacing]), queues deleting it instead.
     */
    @Suppress("LongParameterList") // What the track is of, and the marks a rewrite keeps.
    suspend fun put(
        activity: AtUri,
        route: List<LocationSample>,
        trim: PublishTrim,
        combined: Boolean = false,
        replacing: Boolean = false,
        marks: SegmentTrackMarks = SegmentTrackMarks(),
    )

    /** [activity]'s marks as its stored segment track holds them, for a rewrite to keep; none when it has no track or it can't be read. */
    suspend fun marks(activity: AtUri): SegmentTrackMarks

    /** Queues a trackless dive's segment track from its surface [fixes], its entry first, trimmed by [trim]. */
    suspend fun putSurfaceFixes(activity: AtUri, fixes: List<LocationSample>, trim: PublishTrim)

    /** Queues deleting [activity]'s segment track, wherever the athlete may have one. */
    suspend fun delete(activity: AtUri)
}

/** Writes every segment track that's missing or trimmed by other zones, or deletes them all once matching is off (`segments`). */
interface SegmentTrackSweep {
    /** Sweeps once, as the settings read now say. */
    suspend fun sweep()

    /** Sweeps after every save of the segment matching or grouping setting, a newer save replacing a sweep still running. */
    suspend fun sweepOnSave()
}

/** A segment track's marks: excluded from leaderboards (segments/segment-leaderboards) and left its group (feed/group-activities). */
data class SegmentTrackMarks(val excluded: Boolean = false, val groupExcluded: Boolean = false)

/** How a new activity starts out in club feeds, as the athlete's club choices say (`clubs`' `ClubPrefsRepository`). */
fun interface ClubFeedDefaults {
    suspend fun startForNewActivity(): ClubFeedStart
}

/**
 * How a new activity's Show in club feeds starts (clubs/club-feed): [offered] only to an athlete in a club, and off ([hidden]) when they
 * keep activities off club feeds by default.
 */
data class ClubFeedStart(val offered: Boolean = false, val hidden: Boolean = false)
