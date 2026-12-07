package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.SegmentCandidateViews
import io.github.solcott.activitytracker.appview.db.SegmentCandidateCells
import io.github.solcott.activitytracker.appview.db.SegmentCandidateRows
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.appview.segments.SegmentMatcher
import io.github.solcott.activitytracker.atproto.xrpc.XrpcBytes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CheckSegment
import io.github.solcott.activitytracker.lexicon.app.CheckSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.FinishSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.GetActivitySegments
import io.github.solcott.activitytracker.lexicon.app.GetRiddenSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.PutSegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidate
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidates
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailSurface
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.location.SegmentCells
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.sql.Connection
import java.sql.Statement
import javax.sql.DataSource
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** Candidate segments staged by the importer (segments/segment-candidates), and their riders counted from segment tracks. */
class SegmentCandidatesTest : SegmentTestBase() {
    private val withImporter = config.copy(segmentImporter = Did(importer))

    private fun ApplicationTestBuilder.start(config: AppViewConfig = withImporter) = application {
        appView(config, db, verifier, segmentJobs = indexer.segmentJobs)
    }

    private fun stagedIds(): List<String> = runBlocking {
        db.tx { SegmentCandidateRows.selectAll().map { it[SegmentCandidateRows.id] }.sorted() }
    }

    /** [did]'s ride [rkey] along [pieces], with matching on. */
    private fun rode(
        did: String,
        rkey: String,
        pieces: List<List<Pair<Double, Double>>> = listOf(alongStraight),
        tier: String = Visibility.PUBLIC,
    ) {
        matching(true, did)
        activity(rkey, tier = tier, sport = "ride", did = did)
        track(rkey, pieces, did = did)
    }

