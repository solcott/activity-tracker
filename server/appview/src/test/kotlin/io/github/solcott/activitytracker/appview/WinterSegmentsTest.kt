package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetActivitySegments
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetSegmentMayors
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TrailSeason
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Snowmobile, sled and snowshoe segments (segments/segment-records, segments/segment-leaderboards, segments/trail-attributes): indexed and
 * searched like any group, snowmobile rides matched but never ranked, and a snowshoe route's mark served only for the importer's records.
 */
class WinterSegmentsTest : SegmentTestBase() {
    private fun ApplicationTestBuilder.start() = application { appView(config.copy(segmentImporter = Did(importer)), db, verifier) }

    /** The importer's `feed.segment` of [sport] along [path] under [rkey], holding [trail] when given. */
    private fun imported(
        rkey: String,
        sport: String,
        path: List<Pair<Double, Double>> = straight,
        trail: String? = null,
        did: String = importer,
    ) =
        commit(
            did,
            Nsid.FEED_SEGMENT,
            rkey,
            """{"name":"Corridor 7","sport":"$sport","line":"${lineOf(path)}","source":"osm","license":"ODbL-1.0",""" +
                trail?.let { """"trail":$it,""" }.orEmpty() +
                """"createdAt":"2026-10-01T00:00:00Z"}""",
        )

    private fun activate(vararg uris: String) = runBlocking {
        db.tx { Segments.update({ Segments.uri inList uris.toList() }) { it[status] = SegmentStatus.ACTIVE } }
    }

    private fun sportOf(uri: String) = runBlocking { db.tx { Segments.selectAll().where { Segments.uri eq uri }.single()[Segments.sport] } }

    /** [did]'s activity [rkey] of [sport] along [straight], matched later. */
    private fun ride(rkey: String, did: String = alice, sport: String = Sport.SNOWMOBILE, speed: Double = 10.0) {
        matching(true, did)
        activity(rkey, sport = sport, did = did)
        track(rkey, pieces = listOf(alongStraight), did = did, speed = speed)
    }

    /** `searchSegments` over [straight] for every one of [sports], as repeated `sports` parameters. */
    private suspend fun HttpClient.search(sports: List<String>): SearchSegments.Output {
        val sw = at(-500.0, 400.0)
        val ne = at(500.0, 600.0)
        val box =
            "minLat=${(sw.lat * 1e7).roundToInt()}&minLng=${(sw.lng * 1e7).roundToInt()}" +
                "&maxLat=${(ne.lat * 1e7).roundToInt()}&maxLng=${(ne.lng * 1e7).roundToInt()}"
        val response = get("/xrpc/${SearchSegments.NSID}?$box" + sports.joinToString("") { "&sports=$it" })
        val body = response.bodyAsText()
        assertEquals(HttpStatusCode.OK, response.status, body)
        return AtJson.decodeFromString(SearchSegments.method.output, body)
    }

    @Test
    fun sledAndSnowmobileSegmentsAreIndexedAndSearched() = testApplication {
        start()
        imported("corridor", SegmentSportGroup.SNOWMOBILE)
        imported("rodel", SegmentSportGroup.SLED, path = listOf(100.0 to 0.0, 100.0 to 1000.0))
        imported("trail", SegmentSportGroup.HIKE, path = listOf(200.0 to 0.0, 200.0 to 1000.0))
        assertEquals(SegmentSportGroup.SNOWMOBILE, sportOf(segmentUri("corridor", importer)))
        assertEquals(SegmentSportGroup.SLED, sportOf(segmentUri("rodel", importer)))

        val every = client.search(SegmentSportGroup.all)
        assertEquals(10, SegmentSportGroup.all.size)
        assertEquals(3, every.segments.size, "all ten groups at once")
        val snow = client.search(listOf(SegmentSportGroup.ALPINE, SegmentSportGroup.SKI, SegmentSportGroup.NORDIC, SegmentSportGroup.SLED))
        assertEquals(listOf(segmentUri("rodel", importer)), snow.segments.map { it.uri.value })
        val snowmobile = client.search(listOf(SegmentSportGroup.SNOWMOBILE))
        assertEquals(listOf(segmentUri("corridor", importer)), snowmobile.segments.map { it.uri.value })
    }

