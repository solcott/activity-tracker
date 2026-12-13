package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CheckRoutes
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.PublishedRoute
import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.RouteSource
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/** `publish-sites`' routes (climbing/route-records): each crag's routes as `feed.route`s naming it, updated in place on a re-import. */
class PublishRoutesTest {
    private val fake = FakeServices()
    private val clients = Clients(fake.http, fake.settings)
    private var now = Instant.parse("2026-10-21T12:00:00Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }

    /** Records in the fake repo, by collection and rkey. */
    private val repo = mutableMapOf<Pair<String, String>, JsonObject>()

    private val cragUri = AtUri.of(Did(FakeServices.DID), Nsid.FEED_SITE, "osm-node-1")

    private fun route(id: String = "osm-node-2", grade: String = "5.11c") =
        RouteEntry(
            id = id,
            name = "Return of Chris Snyder",
            style = ClimbingStyle.SPORT,
            lat = 377_803_597,
            lon = -836_900_000,
            source = RouteSource.OSM,
            license = "ODbL-1.0",
            credit = OSM_CREDIT,
            grade = grade,
            gradeSystem = GradeSystem.YDS,
            length = 25,
        )

    private fun crag(vararg routes: RouteEntry) =
        SiteEntry("osm-node-1", "Left Flank", 377_800_000, -836_900_000, 75, "osm", "ODbL-1.0", SiteKind.CRAG, routes = routes.toList())

    /** Publishes the crag record as `publish-sites` does, with [name] changing its CID. */
    private fun publishedCrag(name: String = "Left Flank") {
        repo[Nsid.FEED_SITE to "osm-node-1"] = AtJson.parseToJsonElement("""{"kind":"crag","name":"$name"}""").jsonObject
    }

    private fun cragCid() = Cid(fake.cidOf(repo.getValue(Nsid.FEED_SITE to "osm-node-1")))

    private fun record(id: String = "osm-node-2") =
        AtJson.decodeFromJsonElement(RouteRecord.serializer(), repo.getValue(Nsid.FEED_ROUTE to id))

    /** The AppView's check: the repo's routes, as indexed, with their CIDs and their crags'. */
    private fun appView() {
        fake.on(Nsid.IMPORTER_CHECK_ROUTES) { call ->
            val ids = AtJson.decodeFromJsonElement(CheckRoutes.Input.serializer(), call.body!!).ids
            val routes = ids.mapNotNull { id ->
                repo[Nsid.FEED_ROUTE to id]?.let { value ->
                    val crag = AtJson.decodeFromJsonElement(RouteRecord.serializer(), value).crag
                    PublishedRoute(id, cid = Cid(fake.cidOf(value)), cragCid = crag.cid)
                }
            }
            json(AtJson.encodeToString(CheckRoutes.Output.serializer(), CheckRoutes.Output(routes)))
        }
        fake.serveRepo(repo)
    }

    @Test
    fun aRouteIsPublishedUnderItsCrag() = runTest {
        appView()
        publishedCrag()
        val result = publishRoutes(clients, listOf(crag(route())), clock)
        assertEquals(listOf("osm-node-2"), result.created)
        assertNull(result.stoppedBy)
        assertEquals(
            RouteRecord(
                crag = StrongRef(cragUri, cragCid()),
                name = "Return of Chris Snyder",
                style = ClimbingStyle.SPORT,
                source = RouteSource.OSM,
                license = "ODbL-1.0",
                createdAt = now,
                grade = "5.11c",
                gradeSystem = GradeSystem.YDS,
                length = 25,
                lat = 377_803_597,
                lng = -836_900_000,
                credit = OSM_CREDIT,
            ),
            record(),
        )
        assertEquals(
            "Bearer svc:${FakeServices.APPVIEW_DID}:${Nsid.IMPORTER_CHECK_ROUTES}",
            fake.calls(Nsid.IMPORTER_CHECK_ROUTES).single().auth,
        )
    }

    @Test
    fun aRouteWhoseCragIsUnpublishedIsLeftOut() = runTest {
        appView()
        val result = publishRoutes(clients, listOf(crag(route())), clock)
        assertEquals(listOf("osm-node-2"), result.cragless)
        assertEquals(emptyList(), result.created)
        assertEquals(emptyList(), fake.calls(Nsid.IMPORTER_CHECK_ROUTES))
        assertEquals(emptyList(), fake.commits())
    }

    @Test
    fun aReImportUpdatesAChangedGradeInPlaceAndSkipsTheUnchanged() = runTest {
        appView()
        publishedCrag()
        publishRoutes(clients, listOf(crag(route(), route("osm-node-3"))), clock)
        val first = record("osm-node-3")
        now = Instant.parse("2026-11-01T12:00:00Z")
        val again = publishRoutes(clients, listOf(crag(route(grade = "5.12a"), route("osm-node-3"))), clock)
        assertEquals(listOf("osm-node-2"), again.updated)
        assertEquals(listOf("osm-node-3"), again.unchanged)
        assertEquals("5.12a", record().grade)
        assertEquals(Instant.parse("2026-10-21T12:00:00Z"), record().createdAt, "an update keeps when the route was created")
        assertEquals(first, record("osm-node-3"))
        assertEquals(listOf(Triple("update", Nsid.FEED_ROUTE, "osm-node-2")), fake.commits().last())
    }

    @Test
    fun aRepublishedCragRewritesItsRoutesWithItsNewCid() = runTest {
        appView()
        publishedCrag()
        publishRoutes(clients, listOf(crag(route())), clock)
        val old = record().crag.cid
        publishedCrag("Left Flank (renamed)")
        val again = publishRoutes(clients, listOf(crag(route())), clock)
        assertEquals(listOf("osm-node-2"), again.updated)
        assertEquals(cragCid(), record().crag.cid)
        assertNotEquals(old, cragCid())
    }

    @Test
    fun routesAreCheckedInPagesOf500() = runTest {
        appView()
        publishedCrag()
        val result = publishRoutes(clients, listOf(crag(*(1..501).map { route("osm-node-${it + 10}") }.toTypedArray())), clock)
        assertEquals(501, result.created.size)
        val pages = fake.calls(Nsid.IMPORTER_CHECK_ROUTES).map { it.body!!.getValue("ids").jsonArray.size }
        assertEquals(listOf(500, 1), pages)
    }
}
