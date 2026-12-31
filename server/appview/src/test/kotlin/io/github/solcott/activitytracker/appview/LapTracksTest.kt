package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.PinResult
import io.github.solcott.activitytracker.appview.segments.SegmentNameRules
import io.github.solcott.activitytracker.appview.segments.Tracks
import io.github.solcott.activitytracker.appview.segments.mayPropose
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CheckSegment
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.GetActivitySegments
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GetSegmentEfforts
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetSegmentMayors
import io.github.solcott.activitytracker.lexicon.app.PersonalMark
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.SegmentTrackData
import io.github.solcott.activitytracker.lexicon.app.SegmentTrackPiece
import io.github.solcott.activitytracker.lexicon.app.SegmentTracks
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TrackType
import io.github.solcott.activitytracker.lexicon.app.TrackView
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * Lap tracks (segments/lap-tracks): who may publish a track and of what type, an activity's one effort per track, boards ranked by the best
 * lap on ranked tracks alone, and what the views serve of laps.
 */
class LapTracksTest : SegmentTestBase() {
    private fun ApplicationTestBuilder.start() = application { appView(config, db, verifier) }

    @AfterTest
    fun resetThreshold() {
        Tracks.rankedMeters = SegmentTracks.DEFAULT_RANKED_METERS
    }

    /** A stadium oval [length] round with straights of [straight] meters, counterclockwise from the middle of its south straight. */
    private class Oval(val length: Double, val straight: Double, val east: Double = 0.0) {
        val radius = (length - 2 * straight) / (2 * PI)
        private val curve = PI * radius

        /** East and north, in meters, [s] meters round from the start. */
        fun at(s: Double): Pair<Double, Double> = round(s).let { (e, n) -> e + east to n }

        private fun round(s: Double): Pair<Double, Double> {
            val half = straight / 2
            val d = ((s % length) + length) % length
            // Half the south straight, the east curve, the north straight, the west curve, then the rest of the south straight.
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

        /** Its line: a point every 5 m or so, closed. */
        fun line(): List<Pair<Double, Double>> {
            val n = (length / 5).toInt()
            return (0..n).map { at(length * it / n) }
        }
    }

    private val velodrome = Oval(length = 1000.0, straight = 250.0)
    private val running = Oval(length = 400.0, straight = 84.39)
    private val pump = Oval(length = 120.0, straight = 20.0)
    private val circuit = Oval(length = 2100.0, straight = 500.0)

    /** A `feed.segment` of kind `track` along [path], written by [did] under [rkey]. */
    @Suppress("LongParameterList") // The fields a test varies.
    private fun lapTrack(
        rkey: String,
        type: String?,
        sport: String,
        path: List<Pair<Double, Double>>,
        did: String = importer,
        kind: String? = SegmentKind.TRACK,
    ) =
        commit(
            did,
            Nsid.FEED_SEGMENT,
            rkey,
            """{"name":"Track $rkey","sport":"$sport",${kind?.let { """"kind":"$it",""" }.orEmpty()}""" +
                """${type?.let { """"trackType":"$it",""" }.orEmpty()}"line":"${lineOf(path)}",""" +
                """"source":"osm","license":"ODbL-1.0","createdAt":"2026-10-01T00:00:00Z"}""",
        )

    private fun row(uri: String) = runBlocking { db.tx { Segments.selectAll().where { Segments.uri eq uri }.firstOrNull() } }

    /**
     * A stint round [oval]: from 30 m before its start, each lap at its own speed in [speeds] (m/s), to [end] meters round (30 m past the
     * last lap by default), sampled each second.
     */
    private class Stint(val oval: Oval, val speeds: List<Double>, val end: Double = oval.length * speeds.size + 30)