    @Test
    fun aSnowmobileRideMatchesTheSnowmobileSegmentAndNeverTheHikeOne() {
        imported("corridor", SegmentSportGroup.SNOWMOBILE)
        imported("trail", SegmentSportGroup.HIKE)
        ride("3ka")
        match()
        assertEquals(listOf(segmentUri("corridor", importer)), efforts().map { it.segment })
    }

    @Test
    fun nothingMatchesASledRun() {
        imported("rodel", SegmentSportGroup.SLED)
        ride("3ka", sport = Sport.WALK, speed = 1.5)
        ride("3kb", did = bob, sport = Sport.SKI)
        match()
        assertTrue(efforts().isEmpty())
    }

    @Test
    fun snowmobileEffortsAreNeverRanked() = testApplication {
        start()
        imported("corridor", SegmentSportGroup.SNOWMOBILE)
        ride("3ka")
        ride("3kb", did = bob)
        ride("3kc", did = carol)
        match()
        activate(segmentUri("corridor", importer))

        val corridor = mapOf("segment" to segmentUri("corridor", importer))
        assertTrue(client.xrpcOk(GetSegmentLeaderboard.method, corridor).entries.isEmpty(), "no leaderboard")
        assertTrue(client.xrpcOk(GetSegmentMayors.method, corridor).entries.isEmpty(), "no Mayors")

        val own = client.xrpcOk(GetActivitySegments.method, mapOf("activity" to activityUri("3ka")), alice).efforts.single()
        assertNull(own.best, "never the fastest")
        assertNull(own.rank)
        assertNull(own.notRanked)
    }

    @Test
    fun aTrailPageLeadsItsRideSegmentButNotItsSnowmobileOne() = testApplication {
        start()
        commit(
            importer,
            Nsid.FEED_PATH,
            "beaver",
            """{"name":"Beaver Creek Trail","kind":"trail","lines":["${lineOf(straight)}"],"source":"osm","license":"ODbL-1.0",""" +
                """"createdAt":"2026-10-01T00:00:00Z"}""",
        )
        imported("ride", SegmentSportGroup.RIDE)
        imported("corridor", SegmentSportGroup.SNOWMOBILE)
        ride("3ka", sport = Sport.RIDE, speed = 5.0)
        ride("3kb", sport = Sport.SNOWMOBILE)
        match()
        activate(segmentUri("ride", importer), segmentUri("corridor", importer))

        val leaders =
            client.xrpcOk(GetPath.method, mapOf("uri" to "at://$importer/${Nsid.FEED_PATH}/beaver")).leaders.associateBy {
                it.segment.value
            }
        assertTrue(segmentUri("ride", importer) in leaders, "the ride segment carries its leader")
        assertTrue(segmentUri("corridor", importer) !in leaders, "the snowmobile segment carries none")
    }

    @Test
    fun aSnowshoeMarkIsServedOnlyForTheImportersRecords() = testApplication {
        start()
        val trail = """{"snowshoe":true,"seasons":["winter"]}"""
        imported("moose", SegmentSportGroup.HIKE, trail = trail)
        imported("mine", SegmentSportGroup.HIKE, path = listOf(300.0 to 0.0, 300.0 to 1000.0), trail = trail, did = alice)

        val moose = client.xrpcOk(GetSegment.method, mapOf("uri" to segmentUri("moose", importer))).segment
        assertEquals(true, moose.trail?.snowshoe)
        assertEquals(listOf(TrailSeason.WINTER), moose.trail?.seasons)
        val mine = client.xrpcOk(GetSegment.method, mapOf("uri" to segmentUri("mine", alice))).segment
        assertNull(mine.trail, "an athlete's segment carries no trail attributes")
    }
}
