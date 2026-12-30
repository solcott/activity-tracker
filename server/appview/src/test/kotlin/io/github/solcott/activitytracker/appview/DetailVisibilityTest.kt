package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.StreamSource
import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.db.ActivityDetails
import io.github.solcott.activitytracker.appview.db.ActivityStreams
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.HandleLookup
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivitiesByStart
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.StreamChannel
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.junit.Rule

/**
 * Per-category detail visibility (`feed/detail-visibility`): details records and per-tier streams, each served only to viewers admitted to
 * its tier, merged with the activity's own.
 */
class DetailVisibilityTest {
    private val service = "did:web:localhost%3A8081"
    private val alice = "did:plc:alice"
    private val bob = "did:plc:bob"
    private val carol = "did:plc:carol"
    private val dave = "did:plc:dave"
    private val keys = listOf(alice, bob, carol, dave).associateWith { TestAccountKey() }

    @get:Rule val h2 = TestH2()
    private val db = h2.db
    private val indexer = Indexer(db, HandleLookup { did -> did.value.substringAfterLast(':') + ".test" })
    private val config = AppViewConfig.fromEnv(emptyMap())
    private val verifier = ServiceAuthVerifier(service, keys = { keys[it.value]?.multibase })

    private val time = listOf(0, 1, 2)
    private val blobs =
        mapOf(
                "bafkpublic" to
                    ActivityStreamData(
                        time = time,
                        speed = listOf(5, 6, 7),
                        altitude = listOf(100, 101, 102),
                        laps = listOf(Lap(start = 0, elapsed = 3, distance = 20, avgSpeed = 6)),
                    ),
                "bafkfollowers" to
                    ActivityStreamData(
                        time = time,
                        power = listOf(200, 210, 220),
                        laps = listOf(Lap(start = 0, elapsed = 3, avgPower = 210)),
                    ),
                "bafkself" to
                    ActivityStreamData(
                        time = time,
                        heartRate = listOf(120, 130, 140),
                        laps = listOf(Lap(start = 0, elapsed = 3, avgHeartRate = 130)),
                    ),
                "bafkold" to ActivityStreamData(time = time, heartRate = listOf(120, 130, 140), power = listOf(200, 210, 220)),
            )
            .mapValues { (_, d) -> AtJson.encodeToString(ActivityStreamData.serializer(), d).encodeToByteArray() }
    private val source = StreamSource { _, cid, _ -> nameOf(blobs, cid)?.let(blobs::get) }

    private val rkey = "3kride"
    private val activityUri = "at://$alice/${Nsid.FEED_ACTIVITY}/$rkey"

    private fun space(tier: String) = SpaceUri.of(Did(alice), Nsid.SPACE_ATHLETE, tier)

    private fun commit(did: String, collection: String, rkey: String, record: String?) = runBlocking {
        indexer.handle(
            JetstreamEvent.Commit(
                did = did,
                time = "2026-10-14T12:00:00.000000Z",
                operation = if (record == null) "delete" else "create",
                collection = collection,
                rkey = rkey,
                record = record?.let { AtJson.parseToJsonElement(it).jsonObject },
                cid = "bafy$rkey",
            ),
        )
    }

    /** Alice's [collection] record [json] at [tier]: in her repo when public, in her tier space otherwise. */
    private fun put(collection: String, tier: String, json: String, key: String = rkey) {
        if (tier == Visibility.PUBLIC) commit(alice, collection, key, json)
        else runBlocking { indexer.spaceWrite(space(tier), collection, key, "bafy$tier$key", AtJson.parseToJsonElement(json).jsonObject) }
    }

    private fun remove(collection: String, tier: String) {
        if (tier == Visibility.PUBLIC) commit(alice, collection, rkey, null)
        else runBlocking { indexer.spaceDelete(space(tier), collection, rkey) }
    }

    private fun follow(author: String, subject: String) =
        commit(
            author,
            Nsid.GRAPH_FOLLOW,
            "3kf${author.last()}${subject.last()}",
            """{"subject":"$subject","createdAt":"2026-10-01T09:00:00Z"}""",
        )