    /** [did]'s activity [rkey] of [sport] at [tier], its segment track one piece per stint, a minute apart. */
    @Suppress("LongParameterList") // The fields a test varies.
    private fun session(
        rkey: String,
        stints: List<Stint>,
        sport: String = Sport.RIDE,
        did: String = alice,
        tier: String = Visibility.PUBLIC,
        startedAt: String = "2026-10-05T23:30:00Z",
    ) {
        matching(true, did)
        activity(rkey, tier = tier, sport = sport, did = did, startedAt = startedAt)
        var clock = 0L
        val pieces = stints.map { stint ->
            val lat = mutableListOf<Int>()
            val lng = mutableListOf<Int>()
            val t = mutableListOf<Long>()
            var s = -30.0
            while (s <= stint.end) {
                val p = stint.oval.at(s).let { (e, n) -> at(e, n) }
                lat += (p.lat * 1e7).roundToInt()
                lng += (p.lng * 1e7).roundToInt()
                t += clock
                val lap = (s / stint.oval.length).toInt().coerceIn(0, stint.speeds.lastIndex)
                s += stint.speeds[lap]
                clock += 1
            }
            clock += 60
            SegmentTrackPiece(lat, lng = lng, t = t)
        }
        putTrack(rkey, AtJson.encodeToString(SegmentTrackData.serializer(), SegmentTrackData(pieces)).encodeToByteArray(), did)
    }

    /** The speed going round [oval] once in [seconds]. */
    private fun lapIn(oval: Oval, seconds: Double) = oval.length / seconds

    private data class LapEffort(val id: String, val activity: String, val elapsed: Long, val laps: Int?, val bestLapMs: Long?)

    private fun lapEfforts(segment: String): List<LapEffort> = runBlocking {
        db.tx {
            SegmentEfforts.selectAll()
                .where { SegmentEfforts.segmentUri eq segment }
                .map {
                    LapEffort(
                        it[SegmentEfforts.id],
                        it[SegmentEfforts.activityUri],
                        it[SegmentEfforts.elapsedS],
                        it[SegmentEfforts.lapCount],
                        it[SegmentEfforts.bestLapMs],
                    )
                }
        }
    }

    private suspend fun HttpClient.checkSegment(sport: String, path: List<Pair<Double, Double>>, caller: String) =
        post("/xrpc/${Nsid.FEED_CHECK_SEGMENT}") {
            header(HttpHeaders.Authorization, "Bearer ${keys.getValue(caller).serviceJwt(caller, service, Nsid.FEED_CHECK_SEGMENT)}")
            contentType(ContentType.Application.Json)
            setBody(AtJson.encodeToString(CheckSegment.Input.serializer(), CheckSegment.Input(sport, line = lineOf(path))))
        }

    private suspend fun HttpClient.own(rkey: String, did: String = alice): List<EffortView> =
        xrpcOk(GetActivitySegments.method, mapOf("activity" to activityUri(rkey, did)), did).efforts

    // segments/segment-records, segments/lap-tracks: indexing.

    @Test
    fun onlyTheImporterPublishesTracksOfATypePairedWithTheirGroup() {
        lapTrack("athletes", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line(), did = alice)
        assertNull(row(segmentUri("athletes", alice)), "an athlete's track")

        lapTrack("circuit-ride", TrackType.CIRCUIT, SegmentSportGroup.RIDE, circuit.line())
        assertNull(row(segmentUri("circuit-ride", importer)), "a circuit in the ride group")

        lapTrack("untyped", null, SegmentSportGroup.RIDE, velodrome.line())
        assertNull(row(segmentUri("untyped", importer)), "a track without a type")

        lapTrack("open", TrackType.RUNNING, SegmentSportGroup.RUN, listOf(0.0 to 0.0, 0.0 to 300.0))
        assertNull(row(segmentUri("open", importer)), "a track 300 m open")

        lapTrack("motor-run", null, SegmentSportGroup.MOTOR, circuit.line(), kind = null)
        assertNull(row(segmentUri("motor-run", importer)), "a motor segment that isn't a track")

        lapTrack("pump", TrackType.PUMP, SegmentSportGroup.RIDE, pump.line())
        val pumpRow = assertNotNull(row(segmentUri("pump", importer)), "a 120 m pump track, under the ride group's minimum")
        assertEquals(SegmentKind.TRACK, pumpRow[Segments.kind])
        assertEquals(TrackType.PUMP, pumpRow[Segments.trackType])
        assertEquals(SegmentStatus.ACTIVE, pumpRow[Segments.status])

        lapTrack("kart", TrackType.CIRCUIT, SegmentSportGroup.MOTOR, circuit.line())
        assertEquals(TrackType.CIRCUIT, row(segmentUri("kart", importer))?.get(Segments.trackType))
    }

