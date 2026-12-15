package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CheckRoute
import io.github.solcott.activitytracker.lexicon.app.CheckRoutes
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetCragRoutes
import io.github.solcott.activitytracker.lexicon.app.GetRoute
import io.github.solcott.activitytracker.lexicon.app.GetSite
import io.github.solcott.activitytracker.lexicon.app.SearchRoutes
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Route records (climbing/route-records): indexing, statuses and duplicates, and the route queries. */
class RoutesTest : RouteTestBase() {
    /** An athlete whose routes' URIs sort after the importer's. */
    private val zoe = "did:plc:zoe"

    private val withImporter = config.copy(segmentImporter = Did(importer))

    // Indexing

    @Test
    fun anImportedRouteIsActiveAndServedWithItsCrag() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("osm-node-1", "Return of Chris Snyder", extra = """"length":25,""")
        assertEquals(SegmentStatus.ACTIVE, routeStatus(routeUri("osm-node-1")))
        val route = client.xrpcOk(GetRoute.method, mapOf("uri" to routeUri("osm-node-1"))).route
        assertEquals("Return of Chris Snyder", route.record.name)
        assertEquals(25, route.record.length)
        assertEquals("Left Flank", route.crag.name)
        assertEquals(0, route.ascents)
        assertNull(route.consensus)
    }

    @Test
    fun aRouteInASpaceIsIgnored() {
        crag("3lf", "Left Flank")
        spaceWrite(
            space(Visibility.FOLLOWERS),
            Nsid.FEED_ROUTE,
            "3ra",
            """{"crag":{"uri":"$leftFlank","cid":"bafycrag"},"name":"Secret","style":"sport","source":"athlete",""" +
                """"license":"CC0-1.0","createdAt":"2026-10-01T00:00:00Z"}""",
        )
        assertNull(routeStatus(routeUri("3ra", alice)))
    }

    @Test
    fun aRouteUnderADiveSiteIsntIndexed() {
        commit(importer, Nsid.FEED_SITE, "3ds", siteJson(name = "Blue Hole", source = "osm").replaceFirst("{", """{"kind":"dive","""))
        route("3r1", "Not a climb", crag = cragUri("3ds"))
        assertNull(routeStatus(routeUri("3r1")))
    }

    @Test
    fun aDeletedCragsRoutesAreNoLongerServed() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3r1", "Bathtub Mary", grade = "5.10a")
        commit(importer, Nsid.FEED_SITE, "3lf", null)
        assertEquals("NotFound", client.xrpcError(GetRoute.method, mapOf("uri" to routeUri("3r1"))))
        assertEquals("NotFound", client.xrpcError(GetCragRoutes.method, mapOf("crag" to leftFlank)))
        assertEquals(emptyList(), client.xrpcOk(SearchRoutes.method, mapOf("q" to "bathtub")).routes)
    }

    @Test
    fun anIceRouteWithAnUnknownSystemIsIndexedAndShownAsWritten() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3r1", "Blue Curtain", grade = "WI4", system = null, style = "ice")
        assertNull(gradeIndex(routeUri("3r1")))
        val route = client.xrpcOk(GetRoute.method, mapOf("uri" to routeUri("3r1"))).route
        assertEquals("WI4", route.record.grade)
        assertEquals("ice", route.record.style)
    }

    @Test
    fun anUnknownGradeStringHasNoIndexAndIsListedAfterTheGraded() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3r1", "Mystery", grade = "5.11-ish")
        route("3r2", "Bathtub Mary", grade = "5.10a")
        assertNull(gradeIndex(routeUri("3r1")))
        val names = client.xrpcOk(GetCragRoutes.method, mapOf("crag" to leftFlank)).routes.map { it.record.name }
        assertEquals(listOf("Bathtub Mary", "Mystery"), names)
    }

    @Test
    fun theSameRouteAddedTwiceIsADuplicateAndItsTicksCountOnTheOriginal() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3r1", "Return of Chris Snyder")
        // Both may be indexed in one millisecond, where the earlier URI is the original: the importer's sorts before zoe's.
        route("3ra", "return of chris  snyder!", did = zoe)
        assertEquals(SegmentStatus.DUPLICATE, routeStatus(routeUri("3ra", zoe)))
        assertEquals(routeUri("3r1"), routeDuplicateOf(routeUri("3ra", zoe)))
        climb("3c1", tick(routeUri("3ra", zoe)))
        val original = client.xrpcOk(GetRoute.method, mapOf("uri" to routeUri("3r1")), bob).route
        assertEquals(1, original.ascents)
        assertEquals(1, original.climbers)
    }

    @Test
    fun theSameNameAtAnotherCragIsntADuplicate() {
        crag("3lf", "Left Flank")
        crag("3mv", "Muir Valley", north = 5000.0)
        route("3r1", "Bathtub Mary")
        route("3ra", "Bathtub Mary", crag = cragUri("3mv"), did = alice)
        assertEquals(SegmentStatus.PROPOSED, routeStatus(routeUri("3ra", alice)))
    }

    @Test
    fun aTwentyFirstRouteInADayIsntIndexedButTheImportersAre() {
        crag("3lf", "Left Flank")
        (1..21).forEach { route("3a$it", "Route $it", did = alice) }
        assertEquals(20, (1..21).count { routeStatus(routeUri("3a$it", alice)) != null })
        assertNull(routeStatus(routeUri("3a21", alice)))
        // A rewrite of an indexed route doesn't count.
        route("3a1", "Route one renamed", did = alice)
        assertEquals(SegmentStatus.PROPOSED, routeStatus(routeUri("3a1", alice)))
        (1..25).forEach { route("osm-node-$it", "Imported $it") }
        assertTrue((1..25).all { routeStatus(routeUri("osm-node-$it")) == SegmentStatus.ACTIVE })
    }

    // Statuses

    @Test
    fun aSecondClimbersOnlyMeTickActivatesAProposedRouteRevealingNoOne() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3ra", "Crack Attack", did = alice, style = "trad", grade = "5.9")
        climb("3c1", tick(routeUri("3ra", alice)))
        statusPass()
        assertEquals(SegmentStatus.PROPOSED, routeStatus(routeUri("3ra", alice)))
        climb("3c2", tick(routeUri("3ra", alice)), did = bob, tier = Visibility.SELF)
        statusPass()
        assertEquals(SegmentStatus.ACTIVE, routeStatus(routeUri("3ra", alice)))
        val seen = client.xrpcOk(GetRoute.method, mapOf("uri" to routeUri("3ra", alice)), carol).route
        assertEquals(1, seen.ascents, "bob's Only me tick is counted for the status alone")
        assertEquals(1, seen.climbers)
    }

    @Test
    fun aRouteTickedOnlyByItsCreatorIsArchivedAfter180Days() {
        crag("3lf", "Left Flank")
        route("3ra", "Crack Attack", did = alice)
        climb("3c1", tick(routeUri("3ra", alice)))
        statusPass(days = 179)
        assertEquals(SegmentStatus.PROPOSED, routeStatus(routeUri("3ra", alice)))
        statusPass(days = 181)
        assertEquals(SegmentStatus.ARCHIVED, routeStatus(routeUri("3ra", alice)))
    }

    @Test
    fun aDuplicateBecomesProposedWhenItsOriginalIsDeleted() {
        crag("3lf", "Left Flank")
        route("3ra", "Crack Attack", did = alice)
        route("3rb", "crack attack", did = bob)
        assertEquals(SegmentStatus.DUPLICATE, routeStatus(routeUri("3rb", bob)))
        commit(alice, Nsid.FEED_ROUTE, "3ra", null)
        assertEquals(SegmentStatus.PROPOSED, routeStatus(routeUri("3rb", bob)))
        assertNull(routeDuplicateOf(routeUri("3rb", bob)))
    }

    // Queries

    @Test
    fun leftFlanksRoutesComeEasiestFirstWithStyleCounts() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3r1", "Return of Chris Snyder", grade = "5.11c")
        route("3r2", "Breakfast Burrito", grade = "5.10d")
        route("3r3", "Bathtub Mary", grade = "5.10a")
        route("3r4", "Euro Line", grade = "6a", system = "french")
        route("3r5", "Ungraded", grade = null, system = null)
        route("3r6", "Old Crack", grade = "5.9", style = "trad")
        val routes = client.xrpcOk(GetCragRoutes.method, mapOf("crag" to leftFlank))
        assertEquals(
            listOf("Old Crack", "Bathtub Mary", "Breakfast Burrito", "Return of Chris Snyder", "Euro Line", "Ungraded"),
            routes.routes.map { it.record.name },
        )
        assertEquals(listOf("sport" to 5, "trad" to 1), routes.styleCounts.map { it.style to it.count })
        assertEquals(6, routes.total)
        val trad = client.xrpcOk(GetCragRoutes.method, mapOf("crag" to leftFlank, "style" to "trad"))
        assertEquals(listOf("Old Crack"), trad.routes.map { it.record.name })
        assertEquals(6, trad.total)
        val page = client.xrpcOk(GetCragRoutes.method, mapOf("crag" to leftFlank, "limit" to "4"))
        assertEquals(4, page.routes.size)
        val rest = client.xrpcOk(GetCragRoutes.method, mapOf("crag" to leftFlank, "limit" to "4", "cursor" to page.cursor!!))
        assertEquals(listOf("Euro Line", "Ungraded"), rest.routes.map { it.record.name })
        assertNull(rest.cursor)
        assertEquals(6, client.xrpcOk(GetSite.method, mapOf("uri" to leftFlank)).site.activeRoutes)
        // A climb there shows the crag with the same count, so its card and the sign agree.
        matching(true)
        activity("3c1", Visibility.PUBLIC, sport = "climb", extra = """"crag":{"site":"$leftFlank"},""")
        match()
        assertEquals(6, client.xrpcOk(GetActivity.method, mapOf("uri" to activityUri("3c1")), bob).activity.site?.activeRoutes)
    }

    @Test
    fun aCragWithoutRoutesHasNoActiveRoutes() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3ra", "Crack Attack", did = alice)
        assertNull(client.xrpcOk(GetSite.method, mapOf("uri" to leftFlank)).site.activeRoutes)
    }

    @Test
    fun aSearchAcrossCragsPutsTheGivenCragFirst() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        crag("3mv", "Muir Valley", north = 5000.0)
        route("3r1", "Breakfast Burrito")
        route("3r2", "Burrito Supreme", crag = cragUri("3mv"))
        route("3r3", "Another Burrito", crag = cragUri("3mv"))
        route("3r4", "Bathtub Mary")
        val found = client.xrpcOk(SearchRoutes.method, mapOf("q" to "burrito", "crag" to leftFlank)).routes
        assertEquals(listOf("Breakfast Burrito", "Another Burrito", "Burrito Supreme"), found.map { it.record.name })
        assertEquals(listOf("Left Flank", "Muir Valley", "Muir Valley"), found.map { it.crag.name })
        assertEquals("InvalidRequest", client.xrpcError(SearchRoutes.method, mapOf("q" to " b ")))
    }

    @Test
    fun aProposedRouteIsListedOnlyToItsCreatorAndTickers() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3ra", "Crack Attack", did = alice)
        suspend fun names(viewer: String?) = client.xrpcOk(SearchRoutes.method, mapOf("q" to "crack"), viewer).routes.map { it.record.name }
        assertEquals(listOf("Crack Attack"), names(alice))
        assertEquals(emptyList(), names(carol))
        assertEquals(emptyList(), names(null))
        assertEquals("NotFound", client.xrpcError(GetRoute.method, mapOf("uri" to routeUri("3ra", alice)), carol))
        assertEquals(emptyList(), client.xrpcOk(GetCragRoutes.method, mapOf("crag" to leftFlank), carol).routes)
        climb("3c1", tick(routeUri("3ra", alice), result = "attempt"), did = bob, tier = Visibility.SELF)
        assertEquals(listOf("Crack Attack"), names(bob))
        assertEquals(SegmentStatus.PROPOSED, client.xrpcOk(GetRoute.method, mapOf("uri" to routeUri("3ra", alice)), bob).route.status)
    }

    @Test
    fun aProposedRoutesPageOpensToExactlyThoseSearchListsItTo() = testApplication {
        // RouteViews.openTo (a page, a crag's list) and RoutePlace's listedTo (search) judge a proposed route by the same people.
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3ra", "Crack Attack", did = alice)
        climb("3c1", tick(routeUri("3ra", alice), result = "attempt"), did = bob, tier = Visibility.SELF)
        for (viewer in listOf(alice, bob, carol, null)) {
            val listed = client.xrpcOk(SearchRoutes.method, mapOf("q" to "crack"), viewer).routes.isNotEmpty()
            val opens = client.xrpc(GetRoute.method, mapOf("uri" to routeUri("3ra", alice)), viewer).status == HttpStatusCode.OK
            assertEquals(listed, opens, "viewer $viewer: listed $listed, page opens $opens")
        }
    }

    @Test
    fun aDuplicateOfAnActiveRouteOpensToAnyoneButSearchListsOnlyTheOriginal() = testApplication {
        // The one deliberate difference between the two rules: a page opens through its original, search lists a route by its own status.
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3r1", "Return of Chris Snyder")
        route("3ra", "return of chris  snyder!", did = zoe)
        val status = client.xrpcOk(GetRoute.method, mapOf("uri" to routeUri("3ra", zoe)), carol).route.status
        assertEquals(SegmentStatus.DUPLICATE, status)
        val names = client.xrpcOk(SearchRoutes.method, mapOf("q" to "chris snyder"), carol).routes.map { it.record.name }
        assertEquals(listOf("Return of Chris Snyder"), names)
    }

    @Test
    fun aTickerOfADuplicateIsATickerOfTheProposedOriginal() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3ra", "Crack Attack", did = alice)
        route("3rb", "crack attack", did = carol)
        assertEquals(SegmentStatus.DUPLICATE, routeStatus(routeUri("3rb", carol)))
        climb("3c1", tick(routeUri("3rb", carol)), did = carol, tier = Visibility.SELF)
        val names = client.xrpcOk(SearchRoutes.method, mapOf("q" to "crack"), carol).routes.map { it.record.name }
        assertEquals(listOf("Crack Attack"), names)
        assertEquals(SegmentStatus.PROPOSED, client.xrpcOk(GetRoute.method, mapOf("uri" to routeUri("3ra", alice)), carol).route.status)
    }

    @Test
    fun aCheckOfAnExistingNameFindsItAndTheAllowance() = testApplication {
        application { appView(config, db, verifier) }
        crag("3lf", "Left Flank")
        route("3r1", "Breakfast Burrito", grade = "5.10d")
        route("3ra", "Crack Attack", did = alice)
        val (_, checked) =
            client.procedure(
                Nsid.FEED_CHECK_ROUTE,
                CheckRoute.Input.serializer(),
                CheckRoute.Input(AtUri(leftFlank), name = "Breakfast burrito"),
                CheckRoute.Output.serializer(),
                alice,
            )
        assertEquals(listOf(routeUri("3r1")), checked?.duplicates?.map { it.uri.value })
        assertEquals(19, checked?.remaining)
        val (signedOut, _) =
            client.procedure(
                Nsid.FEED_CHECK_ROUTE,
                CheckRoute.Input.serializer(),
                CheckRoute.Input(AtUri(leftFlank), name = "Breakfast burrito"),
                CheckRoute.Output.serializer(),
                null,
            )
        assertEquals(HttpStatusCode.Unauthorized, signedOut.status)
        val (notCrag, _) =
            client.procedure(
                Nsid.FEED_CHECK_ROUTE,
                CheckRoute.Input.serializer(),
                CheckRoute.Input(AtUri(cragUri("3zz")), name = "Anything"),
                CheckRoute.Output.serializer(),
                alice,
            )
        assertEquals(HttpStatusCode.BadRequest, notCrag.status)
    }

    @Test
    fun theImporterChecksWhichRoutesItPublished() = testApplication {
        application { appView(withImporter, db, verifier) }
        crag("3lf", "Left Flank")
        route("osm-node-1", "Bathtub Mary")
        val (_, checked) =
            client.procedure(
                Nsid.IMPORTER_CHECK_ROUTES,
                CheckRoutes.Input.serializer(),
                CheckRoutes.Input(listOf("osm-node-2", "osm-node-1")),
                CheckRoutes.Output.serializer(),
                importer,
            )
        val published = assertNotNull(checked).routes.single()
        assertEquals("osm-node-1", published.id)
        assertEquals("bafycrag", published.cragCid.value)
        val (refused, _) =
            client.procedure(
                Nsid.IMPORTER_CHECK_ROUTES,
                CheckRoutes.Input.serializer(),
                CheckRoutes.Input(listOf("osm-node-1")),
                CheckRoutes.Output.serializer(),
                alice,
            )
        assertEquals(HttpStatusCode.Forbidden, refused.status)
    }
}
