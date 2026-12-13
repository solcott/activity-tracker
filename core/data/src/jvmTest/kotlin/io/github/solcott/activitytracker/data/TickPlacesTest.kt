package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.TicksChange
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject

/**
 * Where a climb's ticks are stored (climbing/route-ticks, feed/detail-visibility): with the activity when Ticks is at its tier, in the
 * Ticks tier's details record when narrower, moved when Ticks changes, queued while offline; and a route added from the tick editor
 * published through the outbox once, its tick naming it by the CID the repo gives it.
 */
class TickPlacesTest {
    private val pds = FakeAthletePds()
    private val did = pds.did
    private val repo = pds.repo
    private val stored = pds.stored

    private val crag = AtUri("at://did:plc:importer/${Nsid.FEED_SITE}/osm-way-1")
    private val bathtub = StrongRef(AtUri("at://did:plc:importer/${Nsid.FEED_ROUTE}/osm-node-1"), Cid("bafybathtub"))
    private val snyder = StrongRef(AtUri("at://did:plc:importer/${Nsid.FEED_ROUTE}/osm-node-2"), Cid("bafysnyder"))
    private val ticks =
        listOf(
            Tick(route = bathtub, result = TickResult.ONSIGHT),
            Tick(route = snyder, result = TickResult.REDPOINT, feltGrade = "5.11b", note = "Clipped the chains at last"),
        )

    private val climb =
        ActivityDraft(
            type = ActivityType(Sport.CLIMB),
            title = "Left Flank",
            description = null,
            startedAt = Instant.parse("2026-12-12T15:00:00Z"),
            elapsed = 4.hours,
            distanceMeters = null,
            utcOffsetMinutes = 0,
        )

    private fun view(uri: AtUri, visibility: String) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrec"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record =
                ActivityRecord(
                    Sport.CLIMB,
                    startedAt = Instant.parse("2026-12-12T15:00:00Z"),
                    elapsedTime = 14_400,
                    createdAt = Clock.System.now(),
                ),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
            visibility = visibility,
        )

    private fun record(place: String, collection: String, rkey: String): JsonObject = stored.getValue(place).getValue("$collection/$rkey")

    private fun ticksIn(place: String, collection: String, rkey: String): List<Tick>? =
        record(place, collection, rkey)["ticks"]?.let { AtJson.decodeFromJsonElement(ListSerializer(Tick.serializer()), it) }

    private fun ticksAt(tier: String) = VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.TICKS to tier))

    @Test
    fun ticksAtTheActivitysTierGoOnTheRecord() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), VisibilityChoice.PUBLIC, ticks = TicksChange(ticks))
        s.outbox.drain()
        assertEquals(ticks, ticksIn(repo, Nsid.FEED_ACTIVITY, uri.rkey!!))
        assertEquals(emptySet(), pds.placesOf(Nsid.FEED_ACTIVITY_DETAILS, uri.rkey!!))
    }

    @Test
    fun followersTicksGoOnlyToTheFollowersDetailsAndMoveBackWhenWidened() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        val rkey = uri.rkey!!
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), ticksAt(Visibility.FOLLOWERS), ticks = TicksChange(ticks))
        s.outbox.drain()
        assertFalse("ticks" in record(repo, Nsid.FEED_ACTIVITY, rkey), "the public record holds no ticks")
        assertEquals(setOf(Visibility.FOLLOWERS), pds.placesOf(Nsid.FEED_ACTIVITY_DETAILS, rkey))
        assertEquals(ticks, ticksIn(Visibility.FOLLOWERS, Nsid.FEED_ACTIVITY_DETAILS, rkey))

        // Ticks widened to the activity's tier: written to the record before the details record goes.
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), ticksAt(Visibility.PUBLIC))
        s.outbox.drain()
        assertEquals(ticks, ticksIn(repo, Nsid.FEED_ACTIVITY, rkey))
        assertEquals(emptySet(), pds.placesOf(Nsid.FEED_ACTIVITY_DETAILS, rkey))
    }

    @Test
    fun removingEveryTickLeavesNone() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), VisibilityChoice.PUBLIC, ticks = TicksChange(ticks))
        s.outbox.drain()
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), VisibilityChoice.PUBLIC, ticks = TicksChange(emptyList()))
        s.outbox.drain()
        assertFalse("ticks" in record(repo, Nsid.FEED_ACTIVITY, uri.rkey!!))
    }

    @Test
    fun ticksSavedOfflineReachThePdsOnceOnline() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        s.outbox.drain()
        pds.offline = true
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), ticksAt(Visibility.FOLLOWERS), ticks = TicksChange(ticks))
        pds.offline = false
        assertEquals(0, s.outbox.drain())
        assertEquals(ticks, ticksIn(Visibility.FOLLOWERS, Nsid.FEED_ACTIVITY_DETAILS, uri.rkey!!))
    }

    @Test
    fun aRouteAddedFromTheEditorIsPublishedOnceAndItsTickNamesItsCid() = runTest {
        val s = pds.session()
        val routes = RouteRepository(s.clients, OutboxWriter(s.db, s.clients, Clock.System), s.outbox, Clock.System)
        val leftFlank = SiteViewBasic(uri = crag, kind = SiteKind.CRAG, name = "Left Flank")
        pds.offline = true
        // A double tap: both publishes return the one route, and one write is queued.
        val first = async { routes.publish(leftFlank, Cid("bafycrag"), "Crack Attack", ClimbingStyle.TRAD, "5.9", GradeSystem.YDS, 30) }
        val second = async { routes.publish(leftFlank, Cid("bafycrag"), "crack attack", ClimbingStyle.TRAD, "5.9", GradeSystem.YDS, 30) }
        val added = first.await()
        assertSame(added, second.await())
        assertEquals(TicksChange.PENDING_ROUTE_CID, added.ref.cid)

        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        val tick = Tick(route = added.ref, result = TickResult.ONSIGHT)
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), VisibilityChoice.PUBLIC, ticks = TicksChange(listOf(tick)))
        pds.offline = false
        assertEquals(0, s.outbox.drain())

        val routeKeys = stored.getValue(repo).keys.filter { it.startsWith("${Nsid.FEED_ROUTE}/") }
        assertEquals(listOf("${Nsid.FEED_ROUTE}/${added.ref.uri.rkey}"), routeKeys, "one route written")
        assertEquals("athlete", record(repo, Nsid.FEED_ROUTE, added.ref.uri.rkey!!)["source"]?.toString()?.trim('"'))
        val saved = ticksIn(repo, Nsid.FEED_ACTIVITY, uri.rkey!!)!!.single()
        assertEquals(added.ref.uri, saved.route.uri)
        assertEquals(Cid(pds.cidOf(record(repo, Nsid.FEED_ROUTE, added.ref.uri.rkey!!))), saved.route.cid)
    }
}