    @Test
    fun tracksDuplicateOnlyTracks() {
        lapTrack("velodrome", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line())
        segment("3kr", path = velodrome.line(), sport = SegmentSportGroup.RIDE, did = alice)
        assertEquals(SegmentStatus.PROPOSED, row(segmentUri("3kr"))?.get(Segments.status), "a run round the track is no duplicate of it")

        lapTrack("again", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line())
        assertEquals(SegmentStatus.DUPLICATE, row(segmentUri("again", importer))?.get(Segments.status))
        assertEquals(segmentUri("velodrome", importer), row(segmentUri("again", importer))?.get(Segments.duplicateOf))
    }

    @Test
    fun aDuplicatePinOnATrackMustNameATrack() = runBlocking {
        val pins = indexer.segmentPins
        val operator = Did("did:plc:operator")
        lapTrack("velodrome", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line())
        lapTrack("pump", TrackType.PUMP, SegmentSportGroup.RIDE, pump.line())
        segment("3kr", path = velodrome.line().map { (e, n) -> e + 2000 to n }, sport = SegmentSportGroup.RIDE, did = alice)

        val toRun = pins.pinStatus(segmentUri("velodrome", importer), SegmentStatus.DUPLICATE, segmentUri("3kr"), operator)
        assertTrue(toRun is PinResult.Invalid, "a duplicate of a run: $toRun")
        assertEquals(SegmentStatus.ACTIVE, row(segmentUri("velodrome", importer))?.get(Segments.status))

        assertEquals(
            PinResult.Pinned,
            pins.pinStatus(segmentUri("pump", importer), SegmentStatus.DUPLICATE, segmentUri("velodrome", importer), operator),
        )
        assertEquals(SegmentStatus.DUPLICATE, row(segmentUri("pump", importer))?.get(Segments.status))
    }

    @Test
    fun noOneMayProposeATracksName() {
        lapTrack("velodrome", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line())
        for (day in 1..5) {
            session("3ka$day", listOf(Stint(velodrome, listOf(10.0, 10.0))), startedAt = "2026-10-0${day}T10:00:00Z")
        }
        match()
        assertTrue(lapEfforts(segmentUri("velodrome", importer)).isNotEmpty())
        assertFalse(
            runBlocking { db.tx { mayPropose(segmentUri("velodrome", importer), alice, 0L, SegmentNameRules(proposerDays = 1)) } },
        )
    }

    @Test
    fun checkSegmentRefusesMotorAndTracks() = testApplication {
        start()
        val motor = client.checkSegment(SegmentSportGroup.MOTOR, circuit.line(), alice)
        assertEquals(HttpStatusCode.BadRequest, motor.status, motor.bodyAsText())
        val ride = client.checkSegment(SegmentSportGroup.RIDE, velodrome.line(), alice)
        assertEquals(HttpStatusCode.OK, ride.status, "a ride round a velodrome is checked as a run: ${ride.bodyAsText()}")
    }

    // segments/lap-tracks: matching.

    @Test
    fun oneSessionIsOneEffortWithItsLaps() {
        lapTrack("velodrome", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line())
        session("3ka", listOf(Stint(velodrome, listOf(lapIn(velodrome, 105.0), lapIn(velodrome, 100.0), lapIn(velodrome, 110.0)))))
        match()

        val effort = lapEfforts(segmentUri("velodrome", importer)).single()
        assertEquals(3, effort.laps)
        assertEquals(100_000.0, effort.bestLapMs!!.toDouble(), 50.0)
        assertEquals(315.0, effort.elapsed.toDouble(), 2.0, "time on the track: first lap's start to last lap's end")

        // A rerun replaces it under the same id.
        runBlocking { db.tx { indexer.segmentJobs.enqueueTrack(trackUri("3ka"), 0L) } }
        match()
        assertEquals(effort.id, lapEfforts(segmentUri("velodrome", importer)).single().id)
    }

    @Test
    fun aPausedSessionSumsItsLapsAndLeavesOutThePause() {
        lapTrack("velodrome", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line())
        val tens = listOf(lapIn(velodrome, 100.0), lapIn(velodrome, 100.0))
        session("3ka", listOf(Stint(velodrome, tens), Stint(velodrome, tens)))
        match()

        val effort = lapEfforts(segmentUri("velodrome", importer)).single()
        assertEquals(4, effort.laps)
        assertEquals(400.0, effort.elapsed.toDouble(), 3.0)
    }

