package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.RouteTicks
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClimbResult
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetPyramid
import io.github.solcott.activitytracker.lexicon.app.GetRoute
import io.github.solcott.activitytracker.lexicon.app.GetRouteAscents
import io.github.solcott.activitytracker.lexicon.app.PyramidKind
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.server.testing.testApplication
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Ticks (climbing/route-ticks): indexed per origin at their record's tier, and what the AppView derives from the ones a viewer may see: an
 * activity's ticks and summary, a route's ascents, figures and consensus, and an athlete's pyramid.
 */
class RouteTicksTest : RouteTestBase() {
    private val chris by lazy { routeUri("3r1") }
    private val burrito by lazy { routeUri("3r2") }
    private val bathtub by lazy { routeUri("3r3") }

    @BeforeTest
    fun leftFlank() {
        crag("3lf", "Left Flank")
        route("3r1", "Return of Chris Snyder", grade = "5.11c")
        route("3r2", "Breakfast Burrito", grade = "5.10d")
        route("3r3", "Bathtub Mary", grade = "5.10a")
    }

    // Indexing (5.1)

    @Test
    fun aPublicClimbWithFollowersTicksKeepsThemAtFollowersFromItsDetails() {
        climb("3c1")
        tickDetails("3c1", Visibility.FOLLOWERS, tick(chris))
        val rows = tickRows()
        assertEquals(1, rows.size)
        assertEquals(RouteTicks.SOURCE_DETAILS, rows.single().listedIn)
        assertEquals(Visibility.FOLLOWERS, rows.single().visibility)
    }

    @Test
    fun anIndoorClimbsTicksAreIgnored() = testApplication {
        application { appView(config, db, verifier) }
        climb("3c1", tick(chris), subSport = "indoor")
        assertEquals(emptyList(), tickRows())
        val view = activityOf("3c1", bob)
        assertNull(view.record.ticks, "nor served in its record")
        assertNull(view.tickSummary)
    }

    @Test
    fun anIndoorClimbsDetailsServeNoTicks() = testApplication {
        application { appView(config, db, verifier) }
        follow(bob, alice)
        climb("3c1", subSport = "indoor")
        tickDetails("3c1", Visibility.FOLLOWERS, tick(chris))
        val details = activityOf("3c1", bob).details.orEmpty()
        assertEquals(listOf(Visibility.FOLLOWERS), details.map { it.visibility })
        assertNull(details.single().record.ticks, "an indoor climb takes no ticks, from its details either")
        assertNull(activityOf("3c1", bob).tickSummary)
    }

    @Test
    fun ticksNarrowedThenWidenedFollowTheirRecord() = testApplication {
        application { appView(config, db, verifier) }
        follow(bob, alice)
        climb("3c1", tick(chris))
        assertEquals(listOf(Visibility.PUBLIC), tickRows().map { it.visibility })
        // Narrowed: the record drops its ticks, a Followers details record holds them.
        climb("3c1")
        tickDetails("3c1", Visibility.FOLLOWERS, tick(chris))
        assertEquals(listOf(Visibility.FOLLOWERS), tickRows().map { it.visibility })
        assertNull(activityOf("3c1", carol).tickSummary)
        assertEquals(1, activityOf("3c1", bob).tickSummary?.count)
        // Widened again.
        climb("3c1", tick(chris))
        remove(alice, Nsid.FEED_ACTIVITY_DETAILS, "3c1", Visibility.FOLLOWERS)
        assertEquals(listOf(Visibility.PUBLIC), tickRows().map { it.visibility })
        assertEquals(1, activityOf("3c1", carol).tickSummary?.count)
    }

    @Test
    fun aTickNamingARouteIndexedLaterShowsOnceItIs() = testApplication {
        application { appView(config, db, verifier) }
        val later = routeUri("3r9")
        climb("3c1", tick(later))
        val before = activityOf("3c1", bob)
        assertEquals(1, before.tickSummary?.count)
        assertNull(before.ticks)
        route("3r9", "Late Arrival", grade = "5.12a")
        assertEquals(listOf(later), activityOf("3c1", bob).ticks?.map { it.route.uri.value })
    }

