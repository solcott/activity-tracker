package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.HIKE
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.RIDE
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Dedup around busy trailheads keeps what comparing every candidate with every kept one by the plain lines would, and what it kept before
 * it prepared each line once: the quadtree and the prepared lines only skip work, never change which candidates stay.
 */
class CandidateDedupClusterTest {
    @Test
    fun busyTrailheadsKeepWhatComparingEveryPairKeeps() {
        val candidates = TrailheadClusters.candidates(trailheads = 4, linesPerTrailhead = 30, seed = 7)
        val kept = CandidateDedup.dedup(candidates)
        assertEquals(reference(candidates).map { it.id }, kept.map { it.id })
        assertTrue(kept.size < candidates.size, "some are duplicates")
        assertTrue(kept.size > candidates.size / 5, "most lines aren't")
    }

    @Test
    fun busyTrailheadsKeepWhatDedupKeptBeforeItPreparedLines() {
        // The ids, in order, that dedup kept from this input when it measured both lines for every pair it compared.
        val kept = CandidateDedup.dedup(TrailheadClusters.candidates(trailheads = 4, linesPerTrailhead = 30, seed = 7)).map { it.id }
        assertEquals(530, kept.size)
        assertEquals("c88f2c543d95b963e6c6d3efd12fa6b8132d103510b7021e96a164ccd5deb642", sha256(kept.joinToString(",")))
    }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    /** The plain test: each candidate, in keeping order, against every one kept before it in its group and kind. */
    private fun reference(candidates: List<Candidate>): List<Candidate> =
        candidates
            .groupBy { it.group to it.segmentKind }
            .values
            .flatMap { group ->
                val kept = mutableListOf<Candidate>()
                for (candidate in group.sortedWith(CandidateDedup.order(DatasetPrecedence.NONE))) {
                    if (kept.none { SegmentGeometry.duplicates(candidate.points, it.points) }) kept += candidate
                }
                kept
            }
}

/**
 * Candidates crowded around a few trailheads, as a statewide extract has them: winding lines starting within a few metres of each other,
 * each with copies nudged sideways, cut short, run on and reversed, in two sport groups and from both sources. Seeded, so the same every
 * run.
 */
internal object TrailheadClusters {
    private const val LAT = 40.5
    private const val LNG = -111.8
    private const val METERS_PER_DEGREE = 111_195.0
    private const val STEP_M = 25.0

    fun candidates(trailheads: Int, linesPerTrailhead: Int, seed: Int): List<Candidate> {
        val random = Random(seed)
        val out = mutableListOf<Candidate>()
        repeat(trailheads) { t ->
            val headEast = t * 5_000.0
            repeat(linesPerTrailhead) { l ->
                val base = winding(random, headEast + random.nextDouble(-15.0, 15.0), random.nextDouble(-15.0, 15.0))
                val nudge = random.nextDouble(2.0, 12.0)
                val variants =
                    listOf(
                        base,
                        base.map { (e, n) -> e + nudge to n },
                        base.take(base.size - base.size / 10),
                        base + base.last().let { (e, n) -> listOf(e + 40.0 to n + 40.0, e + 90.0 to n + 60.0) },
                        base.reversed(),
                    )
                variants.forEachIndexed { v, line -> out += candidate(random, "t$t-l$l-v$v", line.map(::point)) }
            }
        }
        return out.shuffled(random)
    }

    /** A line from ([east], [north]) metres, 20 to 80 steps of 25 m, its heading drifting as a trail's does. */
    private fun winding(random: Random, east: Double, north: Double): List<Pair<Double, Double>> {
        var heading = random.nextDouble(0.0, 2 * PI)
        var at = east to north
        val line = mutableListOf(at)
        repeat(random.nextInt(20, 80)) {
            heading += random.nextDouble(-0.4, 0.4)
            at = at.first + STEP_M * cos(heading) to at.second + STEP_M * sin(heading)
            line += at
        }
        return line
    }

    private fun candidate(random: Random, id: String, points: List<GeoPoint>) =
        Candidate(
            id,
            if (random.nextInt(4) == 0) HIKE else RIDE,
            id,
            SegmentGeometry.encodePolyline(points),
            points,
            SegmentGeometry.lengthMeters(points).toLong(),
            emptyList(),
            TrailKind.entries[random.nextInt(TrailKind.entries.size)],
            random.nextBoolean(),
            source = if (random.nextInt(5) == 0) SegmentSource.AGENCY else SegmentSource.OSM,
        )

    private fun point(meters: Pair<Double, Double>) =
        GeoPoint(LAT + meters.second / METERS_PER_DEGREE, LNG + meters.first / (METERS_PER_DEGREE * cos(LAT * PI / 180.0)))
}