    @Test
    fun aPartialLapIsntCounted() {
        lapTrack("velodrome", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line())
        session("3ka", listOf(Stint(velodrome, listOf(10.0, 10.0, 10.0), end = 2500.0)))
        session("3kb", listOf(Stint(velodrome, listOf(10.0), end = 700.0)), did = bob)
        match()

        val efforts = lapEfforts(segmentUri("velodrome", importer))
        assertEquals(2, efforts.single { it.activity == activityUri("3ka") }.laps)
        assertTrue(efforts.none { it.activity == activityUri("3kb", bob) }, "no whole lap, no effort")
    }

    @Test
    fun aPumpTrackTimesTheMinutesSpentOnIt() {
        lapTrack("pump", TrackType.PUMP, SegmentSportGroup.RIDE, pump.line())
        session("3ka", listOf(Stint(pump, List(5) { 4.0 })))
        session("3kb", listOf(Stint(pump, listOf(4.0), end = 100.0)), did = bob)
        match()

        val effort = lapEfforts(segmentUri("pump", importer)).single()
        assertEquals(activityUri("3ka"), effort.activity, "40 s on it isn't a session")
        assertNull(effort.laps)
        assertNull(effort.bestLapMs)
        assertTrue(effort.elapsed >= SegmentTracks.MIN_TIME_WITHIN_S, "${effort.elapsed} s")
    }

    // segments/segment-leaderboards, segments/segment-mayors.

    @Test
    fun rankedTracksRankBestLapsToTheTenth() = testApplication {
        start()
        lapTrack("velodrome", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line())
        session("3ka", listOf(Stint(velodrome, listOf(lapIn(velodrome, 120.0), lapIn(velodrome, 100.03)))))
        session("3kb", listOf(Stint(velodrome, listOf(lapIn(velodrome, 100.06), lapIn(velodrome, 130.0)))), did = bob)
        session("3kc", listOf(Stint(velodrome, listOf(lapIn(velodrome, 101.5)))), did = carol)
        // 1000 m in 30 s is over the ride cap: on the activity, never on the board.
        session("3kd", listOf(Stint(velodrome, listOf(lapIn(velodrome, 30.0)))), did = "did:plc:dave")
        match()

        val board = client.xrpcOk(GetSegmentLeaderboard.method, mapOf("segment" to segmentUri("velodrome", importer)))
        assertEquals(setOf(alice to 1, bob to 1, carol to 3), board.entries.map { it.athlete.did.value to it.rank }.toSet())
        assertTrue(board.entries.all { it.effort.bestLapMs != null && it.effort.lapCount != null })

        val mayors = client.xrpcOk(GetSegmentMayors.method, mapOf("segment" to segmentUri("velodrome", importer)))
        assertEquals(3, mayors.entries.size, "a ranked track has Mayors")

        val own = client.own("3ka").single()
        assertEquals(true, own.best)
        assertEquals(1, own.rank)
        val fast = client.own("3kd", "did:plc:dave").single()
        assertEquals("implausible", fast.notRanked)
        assertNull(fast.bestLapMs, "no lap within the cap")
    }

    @Test
    fun circuitsListLapsButRankNothing() = testApplication {
        start()
        lapTrack("kart", TrackType.CIRCUIT, SegmentSportGroup.MOTOR, circuit.line())
        session("3ka", listOf(Stint(circuit, listOf(40.0, 42.0))), sport = Sport.KARTING)
        match()

        val kart = mapOf("segment" to segmentUri("kart", importer))
        assertTrue(client.xrpcOk(GetSegmentLeaderboard.method, kart).entries.isEmpty())
        assertTrue(client.xrpcOk(GetSegmentMayors.method, kart).entries.isEmpty())
        val effort = client.own("3ka").single()
        assertEquals(2, effort.lapCount)
        assertNotNull(effort.bestLapMs, "a circuit shows its best lap")
        assertNull(effort.best)
        assertNull(effort.rank)
        assertNull(effort.notRanked)
        assertEquals(TrackView(TrackType.CIRCUIT, ranked = false), effort.segment.track)
    }