    @Test
    fun anActivitysTicksGoWithIt() {
        climb("3c1", tick(chris))
        tickDetails("3c1", Visibility.FOLLOWERS, tick(burrito))
        assertEquals(2, tickRows().size)
        remove(alice, Nsid.FEED_ACTIVITY, "3c1")
        assertEquals(emptyList(), tickRows().filter { it.listedIn == RouteTicks.SOURCE_RECORD })
        remove(alice, Nsid.FEED_ACTIVITY_DETAILS, "3c1", Visibility.FOLLOWERS)
        assertEquals(emptyList(), tickRows())
    }

    // Activity views (5.2)

    @Test
    fun aStrangerGetsNoFollowersTicks() = testApplication {
        application { appView(config, db, verifier) }
        follow(bob, alice)
        climb("3c1")
        tickDetails("3c1", Visibility.FOLLOWERS, tick(chris))
        val stranger = activityOf("3c1", carol)
        assertNull(stranger.ticks)
        assertNull(stranger.tickSummary)
        assertEquals(listOf(chris), activityOf("3c1", bob).ticks?.map { it.route.uri.value })
    }

    @Test
    fun aNewSendIsAFirstSendAndTheSummaryNamesTheHardest() = testApplication {
        application { appView(config, db, verifier) }
        climb("3c1", tick(chris), tick(burrito, result = "attempt"), tick(bathtub, result = "onsight"))
        val view = activityOf("3c1", bob)
        assertEquals(listOf(true, false, true), view.ticks?.map { it.firstSend })
        val summary = view.tickSummary!!
        assertEquals(3, summary.count)
        assertEquals(2, summary.sends)
        assertEquals(2, summary.firstSends)
        assertEquals("5.11c", summary.hardestGrade)
        assertEquals("yds", summary.hardestSystem)
        // The timeline-style lists carry the summary, never the ticks.
        val listed = client.xrpcOk(GetAuthorActivities.method, mapOf("actor" to alice), bob).activities.single()
        assertEquals(3, listed.tickSummary?.count)
        assertNull(listed.ticks)
    }

    @Test
    fun theSummaryGivesEachClimbsGradeInTheOrderClimbed() = testApplication {
        application { appView(config, db, verifier) }
        commit(alice, Nsid.ACTOR_PROFILE, "self", """{"displayName":"Alice"}""")
        follow(bob, alice)
        route("3r5", "The Problem", grade = "V4", system = "vScale")
        climb("3c1")
        tickDetails(
            "3c1",
            Visibility.FOLLOWERS,
            tick(bathtub, result = "onsight"),
            tick(routeUri("3r9")),
            tick(chris, result = "attempt"),
            tick(routeUri("3r5")),
        )
        val listed = client.xrpcOk(GetAuthorActivities.method, mapOf("actor" to alice), bob).activities.single()
        assertEquals(
            listOf(
                ClimbResult("5.10a", gradeSystem = "yds", sent = true),
                ClimbResult("5.11c", gradeSystem = "yds", sent = false),
                ClimbResult("V4", gradeSystem = "vScale", sent = true),
            ),
            listed.tickSummary?.climbs,
            "a route that isn't indexed is left out",
        )
        val stranger = client.xrpcOk(GetAuthorActivities.method, mapOf("actor" to alice), carol).activities.single()
        assertNull(stranger.tickSummary, "nor any grade to a viewer Ticks doesn't admit")
        block(alice, bob)
        assertEquals("NotFound", client.xrpcError(GetActivity.method, mapOf("uri" to activityUri("3c1")), bob))
    }

    @Test
    fun aSendAfterAnEarlierOneIsntFirstUnlessTheEarlierIsHidden() = testApplication {
        application { appView(config, db, verifier) }
        climb("3c1", tick(chris), tier = Visibility.SELF, startedAt = "2026-09-01T08:00:00Z")
        climb("3c2", tick(chris), startedAt = "2026-10-05T08:00:00Z")
        assertEquals(listOf(false), activityOf("3c2", alice).ticks?.map { it.firstSend })
        assertEquals(listOf(true), activityOf("3c2", bob).ticks?.map { it.firstSend }, "the earlier send is Only me")
    }