    private fun activity(tier: String = Visibility.PUBLIC, startedAt: String = "2026-10-05T00:00:00Z", key: String = rkey) =
        put(
            Nsid.FEED_ACTIVITY,
            tier,
            """{"sport":"ride","startedAt":"$startedAt","elapsedTime":3600,"distance":30000,"avgSpeed":8000,"utcOffset":0,""" +
                """"createdAt":"2026-10-05T08:00:00Z"}""",
            key,
        )

    private fun details(tier: String, fields: String, activity: String = activityUri) =
        put(Nsid.FEED_ACTIVITY_DETAILS, tier, """{"activity":"$activity",$fields"createdAt":"2026-10-05T08:00:00Z"}""")

    private fun streams(tier: String, blob: String, channels: List<String>) =
        put(
            Nsid.FEED_ACTIVITY_STREAMS,
            tier,
            """{"activity":"$activityUri","channels":[${channels.joinToString(",") { "\"$it\"" }}],""" +
                """"data":{"${'$'}type":"blob","ref":{"${'$'}link":"${blobs[blob]?.let(::blobCid) ?: blob}"},""" +
                """"mimeType":"application/json","size":100},"createdAt":"2026-10-05T08:00:00Z"}""",
        )

    /** A Public ride with Power at Followers and Heart rate and Start time at Only me. */
    private fun splitRide() {
        activity()
        details(Visibility.FOLLOWERS, """"avgPower":210,"maxPower":400,""")
        details(Visibility.SELF, """"avgHeartRate":130,"maxHeartRate":170,"startedAt":"2026-10-05T06:12:00Z",""")
        streams(Visibility.PUBLIC, "bafkpublic", listOf(StreamChannel.SPEED, StreamChannel.ALTITUDE, StreamChannel.LAPS))
        streams(Visibility.FOLLOWERS, "bafkfollowers", listOf(StreamChannel.POWER, StreamChannel.LAPS))
        streams(Visibility.SELF, "bafkself", listOf(StreamChannel.HEART_RATE, StreamChannel.LAPS))
    }

    private suspend fun HttpClient.raw(nsid: String, viewer: String?, query: String): HttpResponse =
        get("/xrpc/$nsid$query") {
            viewer?.let { header(HttpHeaders.Authorization, "Bearer ${keys.getValue(it).serviceJwt(it, service, nsid)}") }
        }

    private suspend fun <P, O> HttpClient.query(method: XrpcQuery<P, O>, viewer: String?, query: String): O {
        val response = raw(method.nsid, viewer, query)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return AtJson.decodeFromString(method.output, response.bodyAsText())
    }

    private suspend fun HttpClient.view(viewer: String?) =
        query(GetActivity.method, viewer, "?uri=${activityUri.encodeURLParameter()}").activity

    private suspend fun HttpClient.streamsFor(viewer: String?) =
        query(GetActivityStreams.method, viewer, "?uri=${activityUri.encodeURLParameter()}")

    private fun ApplicationTestBuilder.start() {
        application { appView(config, db, verifier, streamSource = source) }
        // Bob is a mutual, Carol a follower, Dave a stranger.
        follow(alice, bob)
        follow(bob, alice)
        follow(carol, alice)
    }

    @Test
    fun eachViewerGetsTheDetailsOfTheTiersTheyAreAdmittedTo() = testApplication {
        start()
        splitRide()

        val own = client.view(alice).effectiveRecord()
        assertEquals(210, own.avgPower)
        assertEquals(130, own.avgHeartRate)
        assertEquals(Instant.parse("2026-10-05T06:12:00Z"), own.startedAt)
        assertEquals(listOf(Visibility.FOLLOWERS, Visibility.SELF), client.view(alice).details?.map { it.visibility })

        for (viewer in listOf(bob, carol)) {
            val record = client.view(viewer).effectiveRecord()
            assertEquals(210, record.avgPower, viewer)
            assertNull(record.avgHeartRate, viewer)
            assertEquals(Instant.parse("2026-10-05T00:00:00Z"), record.startedAt, viewer)
        }
        for (viewer in listOf(dave, null)) {
            val view = client.view(viewer)
            assertNull(view.details, viewer)
            assertNull(view.effectiveRecord().avgPower, viewer)
            assertEquals(8000L, view.effectiveRecord().avgSpeed, viewer)
        }
    }