    private suspend fun HttpClient.call(nsid: String, body: String, caller: String?): HttpResponse =
        post("/xrpc/$nsid") {
            caller?.let { header(HttpHeaders.Authorization, "Bearer ${keys.getValue(it).serviceJwt(it, service, nsid)}") }
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    private suspend fun HttpClient.put(input: PutSegmentCandidates.Input, caller: String? = importer) =
        call(Nsid.IMPORTER_PUT_SEGMENT_CANDIDATES, AtJson.encodeToString(PutSegmentCandidates.Input.serializer(), input), caller)

    private suspend fun HttpClient.finish(region: String, revision: String, caller: String? = importer) =
        call(
            Nsid.IMPORTER_FINISH_SEGMENT_CANDIDATES,
            AtJson.encodeToString(FinishSegmentCandidates.Input.serializer(), FinishSegmentCandidates.Input(region, revision = revision)),
            caller,
        )

    private suspend fun HttpClient.check(ids: List<String>, region: String = "us-vermont", caller: String? = importer) =
        call(
            Nsid.IMPORTER_CHECK_SEGMENT_CANDIDATES,
            AtJson.encodeToString(CheckSegmentCandidates.Input.serializer(), CheckSegmentCandidates.Input(region, ids = ids)),
            caller,
        )

    private suspend fun HttpClient.checked(ids: List<String>): Map<String, List<String>> {
        val response = check(ids)
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        return AtJson.decodeFromString(CheckSegmentCandidates.Output.serializer(), response.bodyAsText()).candidates.associate { candidate
            ->
            candidate.id to candidate.duplicates.map { it.value }
        }
    }

    private suspend fun HttpResponse.error(status: HttpStatusCode): String {
        val body = bodyAsText()
        assertEquals(status, this.status, body)
        return AtJson.parseToJsonElement(body).jsonObject.getValue("error").jsonPrimitive.content
    }

    @Test
    fun aBatchWithOneBadLineStoresTheRest() {
        val good = (1..499).map { candidate("c-$it") }
        val short = candidate("c-short", path = listOf(0.0 to 0.0, 0.0 to 120.0))
        assertEquals(listOf("c-short"), stage(*(good + short).toTypedArray()))
        assertEquals(499, stagedIds().size)
        assertNull(ridden("c-short"))

        val rejected =
            stage(
                candidate("Bad Id"),
                candidate("c-unnamed", name = "  "),
                candidate("c-sport", sport = "swim"),
                candidate("c-malformed", line = "not a line"),
                candidate("c-long", line = "_".repeat(100_001)),
                candidate("c-source").copy(source = "o".repeat(65)),
            )
        assertEquals(listOf("Bad Id", "c-unnamed", "c-sport", "c-malformed", "c-long", "c-source"), rejected)
    }

    @Test
    fun aBatchTakesAsManyRoundTripsWhateverItsSize() {
        // Staging once took several round trips per candidate, so a slow database made a 500-candidate batch outlast the importer.
        var statements = 0
        val counted = Database.connect(executionsCounted(dataSource) { statements++ })
        fun staged(vararg candidates: SegmentCandidate): Int {
            statements = 0
            runBlocking {
                val input = PutSegmentCandidates.Input("us-vermont", revision = "r1", candidates = candidates.toList())
                assertEquals(
                    emptyList(),
                    SegmentCandidateViews(counted, Did(importer), indexer.segmentJobs).put(Did(importer), input).rejected,
                )
            }
            return statements
        }
        val few = staged(*(1..5).map { candidate("c-few-$it") }.toTypedArray())
        val many = staged(*(1..SegmentCandidates.MAX_BATCH).map { candidate("c-many-$it") }.toTypedArray())
        assertEquals(few, many, "new candidates")
        assertEquals(SegmentCandidates.MAX_BATCH + 5, jobs().size)
        val unchanged = staged(*(1..SegmentCandidates.MAX_BATCH).map { candidate("c-many-$it") }.toTypedArray())
        assertTrue(unchanged <= many, "unchanged candidates: $unchanged")
    }

    @Test
    fun reStagingUnchangedKeepsRidersAndRidden() {
        rode(alice, "3ka")
        rode(bob, "3kb")
        rode(carol, "3kc")
        stage(candidate("c-1"))
        match()
        assertEquals(setOf(alice, bob, carol), riders("c-1"))
        assertEquals(true, ridden("c-1"))

        assertEquals(emptyList(), stage(candidate("c-1", name = "Renamed"), revision = "r2"))
        assertEquals(emptyList(), jobs(), "nothing to count again")
        assertEquals(setOf(alice, bob, carol), riders("c-1"))
        assertEquals(true, ridden("c-1"))
        val row = runBlocking { db.tx { SegmentCandidateRows.selectAll().single() } }
        assertEquals("Renamed" to "r2", row[SegmentCandidateRows.name] to row[SegmentCandidateRows.revision])
    }

    @Test
    fun reStagingChangedClearsRidersAndCountsAgain() {
        rode(alice, "3ka")
        rode(bob, "3kb")
        rode(carol, "3kc")
        stage(candidate("c-1"))
        match()
        assertEquals(true, ridden("c-1"))
        // A shorter line, still inside everyone's ride.
        stage(candidate("c-1", path = listOf(0.0 to 0.0, 0.0 to 600.0)), revision = "r2")
        assertEquals(false, ridden("c-1"))
        assertEquals(emptySet(), riders("c-1"))
        assertEquals(listOf(SegmentJobs.CANDIDATE to "c-1"), jobs())
        match()
        assertEquals(setOf(alice, bob, carol), riders("c-1"))
        assertEquals(true, ridden("c-1"))

        // Another sport group: nobody's ride counts.
        stage(candidate("c-1", path = listOf(0.0 to 0.0, 0.0 to 600.0), sport = "run"), revision = "r3")
        match()
        assertEquals(emptySet(), riders("c-1"))
        assertEquals(false, ridden("c-1"))

        // Moved 9 km east: its cells go with it, and nobody rode there.
        val far = listOf(9000.0 to 0.0, 9000.0 to 1000.0)
        stage(candidate("c-1", path = far), revision = "r4")
        val cells = runBlocking { db.tx { SegmentCandidateCells.selectAll().map { it[SegmentCandidateCells.cell] }.toSet() } }
        assertEquals(SegmentCells.cellsOf(far.map { (e, n) -> at(e, n) }), cells)
        match()
        assertEquals(emptySet(), riders("c-1"))
    }

    @Test
    fun finishingARunRemovesTheRegionsCandidatesItDidntStage() = testApplication {
        start()
        rode(alice, "3ka")
        stage(candidate("c-kept"), candidate("c-gone", path = listOf(0.0 to 0.0, 0.0 to 900.0)))
        stage(candidate("c-other"), region = "us-maine")
        match()
        assertEquals(setOf(alice), riders("c-gone"))

        // The next run no longer stages the trail that left OSM.
        stage(candidate("c-kept"), revision = "r2")
        val response = client.finish("us-vermont", "r2")
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        assertEquals(1, AtJson.decodeFromString(FinishSegmentCandidates.Output.serializer(), response.bodyAsText()).removed)
        assertEquals(listOf("c-kept", "c-other"), stagedIds())
        assertEquals(emptySet(), riders("c-gone"))
        assertEquals(setOf(alice), riders("c-kept"))
        assertEquals(setOf(alice), riders("c-other"), "another region is untouched")
        val cells = runBlocking { db.tx { SegmentCandidateCells.selectAll().map { it[SegmentCandidateCells.candidateId] }.toSet() } }
        assertEquals(setOf("c-kept", "c-other"), cells)
    }

    @Test
    fun onlyTheImporterMayCall() = testApplication {
        start()
        val input = PutSegmentCandidates.Input("us-vermont", revision = "r1", candidates = listOf(candidate("c-1")))
        val accepted = client.put(input)
        assertEquals(HttpStatusCode.OK, accepted.status, accepted.bodyAsText())
        assertEquals(emptyList(), AtJson.decodeFromString(PutSegmentCandidates.Output.serializer(), accepted.bodyAsText()).rejected)

        assertEquals("NotImporter", client.put(input, caller = alice).error(HttpStatusCode.Forbidden))
        assertEquals("NotImporter", client.finish("us-vermont", "r2", caller = alice).error(HttpStatusCode.Forbidden))
        assertEquals(
            "NotImporter",
            client.xrpc(GetRiddenSegmentCandidates.method, mapOf("region" to "us-vermont"), alice).error(HttpStatusCode.Forbidden),
        )
        assertEquals("AuthenticationRequired", client.put(input, caller = null).error(HttpStatusCode.Unauthorized))
        assertEquals(listOf("c-1"), stagedIds())
    }

    @Test
    fun withNoImporterConfiguredEveryoneIsRefused() = testApplication {
        start(config)
        val input = PutSegmentCandidates.Input("us-vermont", revision = "r1", candidates = listOf(candidate("c-1")))
        assertEquals("NotImporter", client.put(input).error(HttpStatusCode.Forbidden))
        assertEquals("NotImporter", client.finish("us-vermont", "r1").error(HttpStatusCode.Forbidden))
        assertEquals(
            "NotImporter",
            client.xrpc(GetRiddenSegmentCandidates.method, mapOf("region" to "us-vermont"), importer).error(HttpStatusCode.Forbidden),
        )
        assertEquals("NotImporter", client.check(listOf("c-1")).error(HttpStatusCode.Forbidden))
        assertEquals(emptyList(), stagedIds())
    }

    @Test
    fun checkingListsEachStagedCandidatesLiveDuplicates() = testApplication {
        start()
        stage(candidate("c-covered"), candidate("c-new", path = listOf(5000.0 to 0.0, 5000.0 to 1000.0)))
        stage(candidate("c-elsewhere"), region = "us-maine")
        segment("3ks", sport = "ride", did = alice)

        assertEquals(
            mapOf("c-covered" to listOf(segmentUri("3ks")), "c-new" to emptyList()),
            client.checked(listOf("c-covered", "c-new", "c-gone", "c-elsewhere")),
            "an id not staged in the region is left out",
        )

        // A duplicate that's deleted no longer counts, so the candidate can be published.
        commit(alice, Nsid.FEED_SEGMENT, "3ks", null)
        assertEquals(mapOf("c-covered" to emptyList<String>()), client.checked(listOf("c-covered")))
        assertEquals(listOf("c-covered", "c-elsewhere", "c-new").sorted(), stagedIds(), "checking writes nothing")
    }

    @Test
    fun checkingGivesEachCandidateAsStaged() = testApplication {
        start()
        val staged = candidate("c-1", name = "Hogback Trail")
        stage(staged)
        val response = client.check(listOf("c-1"))
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        val checked = AtJson.decodeFromString(CheckSegmentCandidates.Output.serializer(), response.bodyAsText()).candidates.single()
        assertEquals(staged, checked.candidate, "what the importer publishes, rather than its own copy")
    }

    @Test
    fun checkingIsTheImportersAndBounded() = testApplication {
        start()
        stage(candidate("c-1"))
        assertEquals("NotImporter", client.check(listOf("c-1"), caller = alice).error(HttpStatusCode.Forbidden))
        assertEquals("InvalidRequest", client.check((1..501).map { "c-$it" }).error(HttpStatusCode.BadRequest))
        assertEquals("InvalidRequest", client.check(listOf("c-1"), region = "US Vermont").error(HttpStatusCode.BadRequest))
    }

    @Test
    fun badBatchesAreRefused() = testApplication {
        start()
        val tooMany = PutSegmentCandidates.Input("us-vermont", revision = "r1", candidates = (1..501).map { candidate("c-$it") })
        assertEquals("InvalidRequest", client.put(tooMany).error(HttpStatusCode.BadRequest))
        val badRegion = PutSegmentCandidates.Input("US Vermont", revision = "r1", candidates = listOf(candidate("c-1")))
        assertEquals("InvalidRequest", client.put(badRegion).error(HttpStatusCode.BadRequest))
        val badRevision = PutSegmentCandidates.Input("us-vermont", revision = "r".repeat(65), candidates = listOf(candidate("c-1")))
        assertEquals("InvalidRequest", client.put(badRevision).error(HttpStatusCode.BadRequest))
        assertEquals(emptyList(), stagedIds())
    }

    @Test
    fun theListingHoldsRiddenCandidatesOnlyWithNoCountsAthletesOrDates() = testApplication {
        start()
        rode(alice, "3ka")
        rode(bob, "3kb")
        rode(carol, "3kc")
        stage(candidate("c-b", name = "Second"), candidate("c-a", name = "First"))
        // Nobody rode this one.
        stage(candidate("c-far", path = listOf(9000.0 to 0.0, 9000.0 to 1000.0)))
        stage(candidate("c-maine"), region = "us-maine")
        match()

        val response = client.xrpc(GetRiddenSegmentCandidates.method, mapOf("region" to "us-vermont"), importer)
        val body = response.bodyAsText()
        assertEquals(HttpStatusCode.OK, response.status, body)
        val json = AtJson.parseToJsonElement(body).jsonObject
        assertEquals(setOf("candidates"), json.keys)
        val listed = json.getValue("candidates").jsonArray.map { it.jsonObject }
        assertEquals(listOf("c-a", "c-b"), listed.map { it.getValue("id").jsonPrimitive.content })
        for (item in listed) assertEquals(setOf("id", "sport", "name", "line", "source", "license"), item.keys)
        assertEquals(
            candidate("c-a", name = "First"),
            AtJson.decodeFromString(GetRiddenSegmentCandidates.Output.serializer(), body).candidates.first(),
        )

        val first = client.xrpcOk(GetRiddenSegmentCandidates.method, mapOf("region" to "us-vermont", "limit" to "1"), importer)
        assertEquals(listOf("c-a"), first.candidates.map { it.id })
        val second =
            client.xrpcOk(
                GetRiddenSegmentCandidates.method,
                mapOf("region" to "us-vermont", "limit" to "1", "cursor" to first.cursor!!),
                importer,
            )
        assertEquals(listOf("c-b"), second.candidates.map { it.id })
        val last =
            client.xrpcOk(
                GetRiddenSegmentCandidates.method,
                mapOf("region" to "us-vermont", "limit" to "1", "cursor" to second.cursor!!),
                importer,
            )
        assertEquals(emptyList(), last.candidates)
        assertNull(last.cursor)
    }

    @Test
    fun aOneWayCandidateIsCheckedBackOneWay() = testApplication {
        start()
        val oneWay = candidate("c-1", name = "Clarks").copy(oneWay = true)
        val twoWay = candidate("c-2", path = listOf(0.0 to 0.0, 0.0 to 700.0))
        assertEquals(emptyList(), stage(oneWay, twoWay))
        val response = client.check(listOf("c-1", "c-2"))
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        val checked = AtJson.decodeFromString(CheckSegmentCandidates.Output.serializer(), response.bodyAsText()).candidates
        assertEquals(true, checked.single { it.id == "c-1" }.candidate?.oneWay)
        assertNull(checked.single { it.id == "c-2" }.candidate?.oneWay, "one that doesn't say isn't one-way")
    }

    @Test
    fun aCandidatesClimbIsCheckedBackAndAnUnknownOneIsNone() = testApplication {
        start()
        val downhill = candidate("c-1", name = "Rush").copy(oneWay = true, climb = "downhill")
        val unknown = candidate("c-2", path = listOf(0.0 to 0.0, 0.0 to 700.0)).copy(climb = "sideways")
        val none = candidate("c-3", path = listOf(0.0 to 2000.0, 0.0 to 2700.0))
        assertEquals(emptyList(), stage(downhill, unknown, none))
        val response = client.check(listOf("c-1", "c-2", "c-3"))
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        val checked = AtJson.decodeFromString(CheckSegmentCandidates.Output.serializer(), response.bodyAsText()).candidates
        assertEquals("downhill", checked.single { it.id == "c-1" }.candidate?.climb)
        assertNull(checked.single { it.id == "c-2" }.candidate?.climb, "an unknown value is stored as none")
        assertNull(checked.single { it.id == "c-3" }.candidate?.climb)
    }

    @Test
    fun aCandidatesTrailAttributesAreCheckedBackCleanedAndReplacedOnRestage() = testApplication {
        start()
        val hogback =
            candidate("c-1", name = "Hogback Trail")
                .copy(
                    trail =
                        TrailAttributes(surfaces = listOf(TrailSurface("gravel", percent = 100)), mtbScale = 1, website = "javascript:x"),
                )
        val plain = candidate("c-2", path = listOf(0.0 to 2000.0, 0.0 to 2700.0))
        assertEquals(emptyList(), stage(hogback, plain))
        suspend fun trails(): Map<String, TrailAttributes?> {
            val response = client.check(listOf("c-1", "c-2"))
            assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
            return AtJson.decodeFromString(CheckSegmentCandidates.Output.serializer(), response.bodyAsText()).candidates.associate {
                it.id to it.candidate?.trail
            }
        }
        val first = trails()
        assertEquals(
            TrailAttributes(surfaces = listOf(TrailSurface("gravel", percent = 100)), mtbScale = 1),
            first["c-1"],
            "the website dropped",
        )
        assertNull(first["c-2"], "staged without attributes")
        assertEquals(emptyList(), stage(hogback.copy(trail = TrailAttributes(mtbScale = 2)), plain, revision = "r2"))
        assertEquals(TrailAttributes(mtbScale = 2), trails()["c-1"], "restaged with new attributes")
    }

    @Test
    fun anAgencyCandidateIsStagedAndListedWithItsAttribution() = testApplication {
        start()
        rode(alice, "3ka")
        rode(bob, "3kb")
        rode(carol, "3kc")
        val agency = candidate("c-a").copy(source = SegmentSource.AGENCY, license = "CC0-1.0", attribution = " USDA Forest Service ")
        val blank = candidate("c-b", path = listOf(0.0 to 0.0, 0.0 to 700.0)).copy(attribution = "  ")
        assertEquals(emptyList(), stage(agency, blank))
        match()

        val listed = client.xrpcOk(GetRiddenSegmentCandidates.method, mapOf("region" to "us-vermont"), importer).candidates
        assertEquals(listOf("c-a", "c-b"), listed.map { it.id })
        assertEquals(agency.copy(attribution = "USDA Forest Service"), listed[0])
        assertNull(listed[1].attribution, "blank is kept as none")
    }

    @Test
    fun anOverLongAttributionIsRejected() {
        val long = candidate("c-long").copy(source = SegmentSource.AGENCY, license = "CC0-1.0", attribution = "a".repeat(150))
        val emoji = candidate("c-emoji", path = listOf(0.0 to 0.0, 0.0 to 700.0)).copy(attribution = "🌲".repeat(100))
        // 100 graphemes, but 1100 characters: over the column and the lexicon's maxLength.
        val marks =
            candidate("c-marks", path = listOf(0.0 to 0.0, 0.0 to 900.0)).copy(attribution = ("e" + "\u0301".repeat(10)).repeat(100))
        assertEquals(listOf("c-long", "c-marks"), stage(long, emoji, marks, candidate("c-ok", path = listOf(0.0 to 0.0, 0.0 to 800.0))))
        assertEquals(listOf("c-emoji", "c-ok"), stagedIds(), "100 graphemes fit, and the rest of the batch is stored")
    }

    @Test
    fun aPublishedCandidateLeavesTheListing() = testApplication {
        start()
        rode(alice, "3ka")
        rode(bob, "3kb")
        rode(carol, "3kc")
        stage(candidate("c-a"), candidate("c-b", path = listOf(0.0 to 0.0, 0.0 to 700.0)))
        match()
        suspend fun listed() =
            client.xrpcOk(GetRiddenSegmentCandidates.method, mapOf("region" to "us-vermont"), importer).candidates.map { it.id }
        assertEquals(listOf("c-a", "c-b"), listed())

        // An athlete's segment under the same key isn't the importer's.
        segment("c-a", sport = "ride", did = alice)
        assertEquals(listOf("c-a", "c-b"), listed())

        segment("c-a", sport = "ride", did = importer)
        assertEquals(listOf("c-b"), listed(), "published, whatever its status")
        runBlocking {
            db.tx { Segments.update({ Segments.uri eq segmentUri("c-a", importer) }) { it[Segments.status] = SegmentStatus.ARCHIVED } }
        }
        assertEquals(listOf("c-b"), listed())
    }

    @Test
    fun aWrongSportGroupDoesntCount() {
        matching(true)
        activity("3ka", sport = "run")
        track("3ka")
        stage(candidate("c-ride", sport = "ride"))
        match()
        assertEquals(emptySet(), riders("c-ride"))
    }

    @Test
    fun aPartialPassDoesntCount() {
        rode(alice, "3ka", pieces = listOf(listOf(0.0 to -100.0, 0.0 to 500.0)))
        stage(candidate("c-1"))
        match()
        assertEquals(emptySet(), riders("c-1"))
    }

    @Test
    fun tracksOfPrivateActivitiesCount() {
        rode(alice, "3ka", tier = Visibility.SELF)
        rode(bob, "3kb", tier = Visibility.FOLLOWERS)
        stage(candidate("c-1"))
        match()
        assertEquals(setOf(alice, bob), riders("c-1"))
    }

    @Test
    fun theThirdDistinctRiderMakesItRidden() {
        stage(candidate("c-1"))
        rode(alice, "3ka")
        rode(alice, "3kd")
        rode(bob, "3kb")
        match()
        assertEquals(setOf(alice, bob), riders("c-1"))
        assertEquals(false, ridden("c-1"), "alice's second ride is still one rider")

        rode(carol, "3kc")
        match()
        assertEquals(true, ridden("c-1"))
    }

    @Test
    fun theThresholdIsConfigurable() {
        val eager =
            SegmentMatcher(
                db,
                indexer.segmentJobs,
                { _, _, cid -> blobs[cid]?.let { XrpcBytes(it, "application/json") } },
                candidateRiders = 1,
            )
        stage(candidate("c-1"))
        rode(alice, "3ka")
        runBlocking { eager.runDue() }
        assertEquals(true, ridden("c-1"))
    }

    @Test
    fun ridersAreDroppedWithTheTracksAndRiddenStays() {
        rode(alice, "3ka")
        rode(bob, "3kb")
        rode(carol, "3kc")
        stage(candidate("c-1"), candidate("c-2", path = listOf(0.0 to 0.0, 0.0 to 700.0)))
        match()
        assertEquals(setOf(alice, bob, carol), riders("c-2"))

        // Turning matching off drops them as soon as the setting is indexed, before any job runs.
        matching(false, alice)
        assertEquals(setOf(bob, carol), riders("c-1"))
        assertEquals(setOf(bob, carol), riders("c-2"))
        remove(bob, Nsid.FEED_SEGMENT_TRACK, "3kb", tier = Visibility.SELF)
        assertEquals(setOf(carol), riders("c-1"))
        remove(carol, Nsid.FEED_ACTIVITY, "3kc")
        assertEquals(emptySet(), riders("c-1"), "a deleted activity's track counts no more")
        assertEquals(true to true, ridden("c-1") to ridden("c-2"), "ridden is never undone")
    }

    @Test
    fun candidatesStayOutOfSegmentFeatures() = testApplication {
        start()
        rode(alice, "3ka")
        rode(bob, "3kb")
        rode(carol, "3kc")
        stage(candidate("c-run", sport = "run"), candidate("c-ride"))
        match()
        assertEquals(true, ridden("c-ride"))

        val sw = at(-500.0, 400.0)
        val ne = at(500.0, 600.0)
        val box =
            mapOf(
                "minLat" to "${(sw.lat * 1e7).roundToInt()}",
                "minLng" to "${(sw.lng * 1e7).roundToInt()}",
                "maxLat" to "${(ne.lat * 1e7).roundToInt()}",
                "maxLng" to "${(ne.lng * 1e7).roundToInt()}",
            )
        assertEquals(emptyList(), client.xrpcOk(SearchSegments.method, box, alice).segments)
        assertEquals(emptyList(), client.xrpcOk(GetActivitySegments.method, mapOf("activity" to activityUri("3ka")), alice).efforts)
        val check =
            client.call(
                Nsid.FEED_CHECK_SEGMENT,
                AtJson.encodeToString(CheckSegment.Input.serializer(), CheckSegment.Input("ride", line = lineOf(straight))),
                alice,
            )
        assertEquals(HttpStatusCode.OK, check.status, check.bodyAsText())
        assertEquals(emptyList(), AtJson.decodeFromString(CheckSegment.Output.serializer(), check.bodyAsText()).duplicates)
        assertEquals(emptyList(), efforts())

        // A segment published over the candidate is no duplicate of it, and its own efforts alone decide its status.
        segment("3ks", sport = "ride", did = alice)
        val status = runBlocking { db.tx { Segments.selectAll().where { Segments.uri eq segmentUri("3ks") }.single()[Segments.status] } }
        assertEquals(SegmentStatus.PROPOSED, status)
        remove(bob, Nsid.FEED_SEGMENT_TRACK, "3kb", tier = Visibility.SELF)
        remove(carol, Nsid.FEED_SEGMENT_TRACK, "3kc", tier = Visibility.SELF)
        match()
        assertEquals(listOf(segmentUri("3ks")), efforts().map { it.segment })
        val after = runBlocking { db.tx { Segments.selectAll().where { Segments.uri eq segmentUri("3ks") }.single()[Segments.status] } }
        assertEquals(SegmentStatus.PROPOSED, after, "the candidate's three riders don't make it active")
        assertFalse(riders("c-ride").isEmpty())
    }
}

/** [dataSource], calling [onExecute] each time a statement is sent to the database: each `execute*` call, a batch counting once. */
private fun executionsCounted(dataSource: DataSource, onExecute: () -> Unit): DataSource {
    fun <T : Any> proxy(type: Class<T>, target: T, wrap: (Any?) -> Any?): T =
        type.cast(
            Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
                if (method.name.startsWith("execute")) onExecute()
                try {
                    wrap(method.invoke(target, *(args ?: emptyArray())))
                } catch (e: InvocationTargetException) {
                    throw e.targetException
                }
            },
        )
    fun statement(result: Any?): Any? =
        when (result) {
            is java.sql.CallableStatement -> proxy(java.sql.CallableStatement::class.java, result) { it }
            is java.sql.PreparedStatement -> proxy(java.sql.PreparedStatement::class.java, result) { it }
            is Statement -> proxy(Statement::class.java, result) { it }
            else -> result
        }
    return proxy(DataSource::class.java, dataSource) { result ->
        if (result is Connection) proxy(Connection::class.java, result, ::statement) else result
    }
}