    @Test
    fun aBlockedClimbersTicksAreHidden() = testApplication {
        application { appView(config, db, verifier) }
        climb("3c1", tick(chris))
        block(alice, bob)
        assertEquals("NotFound", client.xrpcError(GetActivity.method, mapOf("uri" to activityUri("3c1")), bob))
        assertEquals(0, client.xrpcOk(GetRoute.method, mapOf("uri" to chris), bob).route.ascents)
        assertEquals(emptyList(), client.xrpcOk(GetRouteAscents.method, mapOf("route" to chris), bob).ascents)
        assertEquals(1, client.xrpcOk(GetRoute.method, mapOf("uri" to chris), carol).route.ascents)
    }

    // Derived views (5.3)

    @Test
    fun theViewersOwnAscentComesFirstOnItsDayAndAscentsAreNewestFirst() = testApplication {
        application { appView(config, db, verifier) }
        climb("3c1", tick(chris, result = "attempt"), did = bob, startedAt = "2026-10-05T07:00:00Z")
        climb("3c2", tick(chris), did = carol, startedAt = "2026-10-05T09:00:00Z")
        climb("3c3", tick(chris), startedAt = "2026-09-01T08:00:00Z")
        val ascents = client.xrpcOk(GetRouteAscents.method, mapOf("route" to chris), bob).ascents
        assertEquals(listOf(carol, bob, alice), ascents.map { it.athlete.did.value })
        assertEquals(listOf(true, false, true), ascents.map { it.send })
        val page = client.xrpcOk(GetRouteAscents.method, mapOf("route" to chris, "limit" to "2"), bob)
        val rest = client.xrpcOk(GetRouteAscents.method, mapOf("route" to chris, "limit" to "2", "cursor" to page.cursor!!), bob)
        assertEquals(listOf(alice), rest.ascents.map { it.athlete.did.value })
        val route = client.xrpcOk(GetRoute.method, mapOf("uri" to chris), bob).route
        assertEquals(2, route.ascents)
        assertEquals(2, route.climbers)
        assertEquals("attempt", route.viewer?.best)
    }

    @Test
    fun aSendSaysWhichGoItTookCountingOnlyTicksTheViewerMaySee() = testApplication {
        application { appView(config, db, verifier) }
        follow(bob, alice)
        climb("3c1", tick(chris, result = "attempt"), startedAt = "2026-09-01T08:00:00Z")
        climb("3c2", tick(chris, result = "attempt"), startedAt = "2026-09-08T08:00:00Z", tier = Visibility.FOLLOWERS)
        climb("3c3", tick(chris), startedAt = "2026-09-15T08:00:00Z")
        climb("3c4", tick(chris, result = "repeat"), tick(burrito, result = "flash"), startedAt = "2026-09-22T08:00:00Z")

        // bob may see both attempts: the redpoint was alice's 3rd go, the repeat and the flash their 1st.
        val ascents = client.xrpcOk(GetRouteAscents.method, mapOf("route" to chris), bob).ascents
        assertEquals(listOf(1, 3, null, null), ascents.map { it.go })
        assertEquals(listOf(3), activityOf("3c3", bob).ticks?.map { it.go })
        assertEquals(listOf(1, 1), activityOf("3c4", bob).ticks?.map { it.go })
        // carol may see only the public attempt: to her it was the 2nd go.
        assertEquals(listOf(1, 2, null), client.xrpcOk(GetRouteAscents.method, mapOf("route" to chris), carol).ascents.map { it.go })
    }

    @Test
    fun anAthleteHiddenFromLeaderboardsIsLeftOutButSeesTheirOwn() = testApplication {
        application { appView(config, db, verifier) }
        hideFromBoards(bob)
        climb("3c1", tick(chris), did = bob)
        climb("3c2", tick(chris), did = carol)
        assertEquals(
            listOf(carol),
            client.xrpcOk(GetRouteAscents.method, mapOf("route" to chris), alice).ascents.map { it.athlete.did.value },
        )
        assertEquals(1, client.xrpcOk(GetRoute.method, mapOf("uri" to chris), alice).route.climbers)
        assertEquals(
            setOf(bob, carol),
            client.xrpcOk(GetRouteAscents.method, mapOf("route" to chris), bob).ascents.map { it.athlete.did.value }.toSet(),
        )
    }

