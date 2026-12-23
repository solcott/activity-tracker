package io.github.solcott.activitytracker.data.sites

import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SearchSiteNames
import io.github.solcott.activitytracker.lexicon.app.SearchSites
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.SiteView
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

/** The reads Explore makes of sites (sites/site-browse): every page of an area, capped, and a page of name results. */
class DiveSiteBrowseReadsTest {
    private val did = Did("did:plc:alice")
    private val box = SearchSites.Params(minLat = 275_000_000, minLng = 338_000_000, maxLat = 276_000_000, maxLng = 339_000_000)

    private fun view(rkey: String) =
        SiteView(
            AtUri.of(Did("did:plc:carol"), Nsid.FEED_SITE, rkey),
            cid = Cid("bafyrei$rkey"),
            creator = ProfileViewBasic(did = Did("did:plc:carol"), handle = Handle("carol.test")),
            kind = SiteKind.DIVE,
            record =
                SiteRecord(
                    kind = SiteKind.DIVE,
                    name = "Reef $rkey",
                    lat = 275_500_000,
                    lng = 338_500_000,
                    radius = 150,
                    source = "osm",
                    license = "ODbL-1.0",
                    createdAt = Instant.parse("2026-10-01T00:00:00Z"),
                ),
        )

    private val pages =
        mapOf(
            null to SearchSites.Output(listOf(view("1")), cursor = "a"),
            "a" to SearchSites.Output(listOf(view("2"), view("1")), cursor = null),
        )
    private val requests = mutableListOf<Map<String, List<String>>>()

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                val path = request.url.encodedPath.removePrefix("/xrpc/")
                if (path == "com.atproto.server.getServiceAuth") return@MockEngine respond("""{"token":"service-jwt"}""", headers = json)
                requests += request.url.parameters.entries().associate { it.key to it.value }
                when (path) {
                    Nsid.FEED_SEARCH_SITES -> {
                        val page = pages.getValue(request.url.parameters["cursor"])
                        respond(AtJson.encodeToString(SearchSites.Output.serializer(), page), headers = json)
                    }
                    Nsid.FEED_SEARCH_SITE_NAMES ->
                        respond(
                            AtJson.encodeToString(
                                SearchSiteNames.Output.serializer(),
                                SearchSiteNames.Output(listOf(view("9")), cursor = "30"),
                            ),
                            headers = json,
                        )
                    else -> respondError(HttpStatusCode.NotFound)
                }
            },
        )

    @Test
    fun anAreaFollowsEveryCursorOnce() = runTest {
        val (_, _, clients) = signedInTestSession(http, did = did)
        val area = SiteRepository(clients).areaSites(box)

        assertEquals(Outcome.Data(AreaSites(listOf(view("1"), view("2")), capped = false), Origin.Network), area)
        assertEquals(listOf(null, "a"), requests.map { it["cursor"]?.single() })
        assertEquals(listOf("100"), requests.first()["limit"])
    }

    @Test
    fun anAreaStopsAtItsCap() = runTest {
        val (_, _, clients) = signedInTestSession(http, did = did)
        val area = SiteRepository(clients).areaSites(box, cap = 1)

        assertEquals(Outcome.Data(AreaSites(listOf(view("1")), capped = true), Origin.Network), area)
        assertEquals(1, requests.size)
    }

    @Test
    fun aNamePageSendsItsParams() = runTest {
        val (_, _, clients) = signedInTestSession(http, did = did)
        val params = SearchSiteNames.Params(q = "thistle", nearLat = 275_500_000, nearLng = 338_500_000, kinds = listOf(SiteKind.DIVE))
        val page = SiteRepository(clients).namesPage(params)

        assertEquals(Outcome.Data(Page(listOf(view("9")), Unit, "30"), Origin.Network), page)
        assertEquals(
            mapOf(
                "q" to listOf("thistle"),
                "nearLat" to listOf("275500000"),
                "nearLng" to listOf("338500000"),
                "kinds" to listOf("dive"),
            ),
            requests.single(),
        )
    }
}
