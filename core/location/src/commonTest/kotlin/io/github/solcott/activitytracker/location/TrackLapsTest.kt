package io.github.solcott.activitytracker.location

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Laps round a closed track and time on a pump track (segments/lap-tracks). */
class TrackLapsTest {
    private val origin = GeoPoint(40.0, -111.0)
    private val metersPerDegreeLat = 6_371_000.0 * PI / 180
    private val metersPerDegreeLng = metersPerDegreeLat * cos(origin.lat * PI / 180)

    private fun at(east: Double, north: Double) = GeoPoint(origin.lat + north / metersPerDegreeLat, origin.lng + east / metersPerDegreeLng)

    /** A stadium oval [length] round with straights of [straight] meters, counterclockwise from the middle of its south straight. */
    private class Oval(val length: Double, val straight: Double) {
        val radius = (length - 2 * straight) / (2 * PI)
        private val curve = PI * radius

        /** East and north, in meters, [s] meters round from the start. */
        fun at(s: Double): Pair<Double, Double> {
            val half = straight / 2
            val d = ((s % length) + length) % length
            // The stretches in order: half the south straight, the east curve, the north straight, the west curve, the rest of the south.
            val eastCurve = half
            val north = eastCurve + curve
            val westCurve = north + straight
            val south = westCurve + curve
            return when {
                d < eastCurve -> d to -radius
                d < north -> arc(half, (d - eastCurve) / radius - PI / 2)
                d < westCurve -> (half - (d - north)) to radius
                d < south -> arc(-half, (d - westCurve) / radius + PI / 2)
                else -> (-half + (d - south)) to -radius
            }
        }

        private fun arc(centreEast: Double, angle: Double) = (centreEast + radius * cos(angle)) to (radius * sin(angle))
    }

    private val running = Oval(length = 400.0, straight = 84.39)
    private val circuit = Oval(length = 2100.0, straight = 500.0)

    private fun lineOf(oval: Oval): List<GeoPoint> {
        val n = (oval.length / 2).toInt()
        return (0..n).map { i -> oval.at(oval.length * i / n).let { (e, nn) -> at(e, nn) } }
    }

    /** A drift of up to [amplitude] meters, the same on every run. */
    private fun drift(i: Int, amplitude: Double) = amplitude * sin(i * 1.7) * cos(i * 0.61)

    /**
     * Samples every [every] seconds going round [oval] at [speed] from [from] to [to] meters round (negative [speed] goes clockwise), with
     * [offset] meters off the line outward at each distance round and GPS [jitter].
     */
    @Suppress("LongParameterList")
    private fun lapsOf(
        oval: Oval,
        from: Double,
        to: Double,
        speed: Double,
        every: Double = 1.0,
        t0: Double = 0.0,
        jitter: Double = 0.0,
        offset: (Double) -> Double = { 0.0 },
    ): List<TimedPoint> {
        val count = ((to - from) / speed / every).toInt()
        return (0..count).map { i ->
            val s = from + speed * every * i
            val (e, n) = oval.at(s)
            val (e2, n2) = oval.at(s + 1)
            // Outward is to the right of the counterclockwise direction.
            val dx = e2 - e
            val dy = n2 - n
            val len = kotlin.math.sqrt(dx * dx + dy * dy)
            val out = offset(s)
            val p = at(e + dy / len * out + drift(i, jitter), n - dx / len * out + drift(i + 7, jitter))
            TimedPoint(p.lat, p.lng, t0 + every * i)
        }
    }

    private fun laps(oval: Oval, piece: List<TimedPoint>) = SegmentGeometry.laps(piece, SegmentGeometry.resample(lineOf(oval)))

    @Test
    fun sixLapsOfACycleCircuit() {
        val piece = lapsOf(circuit, from = -300.0, to = 6 * 2100.0 + 200.0, speed = 12.0)
        val laps = laps(circuit, piece)
        assertEquals(6, laps.size)
        for (lap in laps) assertEquals(175_000.0, lap.millis.toDouble(), 400.0, "lap ${lap.millis}")
    }

    @Test
    fun lapsAreTimedFromLineToLineToTheMillisecond() {
        val piece = lapsOf(circuit, from = -100.0, to = 2 * 2100.0 + 100.0, speed = 12.0, every = 1.0)
        val laps = laps(circuit, piece)
        assertEquals(2, laps.size)
        // 100 m at 12 m/s before the line: the first crossing is 8.333 s in.
        assertEquals(8.333, laps[0].start, 0.01)
        assertEquals(laps[0].end, laps[1].start, 0.001)
        assertEquals(175_000.0, laps[1].millis.toDouble(), 20.0)
    }

    @Test
    fun aLapCutAcrossTheInfieldIsNoLapAndItsNeighboursAre() {
        // Into the infield by 45 m halfway down the back straight of the second lap.
        val piece =
            lapsOf(running, from = -20.0, to = 3 * 400.0 + 20.0, speed = 5.0) { s ->
                if (s in 580.0..620.0) -45.0 else 0.0
            }
        val laps = laps(running, piece)
        assertEquals(2, laps.size)
        assertTrue(laps[0].end < 100.0, "first lap ends ${laps[0].end}")
        assertTrue(laps[1].start > 160.0, "second counted lap starts ${laps[1].start}")
    }

    @Test
    fun theWrongWayRoundIsNoLap() {
        val clockwise = lapsOf(running, from = 20.0, to = -3 * 400.0 - 20.0, speed = -5.0)
        assertEquals(0, laps(running, clockwise).size)
    }

    @Test
    fun aPartialLapIsNoLap() {
        val piece = lapsOf(circuit, from = -50.0, to = 1000.0, speed = 12.0)
        assertEquals(0, laps(circuit, piece).size)
    }

    @Test
    fun oneHertzRunningWithDriftKeepsItsLaps() {
        val piece = lapsOf(running, from = -15.0, to = 24 * 400.0 + 15.0, speed = 4.2, jitter = 6.0)
        assertEquals(24, laps(running, piece).size)
    }

    @Test
    fun timeOnAPumpTrackCountsEitherWay() {
        val pump = Oval(length = 140.0, straight = 30.0)
        val line = lineOf(pump)
        // Five minutes each way round.
        val forward = lapsOf(pump, from = 0.0, to = 300 * 4.0, speed = 4.0, t0 = 100.0)
        val back = lapsOf(pump, from = 1200.0, to = 1200.0 - 300 * 4.0, speed = -4.0, t0 = 401.0)
        val within = assertNotNull(SegmentGeometry.timeWithin(forward + back, line))
        assertEquals(100.0, within.firstEntry)
        assertEquals(600.0, within.seconds, 1.5)
    }

    @Test
    fun ridingPastAPumpTrackIsTwentySeconds() {
        val pump = Oval(length = 140.0, straight = 30.0)
        val line = lineOf(pump)
        // Along the south edge, 20 m outside the line, for 20 s, then away.
        val past =
            (0..40).map { i ->
                val p = at(-60.0 + i * 3.0, -pump.radius - (if (i in 10..30) 20.0 else 80.0))
                TimedPoint(p.lat, p.lng, i.toDouble())
            }
        val within = assertNotNull(SegmentGeometry.timeWithin(past, line))
        assertEquals(20.0, within.seconds)
        assertNull(SegmentGeometry.timeWithin(past.filterIndexed { i, _ -> i !in 10..30 }, line))
    }
}