    @Test
    fun privateTicksArentCountedForOthers() = testApplication {
        application { appView(config, db, verifier) }
        climb("3c1", tick(chris), did = bob, tier = Visibility.SELF)
        assertEquals(0, client.xrpcOk(GetRoute.method, mapOf("uri" to chris), alice).route.ascents)
        assertEquals(1, client.xrpcOk(GetRoute.method, mapOf("uri" to chris), bob).route.ascents)
        assertEquals("redpoint", client.xrpcOk(GetRoute.method, mapOf("uri" to chris), bob).route.viewer?.best)
    }

    @Test
    fun twelveClimbersGiveAConsensusFromEachOnesLatestTick() = testApplication {
        application { appView(config, db, verifier) }
        val climbers = (1..12).map { "did:plc:climber$it" }
        climbers.forEachIndexed { i, did ->
            val felt = if (i < 7) "5.11b" else "5.11c"
            climb("3c$i", tick(chris, felt = "5.12a"), did = did, startedAt = "2026-09-01T08:00:00Z")
            climb("3d$i", tick(chris, felt = felt), did = did, startedAt = "2026-10-01T08:00:00Z")
        }
        val consensus = client.xrpcOk(GetRoute.method, mapOf("uri" to chris)).route.consensus!!
        assertEquals(12, consensus.climbers)
        assertEquals(listOf("5.11b" to 7, "5.11c" to 5), consensus.grades.map { it.grade to it.climbers })
    }

    @Test
    fun tooFewClimbersGiveNoConsensus() = testApplication {
        application { appView(config, db, verifier) }
        climb("3c1", tick(chris, felt = "5.11b"))
        climb("3c2", tick(chris, felt = "5.11b"), did = bob)
        assertNull(client.xrpcOk(GetRoute.method, mapOf("uri" to chris)).route.consensus)
    }

    @Test
    fun aProposedRouteIsCountedButListedOnlyToItsCreatorAndTickers() = testApplication {
        application { appView(config, db, verifier) }
        route("3ra", "Crack Attack", grade = "5.12a", did = bob)
        val proposed = routeUri("3ra", bob)
        climb("3c1", tick(chris), tick(proposed))
        val toCarol = activityOf("3c1", carol)
        assertEquals(listOf(chris), toCarol.ticks?.map { it.route.uri.value })
        assertEquals(2, toCarol.tickSummary?.count)
        assertEquals(2, toCarol.tickSummary?.sends)
        assertEquals(listOf(chris, proposed), activityOf("3c1", alice).ticks?.map { it.route.uri.value }, "the ticker's")
        assertEquals(listOf(chris, proposed), activityOf("3c1", bob).ticks?.map { it.route.uri.value }, "the creator's")
        suspend fun pyramidRoutes(viewer: String) =
            client.xrpcOk(GetPyramid.method, mapOf("actor" to alice, "period" to "all"), viewer).pyramids.flatMap { pyramid ->
                pyramid.grades.flatMap { grade -> grade.routes.map { it.route.uri.value } }
            }
        assertEquals(listOf(chris), pyramidRoutes(carol))
        assertEquals(listOf(proposed, chris), pyramidRoutes(alice))
    }

    @Test
    fun anArchivedRouteOpensOnlyToItsCreatorAndTickers() = testApplication {
        application { appView(config, db, verifier) }
        route("3ra", "Crack Attack", did = alice)
        val archived = routeUri("3ra", alice)
        climb("3c1", tick(archived))
        statusPass(days = 181)
        assertEquals("archived", routeStatus(archived))
        assertEquals("NotFound", client.xrpcError(GetRoute.method, mapOf("uri" to archived), carol))
        assertEquals("NotFound", client.xrpcError(GetRouteAscents.method, mapOf("route" to archived), carol))
        assertEquals(archived, client.xrpcOk(GetRoute.method, mapOf("uri" to archived), alice).route.uri.value)
    }