    @Test
    fun aWorkoutsSetSummariesGoOnlyToTheirTierAndWithinTheirLimits() = testApplication {
        start()
        activity()
        val many = List(ActivityDetailsRecord.MAX_SET_PREVIEW + 5) { """{"category":"squat","reps":10}""" }.joinToString(",")
        details(Visibility.FOLLOWERS, """"setPreview":[$many],"setCount":600,"setVolume":-1,""")
        val follower = client.view(carol).effectiveRecord()
        assertEquals(ActivityDetailsRecord.MAX_SET_PREVIEW, follower.setPreview?.size)
        assertEquals(600, follower.setCount)
        assertNull(follower.setVolume, "a volume that can't be is dropped")
        for (viewer in listOf(dave, null)) {
            val record = client.view(viewer).effectiveRecord()
            assertNull(record.setPreview, viewer)
            assertNull(record.setCount, viewer)
        }

        // A block hides the workout, sets and all.
        runBlocking {
            val interactions = SpaceUri.of(Did(alice), Nsid.SPACE_ATHLETE, AthleteSpace.INTERACTIONS)
            val block = AtJson.parseToJsonElement("""{"subject":"$carol","createdAt":"2026-10-05T09:00:00Z"}""").jsonObject
            indexer.spaceWrite(interactions, Nsid.GRAPH_BLOCK, carol, "bafyblock", block)
        }
        val blocked = client.raw(GetActivity.method.nsid, carol, "?uri=${activityUri.encodeURLParameter()}")
        assertEquals(HttpStatusCode.BadRequest, blocked.status)
    }

    /** A manual entry's figures, typed again at narrower tiers (record/manual-entry). */
    @Test
    fun typedFiguresGoOnlyToTheirTierAfterAnEdit() = testApplication {
        start()
        activity()
        details(Visibility.FOLLOWERS, """"avgHeartRate":142,"calories":380,""")
        details(Visibility.SELF, """"avgPower":210,"startedAt":"2026-10-05T06:12:00Z",""")
        // The athlete corrects them: each place is rewritten.
        details(Visibility.FOLLOWERS, """"avgHeartRate":150,"calories":400,""")
        details(Visibility.SELF, """"avgPower":220,"startedAt":"2026-10-05T07:10:00Z",""")
        activity()
        fun ActivityRecord.typed() = "$avgHeartRate $calories $avgPower $startedAt"
        assertEquals("150 400 220 2026-10-05T07:10:00Z", client.view(alice).effectiveRecord().typed())
        assertEquals("150 400 null 2026-10-05T00:00:00Z", client.view(carol).effectiveRecord().typed())
        for (viewer in listOf(dave, null)) {
            assertEquals("null null null 2026-10-05T00:00:00Z", client.view(viewer).effectiveRecord().typed(), viewer)
            val raw = client.raw(GetActivity.method.nsid, viewer, "?uri=${activityUri.encodeURLParameter()}").bodyAsText()
            listOf("150", "400", "220", "07:10").forEach { assertFalse(it in raw, "$it reached $viewer") }
        }

        runBlocking {
            val interactions = SpaceUri.of(Did(alice), Nsid.SPACE_ATHLETE, AthleteSpace.INTERACTIONS)
            val block = AtJson.parseToJsonElement("""{"subject":"$carol","createdAt":"2026-10-05T09:00:00Z"}""").jsonObject
            indexer.spaceWrite(interactions, Nsid.GRAPH_BLOCK, carol, "bafyblock", block)
        }
        assertEquals(
            HttpStatusCode.BadRequest,
            client.raw(GetActivity.method.nsid, carol, "?uri=${activityUri.encodeURLParameter()}").status,
        )
    }

