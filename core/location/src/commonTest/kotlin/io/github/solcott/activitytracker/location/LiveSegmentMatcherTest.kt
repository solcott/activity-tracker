package io.github.solcott.activitytracker.location

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class LiveSegmentMatcherTest {
    private val origin = GeoPoint(47.0, 8.0)
    private val metersPerDegreeLat = 6_371_000.0 * PI / 180
    private val metersPerDegreeLng = metersPerDegreeLat * cos(origin.lat * PI / 180)
    private val t0 = Instant.parse("2026-12-04T15:00:00Z")

    private fun at(east: Double, north: Double) = GeoPoint(origin.lat + north / metersPerDegreeLat, origin.lng + east / metersPerDegreeLng)

    /** A 1 km segment north from the origin, and a 500 m one east from 2 km north. */
    private val climb = LiveTarget("climb", listOf(at(0.0, 0.0), at(0.0, 1000.0)), 25.0, 25.0, 30.0)
    private val traverse = LiveTarget("traverse", listOf(at(0.0, 2000.0), at(500.0, 2000.0)), 25.0, 25.0, 30.0)

    /** A track along [path] (east, north waypoints in meters) at 5 m/s, a fix every second. */
    private fun track(path: List<Pair<Double, Double>>): List<LocationSample> {
        val out = mutableListOf<LocationSample>()
        var along = 0.0
        for ((a, b) in path.zipWithNext()) {
            val length = hypot(b.first - a.first, b.second - a.second)
            var d = 0.0
            while (d < length) {
                val f = d / length
                out += sample(at(a.first + (b.first - a.first) * f, a.second + (b.second - a.second) * f), (along + d) / 5.0)
                d += 5.0
            }
            along += length
        }
        out += sample(at(path.last().first, path.last().second), along / 5.0)
        return out
    }

    private fun sample(p: GeoPoint, seconds: Double) =
        LocationSample(p.lat, p.lng, altitude = null, speed = null, accuracy = 5.0, time = t0 + (seconds * 1000).toLong().milliseconds)

    private val ride = track(listOf(0.0 to -100.0, 0.0 to 2000.0, 600.0 to 2000.0))

    private fun wholeTrackPasses(target: LiveTarget, route: List<LocationSample>): List<SegmentPass> {
        val timed = route.map { TimedPoint(it.latitude, it.longitude, (it.time - t0).inWholeMilliseconds / 1000.0) }
        return SegmentGeometry.passes(timed, SegmentGeometry.resample(target.line), target.startM, target.endM, target.corridorM)
    }

    @Test
    fun oneFixAtATimeFindsWhatTheWholeTrackGives() {
        val matcher = LiveSegmentMatcher(listOf(climb, traverse))
        var results = LiveResults()
        for (n in 1..ride.size) results = matcher.update(ride.subList(0, n))
        val expected =
            listOf(climb, traverse).flatMap { target ->
                wholeTrackPasses(target, ride).map {
                    LiveDone(
                        target.id,
                        t0 + (it.start * 1000).toLong().milliseconds,
                        t0 + (it.end * 1000).toLong().milliseconds,
                        it.elapsedSeconds,
                    )
                }
            }
        assertEquals(expected.map { it.id }.toSet(), results.done.map { it.id }.toSet())
        for (live in results.done) {
            val want = expected.single { it.id == live.id }
            assertTrue(abs((live.start - want.start).inWholeMilliseconds) <= 1, "start of ${live.id}")
            assertTrue(abs((live.end - want.end).inWholeMilliseconds) <= 1, "end of ${live.id}")
        }
        assertEquals(listOf("climb", "traverse"), results.done.map { it.id }, "in the order they finished")
        assertEquals(200L, results.done.first().seconds)
    }

    @Test
    fun aPassUnderWayIsOpenUntilItFinishes() {
        val matcher = LiveSegmentMatcher(listOf(climb))
        // 600 m into the climb: 140 s from the start of the track.
        val part = ride.filter { (it.time - t0).inWholeSeconds <= 140 }
        val results = matcher.update(part)
        val open = results.open.single()
        assertEquals("climb", open.id)
        assertTrue(abs(open.alongMeters - 600.0) <= 15.0, "along ${open.alongMeters}")
        assertTrue(results.done.isEmpty())
        val after = matcher.update(ride)
        assertTrue(after.open.isEmpty())
        assertEquals(listOf("climb"), after.done.map { it.id })
    }

    @Test
    fun aPrivacyZoneHidesASegmentInIt() {
        val zone = at(0.0, 500.0).let { PrivacyCircle(it.lat, it.lng, 200.0) }
        val matcher = LiveSegmentMatcher(listOf(climb, traverse), zones = listOf(zone))
        val results = matcher.update(ride)
        assertEquals(listOf("traverse"), results.done.map { it.id })
    }

    @Test
    fun theHiddenStartHidesASegmentAtTheStart() {
        val matcher = LiveSegmentMatcher(listOf(climb, traverse), hiddenStartMeters = 300.0)
        assertEquals(listOf("traverse"), matcher.update(ride).done.map { it.id })
    }

    /** [ride] with no fixes from 100 s to 160 s into it (300 m of the climb) and everything after shifted [late] seconds later. */
    private fun rideWithGap(late: Double): List<LocationSample> =
        ride
            .filter { (it.time - t0).inWholeSeconds !in 101..159 }
            .map { if ((it.time - t0).inWholeSeconds >= 160) it.copy(time = it.time + (late * 1000).toLong().milliseconds) else it }

    @Test
    fun aBreakInTheRouteEndsAPassAcrossIt() {
        val matcher = LiveSegmentMatcher(listOf(climb, traverse), breakSeconds = 120L, breakMeters = 200.0)
        assertEquals(listOf("traverse"), matcher.update(rideWithGap(late = 300.0)).done.map { it.id })
    }

    @Test
    fun aShortGapOrOneInPlaceIsNoBreak() {
        val shortGap = LiveSegmentMatcher(listOf(climb, traverse), breakSeconds = 120L, breakMeters = 200.0)
        assertEquals(listOf("climb", "traverse"), shortGap.update(rideWithGap(late = 0.0)).done.map { it.id })
        assertEquals(
            listOf("climb", "traverse"),
            LiveSegmentMatcher(listOf(climb, traverse), breakSeconds = 120L, breakMeters = 400.0)
                .update(rideWithGap(late = 300.0))
                .done
                .map { it.id },
        )
    }

    @Test
    fun eachPartAfterABreakHidesItsOwnStart() {
        // No fixes from 1.6 km to 1.9 km north, then 300 s later: the part after the break starts 100 m short of the traverse, whose start
        // its own 300 m hidden start hides, as the whole track's hides the climb's.
        val broken =
            ride
                .filter { (it.time - t0).inWholeSeconds !in 341..399 }
                .map { if ((it.time - t0).inWholeSeconds >= 400) it.copy(time = it.time + 300_000.milliseconds) else it }
        val parts = LiveSegmentMatcher(listOf(climb, traverse), hiddenStartMeters = 300.0, breakSeconds = 120L, breakMeters = 200.0)
        assertTrue(parts.update(broken).done.isEmpty())
        val whole = LiveSegmentMatcher(listOf(climb, traverse), hiddenStartMeters = 300.0)
        assertEquals(listOf("traverse"), whole.update(broken).done.map { it.id })
    }

    @Test
    fun aLongTrackScansOnlyWhatIsNew() {
        // Four hours of riding back and forth well away from both segments, then the climb.
        val away = track((0..24).map { i -> 5_000.0 + (i % 2) * 3_000.0 to 5_000.0 } + listOf(0.0 to -100.0, 0.0 to 1100.0))
        val matcher = LiveSegmentMatcher(listOf(climb, traverse))
        var results = LiveResults()
        val elapsed = kotlin.time.measureTime { for (n in 1..away.size step 10) results = matcher.update(away.subList(0, n)) }
        results = matcher.update(away)
        assertEquals(listOf("climb"), results.done.map { it.id })
        assertTrue(elapsed.inWholeSeconds < 5, "took $elapsed")
    }

    @Test
    fun aShorterTrackStartsAgain() {
        val matcher = LiveSegmentMatcher(listOf(climb))
        assertEquals(1, matcher.update(ride).done.size)
        assertTrue(matcher.update(ride.take(10)).done.isEmpty())
    }
}