    @Test
    fun aThresholdChangeAppliesWithoutRematching() = testApplication {
        start()
        lapTrack("oval", TrackType.RUNNING, SegmentSportGroup.RUN, running.line())
        session("3ka", listOf(Stint(running, listOf(5.0, 5.0))), sport = Sport.RUN)
        match()
        val oval = mapOf("segment" to segmentUri("oval", importer))
        assertTrue(client.xrpcOk(GetSegmentLeaderboard.method, oval).entries.isEmpty(), "400 m is under 800")
        assertEquals(false, client.xrpcOk(GetSegment.method, mapOf("uri" to segmentUri("oval", importer))).segment.track?.ranked)

        Tracks.rankedMeters = 400
        assertTrue(jobs().isEmpty())
        assertEquals(listOf(alice), client.xrpcOk(GetSegmentLeaderboard.method, oval).entries.map { it.athlete.did.value })
        assertEquals(true, client.xrpcOk(GetSegment.method, mapOf("uri" to segmentUri("oval", importer))).segment.track?.ranked)
    }

    // segments/lap-tracks: views.

    @Test
    fun shortTracksNeverShowALapTime() = testApplication {
        start()
        lapTrack("oval", TrackType.RUNNING, SegmentSportGroup.RUN, running.line())
        session("3ka", listOf(Stint(running, listOf(5.0, 5.0, 5.0))), sport = Sport.RUN)
        match()
        assertNotNull(lapEfforts(segmentUri("oval", importer)).single().bestLapMs, "stored for when it's ranked")

        val effort = client.own("3ka").single()
        assertEquals(3, effort.lapCount)
        assertNull(effort.bestLapMs, "not even to its own athlete")
        assertNull(effort.best)
        assertNull(effort.rank)
        assertNull(effort.notRanked)
        val listed =
            client.xrpcOk(GetSegmentEfforts.method, mapOf("segment" to segmentUri("oval", importer), "actor" to alice), bob).efforts
        assertNull(listed.single().bestLapMs)
    }

    @Test
    fun segmentViewsDescribeTheirTrack() = testApplication {
        start()
        lapTrack("velodrome", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line())
        lapTrack("pump", TrackType.PUMP, SegmentSportGroup.RIDE, pump.line())
        segment("3kr", did = alice)

        fun track(uri: String) = runBlocking { client.xrpcOk(GetSegment.method, mapOf("uri" to uri)).segment.track }
        assertEquals(TrackView(TrackType.CYCLING, ranked = true), track(segmentUri("velodrome", importer)))
        assertEquals(TrackView(TrackType.PUMP, ranked = false), track(segmentUri("pump", importer)))
        assertNull(track(segmentUri("3kr")))
    }

    @Test
    fun rankedTrackEffortsListByBestLapAndOthersNewestFirst() = testApplication {
        start()
        lapTrack("velodrome", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line())
        val shifted = Oval(running.length, running.straight, east = 3000.0)
        lapTrack("oval", TrackType.RUNNING, SegmentSportGroup.RUN, shifted.line())
        val laps = listOf(105.0, 100.0, 110.0)
        for ((day, seconds) in laps.withIndex()) {
            session("3kv$day", listOf(Stint(velodrome, listOf(lapIn(velodrome, seconds)))), startedAt = "2026-10-0${day + 1}T10:00:00Z")
        }
        for (day in 0..2) {
            session("3ko$day", listOf(Stint(shifted, listOf(5.0))), sport = Sport.RUN, startedAt = "2026-10-0${day + 1}T10:00:00Z")
        }
        match()

        fun listed(segment: String) = runBlocking {
            client.xrpcOk(GetSegmentEfforts.method, mapOf("segment" to segment, "actor" to alice, "limit" to "2"), alice)
        }
        val first = listed(segmentUri("velodrome", importer))
        assertEquals(listOf(activityUri("3kv1"), activityUri("3kv0")), first.efforts.map { it.activity.value })
        val next =
            client.xrpcOk(
                GetSegmentEfforts.method,
                mapOf("segment" to segmentUri("velodrome", importer), "actor" to alice, "cursor" to first.cursor!!),
                alice,
            )
        assertEquals(listOf(activityUri("3kv2")), next.efforts.map { it.activity.value })

        val newest = listed(segmentUri("oval", importer)).efforts.map { it.activity.value }
        assertEquals(listOf(activityUri("3ko2"), activityUri("3ko1")), newest)
    }