    @Test
    fun feedsCarryDetailsToo() = testApplication {
        start()
        splitRide()
        val page = client.query(GetAuthorActivities.method, carol, "?actor=$alice").activities
        assertEquals(listOf(Visibility.FOLLOWERS), page.single().details?.map { it.visibility })
    }

    @Test
    fun detailsInTheRepoAreIgnored() = testApplication {
        start()
        activity()
        details(Visibility.PUBLIC, """"avgHeartRate":130,""")
        assertNull(client.view(alice).details)
        assertEquals(0L, runBlocking { db.tx { ActivityDetails.selectAll().count() } })
    }

    @Test
    fun detailsOfAnActivityTheViewerCannotSeeAreNotServed() = testApplication {
        start()
        // A Mutuals activity with Only-me details; Carol (a follower) is admitted to followers rows, not to this activity.
        activity(Visibility.MUTUALS)
        details(Visibility.FOLLOWERS, """"avgPower":210,""")
        assertEquals(
            HttpStatusCode.BadRequest,
            client.raw(GetActivity.method.nsid, carol, "?uri=${activityUri.encodeURLParameter()}").status,
        )
        val page = client.query(GetAuthorActivities.method, carol, "?actor=$alice").activities
        assertEquals(emptyList(), page)
    }

    @Test
    fun detailsOutsideTheirActivitysRkeyAreDropped() = testApplication {
        start()
        activity()
        details(Visibility.SELF, """"avgHeartRate":130,""", activity = "at://$alice/${Nsid.FEED_ACTIVITY}/3kother")
        details(Visibility.FOLLOWERS, """"avgHeartRate":130,""", activity = "at://$bob/${Nsid.FEED_ACTIVITY}/$rkey")
        assertNull(client.view(alice).details)
    }

    @Test
    fun deletedDetailsGoOnlyFromTheirOwnTier() = testApplication {
        start()
        splitRide()
        remove(Nsid.FEED_ACTIVITY_DETAILS, Visibility.SELF)
        assertEquals(listOf(Visibility.FOLLOWERS), client.view(alice).details?.map { it.visibility })
        runBlocking { indexer.dropSpace(space(Visibility.FOLLOWERS)) }
        assertNull(client.view(alice).details)
    }

    @Test
    fun streamsMergeTheTiersEachViewerIsAdmittedTo() = testApplication {
        start()
        splitRide()

        val own = client.streamsFor(alice)
        assertEquals(listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.SELF), own.parts?.map { it.visibility })
        assertEquals(Visibility.PUBLIC, own.visibility)
        assertEquals(listOf(120, 130, 140), own.data.heartRate)
        assertEquals(listOf(200, 210, 220), own.data.power)
        assertEquals(listOf(5, 6, 7), own.data.speed)
        assertEquals(Lap(start = 0, elapsed = 3, distance = 20, avgSpeed = 6, avgPower = 210, avgHeartRate = 130), own.data.laps?.single())

        val follower = client.streamsFor(carol)
        assertEquals(listOf(Visibility.PUBLIC, Visibility.FOLLOWERS), follower.parts?.map { it.visibility })
        assertEquals(listOf(200, 210, 220), follower.data.power)
        assertNull(follower.data.heartRate)
        assertNull(follower.data.laps?.single()?.avgHeartRate)
        assertEquals(210, follower.data.laps?.single()?.avgPower)

