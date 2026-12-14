package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.TickView
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/**
 * An edit's go counts and first-send marks before the AppView serves it (climbing/route-ticks): worked out from the served ticks, or left
 * off.
 */
class ShownTicksTest {
    private val did = Did("did:plc:alice")
    private val crag = SiteViewBasic(AtUri("at://did:plc:importer/${Nsid.FEED_SITE}/3lf"), kind = SiteKind.CRAG, name = "Left Flank")
    private val snyder = route("3r1", "Return of Chris Snyder")
    private val burrito = route("3r2", "Breakfast Burrito")

    private fun route(rkey: String, name: String) =
        RouteViewBasic(
            AtUri("at://did:plc:importer/${Nsid.FEED_ROUTE}/$rkey"),
            crag = crag,
            name = name,
            style = ClimbingStyle.SPORT,
            grade = "5.11c",
            gradeSystem = GradeSystem.YDS,
        )

    private fun tick(route: RouteViewBasic, result: String) = Tick(StrongRef(route.uri, Cid("bafyroute")), result = result)

    private fun view(vararg served: TickView) =
        ActivityView(
            uri = AtUri.of(did, Nsid.FEED_ACTIVITY, "3c1"),
            cid = Cid("bafyclimb"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record =
                ActivityRecord(
                    Sport.CLIMB,
                    startedAt = Instant.parse("2026-12-06T15:00:00Z"),
                    elapsedTime = 14_400,
                    createdAt = Instant.parse("2026-12-06T20:00:00Z"),
                ),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Instant.parse("2026-12-06T20:00:00Z"),
            ticks = served.toList().ifEmpty { null },
        )

    private fun shown(activity: ActivityView, vararg ticks: Tick) =
        shownTicks(activity, TicksChange(ticks.toList(), routes = mapOf(snyder.uri.value to snyder, burrito.uri.value to burrito))).views

    @Test
    fun anAttemptAddedBeforeASendMakesItALaterGo() {
        // Served: the redpoint was the 2nd go, one attempt in another activity before it, and not the first send.
        val activity = view(TickView(tick(snyder, TickResult.REDPOINT), route = snyder, firstSend = false, go = 2))
        val views = shown(activity, tick(snyder, TickResult.ATTEMPT), tick(snyder, TickResult.REDPOINT))
        assertEquals(listOf(null, 3), views.map { it.go })
        assertEquals(listOf(false, false), views.map { it.firstSend })
    }

    @Test
    fun aFirstSendKeepsItsMarkOnTheRoutesFirstSendAndASecondCountsFromIt() {
        val activity =
            view(
                TickView(tick(snyder, TickResult.ATTEMPT), route = snyder, firstSend = false),
                TickView(tick(snyder, TickResult.REDPOINT), route = snyder, firstSend = true, go = 2),
            )
        // The attempt is gone, and a repeat after two more attempts is added.
        val views =
            shown(
                activity,
                tick(snyder, TickResult.REDPOINT),
                tick(snyder, TickResult.ATTEMPT),
                tick(snyder, TickResult.ATTEMPT),
                tick(snyder, TickResult.REPEAT),
            )
        assertEquals(listOf(1, null, null, 3), views.map { it.go })
        assertEquals(listOf(true, false, false, false), views.map { it.firstSend })
    }

    @Test
    fun aRouteTheViewHadNoSendOfShowsNoGoOrMarkUntilItsSecondSend() {
        // Only an attempt was served: how many ticks came before, and whether it was sent before, only the AppView knows.
        val activity = view(TickView(tick(burrito, TickResult.ATTEMPT), route = burrito, firstSend = false))
        val views = shown(activity, tick(burrito, TickResult.ATTEMPT), tick(burrito, TickResult.FLASH), tick(burrito, TickResult.REPEAT))
        assertEquals(listOf(null, null, 1), views.map { it.go })
        assertEquals(listOf(false, false, false), views.map { it.firstSend })
    }
}