    @Test
    fun theViewersBestOnARankedTrackIsTheirFastestLap() = testApplication {
        start()
        lapTrack("velodrome", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line())
        // 1000 m in 30 s is over the ride cap: the least time on the track, with no lap counted.
        session("3kh", listOf(Stint(velodrome, listOf(lapIn(velodrome, 30.0)))), startedAt = "2026-10-01T10:00:00Z")
        // Two slow laps, less time on the track than the four faster ones.
        session("3ks", listOf(Stint(velodrome, List(2) { lapIn(velodrome, 110.0) })), startedAt = "2026-10-02T10:00:00Z")
        match()
        val uri = segmentUri("velodrome", importer)
        val quickest = lapEfforts(uri).minBy { it.elapsed }
        assertEquals(activityUri("3kh") to null, quickest.activity to quickest.bestLapMs, "the least time on the track has no lap")
        fun best() = runBlocking { client.xrpcOk(GetSegment.method, mapOf("uri" to uri), alice).segment.viewer?.best }
        assertEquals(activityUri("3ks"), assertNotNull(best()).activity.value)

        session("3kf", listOf(Stint(velodrome, List(4) { lapIn(velodrome, 100.0) })), startedAt = "2026-10-03T10:00:00Z")
        match()
        val fastest = assertNotNull(best())
        assertEquals(activityUri("3kf"), fastest.activity.value)
        assertEquals(true, fastest.best)
    }

    @Test
    fun aFollowersTrackEffortIsHiddenFromAStranger() = testApplication {
        start()
        lapTrack("velodrome", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line())
        session("3ka", listOf(Stint(velodrome, listOf(10.0, 10.0))), tier = Visibility.FOLLOWERS)
        match()
        assertNotEquals(emptyList(), lapEfforts(segmentUri("velodrome", importer)))

        assertEquals("NotFound", client.xrpcError(GetActivitySegments.method, mapOf("activity" to activityUri("3ka")), carol))
        val listed = client.xrpcOk(GetSegmentEfforts.method, mapOf("segment" to segmentUri("velodrome", importer), "actor" to alice), carol)
        assertTrue(listed.efforts.isEmpty())
    }

    // segments/personal-marks

    @Test
    fun aRankedTracksSessionsAreMarkedByBestLapAndOthersNever() = testApplication {
        start()
        lapTrack("velodrome", TrackType.CYCLING, SegmentSportGroup.RIDE, velodrome.line())
        session(
            "3ka",
            listOf(Stint(velodrome, List(2) { lapIn(velodrome, 110.0) })),
            tier = Visibility.SELF,
            startedAt = "2026-10-01T10:00:00Z",
        )
        // Longer on the track, but a faster lap.
        session("3kb", listOf(Stint(velodrome, List(4) { lapIn(velodrome, 100.0) })), startedAt = "2026-10-02T10:00:00Z")
        session("3kc", listOf(Stint(velodrome, List(1) { lapIn(velodrome, 105.0) })), startedAt = "2026-10-03T10:00:00Z")
        match()

        assertEquals(PersonalMark.FIRST_TIME, client.own("3ka").single().personalMark)
        val pr = client.own("3kb").single()
        assertEquals(PersonalMark.PR, pr.personalMark)
        assertEquals(10_000.0, assertNotNull(pr.gainMs).toDouble(), 200.0)
        assertEquals(0, assertNotNull(pr.gainMs) % 100, "whole tenths")
        assertEquals(PersonalMark.SECOND_BEST, client.own("3kc").single().personalMark)

        val query = mapOf("segment" to segmentUri("velodrome", importer), "actor" to alice)
        val listed = client.xrpcOk(GetSegmentEfforts.method, query, bob).efforts
        assertEquals(listOf(PersonalMark.PR to null, PersonalMark.SECOND_BEST to null), listed.map { it.personalMark to it.gainMs })

        lapTrack("pump", TrackType.PUMP, SegmentSportGroup.RIDE, pump.line().map { (e, n) -> e + 5000 to n })
        val far = Oval(length = 120.0, straight = 20.0, east = 5000.0)
        session("3kd", listOf(Stint(far, List(3) { lapIn(far, 20.0) })), startedAt = "2026-10-04T10:00:00Z")
        match()
        assertNull(client.own("3kd").single().personalMark, "a pump track is unranked")
    }
}