        for (viewer in listOf(dave, null)) {
            val stranger = client.streamsFor(viewer)
            assertEquals(listOf(Visibility.PUBLIC), stranger.parts?.map { it.visibility })
            assertNull(stranger.data.power)
            assertNull(stranger.data.heartRate)
            assertEquals(listOf(StreamChannel.ALTITUDE, StreamChannel.SPEED, StreamChannel.LAPS), stranger.channels)
        }
    }

    @Test
    fun onlyNarrowTiersMeansTheWidestAdmittedIsTheVisibility() = testApplication {
        start()
        activity()
        streams(Visibility.FOLLOWERS, "bafkfollowers", listOf(StreamChannel.POWER, StreamChannel.LAPS))
        streams(Visibility.SELF, "bafkself", listOf(StreamChannel.HEART_RATE, StreamChannel.LAPS))
        assertEquals(Visibility.FOLLOWERS, client.streamsFor(alice).visibility)
        assertEquals(
            HttpStatusCode.BadRequest,
            client.raw(GetActivityStreams.method.nsid, dave, "?uri=${activityUri.encodeURLParameter()}").status,
        )
    }

    @Test
    fun twoTiersStreamsCoexistAndAreDeletedIndependently() = testApplication {
        start()
        splitRide()
        assertEquals(3L, runBlocking { db.tx { ActivityStreams.selectAll().count() } })
        remove(Nsid.FEED_ACTIVITY_STREAMS, Visibility.FOLLOWERS)
        assertEquals(listOf(Visibility.PUBLIC, Visibility.SELF), client.streamsFor(alice).parts?.map { it.visibility })
        remove(Nsid.FEED_ACTIVITY_STREAMS, Visibility.PUBLIC)
        assertEquals(listOf(Visibility.SELF), client.streamsFor(alice).parts?.map { it.visibility })
        assertNull(client.streamsFor(alice).data.speed)
    }

    @Test
    fun anOldSingleRecordActivityIsServedAsBefore() = testApplication {
        start()
        activity()
        streams(Visibility.SELF, "bafkold", listOf(StreamChannel.HEART_RATE, StreamChannel.POWER))
        assertEquals(8000L, client.view(dave).record.avgSpeed)
        val own = client.streamsFor(alice)
        assertEquals(Visibility.SELF, own.visibility)
        assertEquals(listOf(Visibility.SELF), own.parts?.map { it.visibility })
        assertEquals(listOf(120, 130, 140), own.data.heartRate)
        assertEquals(
            HttpStatusCode.BadRequest,
            client.raw(GetActivityStreams.method.nsid, bob, "?uri=${activityUri.encodeURLParameter()}").status,
        )
    }

    @Test
    fun dateFiltersSeeOnlyTheRecordsStart() = testApplication {
        start()
        splitRide()
        suspend fun byStart(since: String, until: String) =
            client.query(GetAuthorActivitiesByStart.method, alice, "?actor=$alice&since=$since&until=$until").activities.map { it.uri.rkey }
        suspend fun filtered(since: String, until: String) =
            client.query(GetAuthorActivities.method, alice, "?actor=$alice&since=$since&until=$until").activities.map { it.uri.rkey }

        // The exact start (06:12) is only in the self details: a range around it, inside the day, doesn't match.
        assertEquals(emptyList(), byStart("2026-10-05T06:00:00Z", "2026-10-05T07:00:00Z"))
        assertEquals(emptyList(), filtered("2026-10-05T06:00:00Z", "2026-10-05T07:00:00Z"))
        // The day matches by its date.
        assertEquals(listOf(rkey), byStart("2026-10-05T00:00:00Z", "2026-10-06T00:00:00Z"))
        assertEquals(listOf(rkey), filtered("2026-10-05T00:00:00Z", "2026-10-06T00:00:00Z"))
    }

    /** A Public ride whose record has [fields] too. */
    private fun rideWith(fields: String) =
        put(
            Nsid.FEED_ACTIVITY,
            Visibility.PUBLIC,
            """{"sport":"ride","startedAt":"2026-10-05T00:00:00Z","elapsedTime":3600,$fields"createdAt":"2026-10-05T08:00:00Z"}""",
        )

    @Test
    fun aTypedFiguresMarkGoesOnlyToThoseServedTheFigure() = testApplication {
        start()
        // A hostile record names a heart rate it doesn't hold: that would tell everyone one was typed.
        rideWith(""""distance":30000,"recordedDistance":29000,"typedFigures":["distance","avgHeartRate"],""")
        details(Visibility.FOLLOWERS, """"calories":600,"typedFigures":["calories"],""")
        details(Visibility.SELF, """"avgHeartRate":142,"typedFigures":["avgHeartRate","distance"],""")

        for (viewer in listOf(dave, null)) {
            val record = client.view(viewer).effectiveRecord()
            assertEquals(listOf("distance"), record.typedFigures, viewer)
            assertEquals(29_000, record.recordedDistance, viewer)
        }
        assertEquals(setOf("distance", "calories"), client.view(carol).effectiveRecord().typedFigures?.toSet())
        assertEquals(setOf("distance", "avgHeartRate", "calories"), client.view(alice).effectiveRecord().typedFigures?.toSet())
    }

    @Test
    fun hostileMarksAreHeldToTheLexiconsLimits() = testApplication {
        start()
        val names = (0..40).joinToString(",") { "\"later$it\"" }
        rideWith(""""distance":30000,"recordedDistance":-5,"typedFigures":["later1","${"x".repeat(200)}",$names],""")
        val record = client.view(dave).effectiveRecord()
        assertEquals(32, record.typedFigures?.size)
        assertEquals(32, record.typedFigures?.toSet()?.size, "each once")
        assertEquals(true, record.typedFigures?.all { it.length <= 64 })
        assertNull(record.recordedDistance)
    }

    @Test
    fun aCorrectedPoolSaysWhatWasRecordedAndHostileOnesNothing() = testApplication {
        start()
        rideWith(""""poolLength":2286,"recordedPoolLength":2500,"lengthCount":40,"typedFigures":["lengths"],""")
        for (viewer in listOf(alice, carol, dave, null)) {
            val record = client.view(viewer).effectiveRecord()
            assertEquals(2_500, record.recordedPoolLength, viewer)
            assertEquals(listOf("lengths"), record.typedFigures, viewer)
        }
        rideWith(""""poolLength":2286,"recordedPoolLength":-1,"typedFigures":["lengths"],""")
        val record = client.view(dave).effectiveRecord()
        assertNull(record.recordedPoolLength)
        assertNull(record.typedFigures, "it holds no lengths to have been corrected")
    }

    @Test
    fun aCompletedDiveSaysWhatWasRecordedToWhoeverSeesIt() = testApplication {
        start()
        rideWith(
            """"dive":{"maxDepth":3020,"diveNumber":212,"visibility":2500,"gases":[{"oxygen":32,"helium":0}],""" +
                """"typedFigures":["diveNumber","visibility","gases"],"recorded":{"diveNumber":14,"gases":[{"oxygen":21,"helium":0}]},""" +
                """"tanks":[{"volume":12000,"typedFigures":["volume"],"recorded":{"volume":11100}}]},""",
        )
        for (viewer in listOf(alice, carol, dave, null)) {
            val dive = client.view(viewer).effectiveRecord().dive
            assertEquals(listOf("diveNumber", "visibility", "gases"), dive?.typedFigures, viewer)
            assertEquals(listOf<Any?>(14, 21), listOf(dive?.recorded?.diveNumber, dive?.recorded?.gases?.single()?.oxygen), viewer)
            assertEquals(11_100, dive?.tanks?.single()?.recorded?.volume, viewer)
        }
    }

    @Test
    fun aHostileDivesMarksAreHeldToTheLexiconsLimits() = testApplication {
        start()
        val names = (0..40).joinToString(",") { "\"later$it\"" }
        val gases = (0..40).joinToString(",") { """{"oxygen":900,"helium":-3}""" }
        rideWith(
            """"dive":{"typedFigures":["later1","${"x".repeat(200)}",$names],"recorded":{"gases":[$gases]},""" +
                """"tanks":[{"typedFigures":["${"x".repeat(200)}",$names],"recorded":{"gas":{"oxygen":900,"helium":-3}}}]},""",
        )
        val dive = client.view(dave).effectiveRecord().dive
        val tank = dive?.tanks?.single()
        for (marks in listOf(dive?.typedFigures, tank?.typedFigures)) {
            assertEquals(32, marks?.size)
            assertEquals(true, marks?.all { it.length <= 64 })
        }
        assertEquals(ActivityDive.MAX_GASES, dive?.recorded?.gases?.size)
        for (gas in listOf(dive?.recorded?.gases?.first(), tank?.recorded?.gas)) assertEquals(100 to 0, gas?.let { it.oxygen to it.helium })
    }
}
