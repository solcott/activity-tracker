package io.github.solcott.activitytracker.data.segments

import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetPaths
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SearchSegmentNames
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.dataresult.Origin
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** The reads Explore makes of trails (segments/segment-browse): every page of an area, capped, and a page of name results. */
class SegmentBrowseReadsTest {
    private val did = Did("did:plc:alice")
    private val box = SearchSegments.Params(minLat = 443_000_000, minLng = -728_000_000, maxLat = 444_000_000, maxLng = -727_000_000)

    private fun view(rkey: String) =
        SegmentView(
            AtUri.of(Did("did:plc:carol"), Nsid.FEED_SEGMENT, rkey),
            cid = Cid("bafyrei$rkey"),
            creator = ProfileViewBasic(did = Did("did:plc:carol"), handle = Handle("carol.test")),
            record =
                SegmentRecord(
                    "Hill $rkey",
                    sport = "run",
                    line = "_p~iF~ps|U",
                    source = "athlete",
                    license = "CC0-1.0",
                    createdAt = Instant.parse("2026-10-01T00:00:00Z"),
                ),
            distanceMeters = 1000,
        )

    /** Area pages by cursor: none, "a" and "b" hold one segment each, "e" holds none, and "b"'s page ends the search. */
    private val pages =
        mutableMapOf(
            null to SearchSegments.Output(listOf(view("1")), cursor = "a"),
            "a" to SearchSegments.Output(emptyList(), cursor = "b"),
            "b" to SearchSegments.Output(listOf(view("2"), view("1")), cursor = null),
        )
    private val requests = mutableListOf<Map<String, List<String>>>()

    private val anns = AtUri.of(Did("did:plc:importer"), Nsid.FEED_PATH, "anns")
    private val paths =
        listOf(
            PathView(
                anns,
                cid = Cid("bafyanns"),
                kind = "trail",
                name = "Ann's",
                lines = listOf("_p~iF~ps|U"),
                lengthMeters = 5000,
                source = "osm",
                license = "ODbL-1.0",
                groupCount = 0,
            ),
        )

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                val path = request.url.encodedPath.removePrefix("/xrpc/")
                if (path == "com.atproto.server.getServiceAuth") return@MockEngine respond("""{"token":"service-jwt"}""", headers = json)
                val params = request.url.parameters.entries().associate { it.key to it.value }
                requests += params
                when (path) {
                    Nsid.FEED_SEARCH_SEGMENTS -> {
                        val page = pages.getValue(request.url.parameters["cursor"])
                        respond(AtJson.encodeToString(SearchSegments.Output.serializer(), page), headers = json)
                    }
                    Nsid.FEED_SEARCH_SEGMENT_NAMES ->
                        respond(
                            AtJson.encodeToString(
                                SearchSegmentNames.Output.serializer(),
                                SearchSegmentNames.Output(listOf(view("9")), cursor = "30"),
                            ),
                            headers = json,
                        )
                    Nsid.FEED_GET_PATHS -> {
                        val asked = request.url.parameters.getAll("uris").orEmpty()
                        val output = GetPaths.Output(paths.filter { it.uri.value in asked })
                        respond(AtJson.encodeToString(GetPaths.Output.serializer(), output), headers = json)
                    }
                    else -> respondError(HttpStatusCode.NotFound)
                }
            },
        )

    @Test
    fun anAreaFollowsEveryCursorOnce() = runTest {
        val (_, _, clients) = signedInTestSession(http, did = did)
        val area = SegmentRepository(clients).areaSegments(box)

        assertEquals(Outcome.Data(AreaSegments(listOf(view("1"), view("2")), capped = false), Origin.Network), area)
        assertEquals(listOf(null, "a", "b"), requests.map { it["cursor"]?.single() })
        assertEquals(listOf("100"), requests.first()["limit"])
    }

    @Test
    fun anAreaStopsAtItsCap() = runTest {
        val (_, _, clients) = signedInTestSession(http, did = did)
        val segments = SegmentRepository(clients)

        assertEquals(Outcome.Data(AreaSegments(listOf(view("1")), capped = true), Origin.Network), segments.areaSegments(box, cap = 1))
        assertEquals(1, requests.size)
        requests.clear()
        val bounded = segments.areaSegments(box, maxRequests = 2)
        assertEquals(Outcome.Data(AreaSegments(listOf(view("1")), capped = true), Origin.Network), bounded, "pages with none count too")
        assertEquals(2, requests.size)
    }

    @Test
    fun theCapKeepsGroupsWhole() {
        val trail = AtUri.of(Did("did:plc:carol"), Nsid.FEED_SEGMENT, "1")
        val segments = listOf(view("1"), view("2").copy(group = trail), view("3"), view("1b").copy(group = trail))
        assertEquals(listOf(view("1"), view("2").copy(group = trail), view("1b").copy(group = trail)), wholeGroups(segments, cap = 3))
        assertEquals(
            listOf(view("1"), view("2").copy(group = trail), view("1b").copy(group = trail)),
            wholeGroups(segments, cap = 1),
            "the first group even past the cap",
        )
        assertEquals(segments, wholeGroups(segments, cap = 4))
    }

    @Test
    fun anAreaBringsThePathsItsSegmentsLieOnFresh() = runTest {
        val (_, _, clients) = signedInTestSession(http, did = did)
        val repository = SegmentRepository(clients)
        val onAnns = mapOf(null to SearchSegments.Output(listOf(view("1").copy(paths = listOf(anns))), cursor = null))
        pages.clear()
        pages.putAll(onAnns)
        val area = repository.areaSegments(box)
        assertEquals(Outcome.Data(AreaSegments(listOf(view("1").copy(paths = listOf(anns))), false, paths), Origin.Network), area)
        assertEquals(1, requests.count { it.containsKey("uris") }, "the path once, though a segment names it")
        repository.areaSegments(box)
        assertEquals(2, requests.count { it.containsKey("uris") }, "asked again: its counts follow the segments on it")
    }

    @Test
    fun aNamePageSendsItsParams() = runTest {
        val (_, _, clients) = signedInTestSession(http, did = did)
        val page =
            SegmentRepository(clients)
                .namesPage(SearchSegmentNames.Params(q = "hog", nearLat = 443_500_000, nearLng = -727_500_000, sport = "ride"))

        assertEquals(Outcome.Data(Page(listOf(view("9")), Unit, "30"), Origin.Network), page)
        assertEquals(
            mapOf("q" to listOf("hog"), "nearLat" to listOf("443500000"), "nearLng" to listOf("-727500000"), "sport" to listOf("ride")),
            requests.single(),
        )
    }
}
