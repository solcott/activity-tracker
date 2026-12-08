package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.location.LocationSample
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds

/**
 * A combined activity's route ([ActivityCombiner]): positions follow the same rule as every other channel, each moment from the
 * highest-ranked member with a position then, so a device that died hands over to the next without a jump back in time.
 */
object CombinedRoute {
    /**
     * [members]' tracks joined in time order: each member's points within its [covered] stretches, where no higher-ranked member in
     * [ranking] (best first) has a point within [ActivityCombiner.SAMPLE_TOLERANCE_SECONDS].
     */
    fun build(members: List<CombineMember>, ranking: List<AtUri>, covered: Map<AtUri, List<Span>> = emptyMap()): List<LocationSample> {
        val byUri = members.associateBy { it.uri }
        val kept = mutableListOf<List<LocationSample>>()
        for (uri in ranking) {
            // Only where the member really recorded ([CombinedCoverage.of]): not a dead device's leftover points.
            val spans = covered[uri]
            val track =
                byUri[uri]?.track?.sortedBy { it.time }?.filter { p -> spans == null || spans.any { p.time in it.start..it.end } }
                    ?: continue
            val higher = kept.flatten().map { it.time.toEpochMilliseconds() }.sorted()
            kept += track.filter { point -> !covered(higher, point.time.toEpochMilliseconds()) }
        }
        return kept.flatten().sortedBy { it.time }
    }

    private fun covered(times: List<Long>, at: Long): Boolean {
        val found = times.binarySearch(at)
        val after = -found - 1
        return found >= 0 || listOf(after - 1, after).any { it in times.indices && abs(times[it] - at) <= TOLERANCE_MILLIS }
    }

    /**
     * [route] (in time order) cut wherever no position was recorded for more than [BREAK_SECONDS]: a shuttle, a lift or a lunch between
     * members recorded one after another. Only combined activities are cut, since their gaps are between recordings.
     */
    fun segments(route: List<LocationSample>): List<List<LocationSample>> {
        if (route.isEmpty()) return emptyList()
        val segments = mutableListOf(mutableListOf(route.first()))
        for ((previous, point) in route.zipWithNext()) {
            if (point.time - previous.time > BREAK_SECONDS.seconds) segments += mutableListOf(point) else segments.last() += point
        }
        return segments
    }

    /** Positions further apart in time than this break a combined activity's map line. */
    const val BREAK_SECONDS = 120

    private const val TOLERANCE_MILLIS = ActivityCombiner.SAMPLE_TOLERANCE_SECONDS * 1000L
}
