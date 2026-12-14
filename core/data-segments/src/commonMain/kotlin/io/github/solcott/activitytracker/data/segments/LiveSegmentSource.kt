package io.github.solcott.activitytracker.data.segments

import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.CombinedRoute
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.RouteBreaks
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PrivacyCircle

/**
 * What the live matcher cuts from the track as its segment track will be cut (record/live-segments): the zones, the hidden start, and where
 * the route breaks ([RouteBreaks]: two fixes more than [breakSeconds] and [breakMeters] apart, the gap limit of a track logged every second
 * or so, as Record logs it).
 */
data class LivePrivacy(
    val zones: List<PrivacyCircle> = emptyList(),
    val hiddenStartMeters: Double = 0.0,
    val breakSeconds: Long = CombinedRoute.BREAK_SECONDS.toLong(),
    val breakMeters: Double = RouteBreaks.MIN_BREAK_METERS,
)

/** Where Record gets its live segments and what to cut from the track before matching them (record/live-segments). */
interface LiveSegmentSource {
    /** The live segments of [group] around [position]; empty while segment matching is off. */
    suspend fun near(position: GeoPoint, group: String): List<LiveSegment>

    /** The athlete's privacy zones and hidden start as last read, or read now; null while they can't be read, so nothing is matched. */
    suspend fun privacy(): LivePrivacy?

    /** No live segments: platforms and tests without them. */
    object None : LiveSegmentSource {
        override suspend fun near(position: GeoPoint, group: String): List<LiveSegment> = emptyList()

        override suspend fun privacy(): LivePrivacy? = LivePrivacy()
    }
}

/** The session's live segments, from [LiveSegmentStore], cut by the zones [PrivacyZones] holds. */
@ContributesBinding(SessionScope::class)
@Inject
class StoredLiveSegments(private val store: LiveSegmentStore, private val zones: PrivacyZones) : LiveSegmentSource {
    override suspend fun near(position: GeoPoint, group: String): List<LiveSegment> = store.near(position, group)

    override suspend fun privacy(): LivePrivacy? {
        val settings = zones.current.value ?: runSuspendCatching { zones.refresh() }.let { zones.current.value } ?: return null
        return LivePrivacy(settings.circles, settings.hideEndsMeters.toDouble())
    }
}