    @Test
    fun aDuplicateOfAProposedRouteOpensOnlyWhereTheOriginalDoesAndToItsCreator() = testApplication {
        application { appView(config, db, verifier) }
        route("3ra", "Crack Attack", did = alice)
        route("3rb", "crack attack", did = bob)
        val duplicate = routeUri("3rb", bob)
        assertEquals("duplicate", routeStatus(duplicate))
        assertEquals("NotFound", client.xrpcError(GetRoute.method, mapOf("uri" to duplicate), carol))
        assertEquals("NotFound", client.xrpcError(GetRouteAscents.method, mapOf("route" to duplicate), carol))
        assertEquals(duplicate, client.xrpcOk(GetRoute.method, mapOf("uri" to duplicate), bob).route.uri.value)
        assertEquals(duplicate, client.xrpcOk(GetRoute.method, mapOf("uri" to duplicate), alice).route.uri.value)
        climb("3c1", tick(duplicate), did = carol, tier = Visibility.SELF)
        assertEquals(duplicate, client.xrpcOk(GetRoute.method, mapOf("uri" to duplicate), carol).route.uri.value, "a ticker of it")
    }

    @Test
    fun aViewerAdmittedToTwoCopiesMidMoveReadsTheNarrowersTicksAlone() = testApplication {
        application { appView(config, db, verifier) }
        follow(bob, alice)
        // Mid-move: the Public record still lists chris, the Followers details record lists burrito.
        climb("3c1", tick(chris))
        tickDetails("3c1", Visibility.FOLLOWERS, tick(burrito))
        assertEquals(emptyList(), client.xrpcOk(GetRouteAscents.method, mapOf("route" to chris), bob).ascents)
        assertEquals(1, client.xrpcOk(GetRouteAscents.method, mapOf("route" to burrito), bob).ascents.size)
        assertEquals(1, client.xrpcOk(GetRouteAscents.method, mapOf("route" to chris), carol).ascents.size)
        assertEquals(listOf(burrito), activityOf("3c1", bob).ticks?.map { it.route.uri.value })
    }

    @Test
    fun aFollowersPyramidLeavesOutOnlyMeSends() = testApplication {
        application { appView(config, db, verifier) }
        follow(bob, alice)
        climb("3c1", tick(chris), tier = Visibility.SELF)
        climb("3c2", tick(burrito), tick(bathtub), tier = Visibility.FOLLOWERS)
        climb("3c3", tick(burrito, result = "repeat"), tier = Visibility.FOLLOWERS, startedAt = "2026-10-06T08:00:00Z")
        val own = client.xrpcOk(GetPyramid.method, mapOf("actor" to alice, "period" to "all"), alice).pyramids.single()
        assertEquals(3, own.sends)
        assertEquals("5.11c", own.hardest)
        val follower = client.xrpcOk(GetPyramid.method, mapOf("actor" to alice, "period" to "all"), bob).pyramids.single()
        assertEquals(PyramidKind.ROUTES, follower.kind)
        assertEquals(2, follower.sends)
        assertEquals(listOf("5.10d", "5.10a"), follower.grades.map { it.grade })
        assertEquals(listOf(activityUri("3c2")), follower.grades.first().routes.map { it.activity.value }, "the first send counts")
        assertEquals(emptyList(), client.xrpcOk(GetPyramid.method, mapOf("actor" to alice), carol).pyramids)
        // A period this AppView doesn't know is the last 12 months.
        assertEquals(3, client.xrpcOk(GetPyramid.method, mapOf("actor" to alice, "period" to "decade"), alice).pyramids.single().sends)
    }

    @Test
    fun aSignedOutViewerSeesOnlyPublicTicks() = testApplication {
        application { appView(config, db, verifier) }
        follow(bob, alice)
        climb("3c1", tick(chris))
        climb("3c2", tick(burrito), tier = Visibility.FOLLOWERS)
        assertEquals(1, client.xrpcOk(GetRoute.method, mapOf("uri" to chris)).route.ascents)
        assertEquals(0, client.xrpcOk(GetRoute.method, mapOf("uri" to burrito)).route.ascents)
        assertEquals(1, client.xrpcOk(GetPyramid.method, mapOf("actor" to alice, "period" to "all")).pyramids.single().sends)
        assertEquals(1, client.xrpcOk(GetRoute.method, mapOf("uri" to burrito), bob).route.ascents)
    }

    private suspend fun io.ktor.client.HttpClient.activityView(rkey: String, viewer: String?) =
        xrpcOk(GetActivity.method, mapOf("uri" to activityUri(rkey)), viewer).activity

    private suspend fun io.ktor.server.testing.ApplicationTestBuilder.activityOf(rkey: String, viewer: String?) =
        client.activityView(rkey, viewer)
}
