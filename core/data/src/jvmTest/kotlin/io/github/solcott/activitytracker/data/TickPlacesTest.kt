package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.ActivityChanges
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.TicksChange
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.data.sites.RouteDiscards
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClimbResult
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.DetailsView
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue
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
            cid = Cid("bafyrecx"),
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

    private fun storedRecord(uri: AtUri): ActivityRecord =
        AtJson.decodeFromJsonElement(ActivityRecord.serializer(), record(repo, Nsid.FEED_ACTIVITY, uri.rkey!!))

    private fun ticksAt(tier: String) = VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.TICKS to tier))

    @Test
    fun ticksAtTheActivitysTierGoOnTheRecord() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), VisibilityChoice.PUBLIC, ActivityChanges(ticks = TicksChange(ticks)))
        s.outbox.drain()
        assertEquals(ticks, ticksIn(repo, Nsid.FEED_ACTIVITY, uri.rkey!!))
        assertEquals(emptySet(), pds.placesOf(Nsid.FEED_ACTIVITY_DETAILS, uri.rkey!!))
    }

    @Test
    fun followersTicksGoOnlyToTheFollowersDetailsAndMoveBackWhenWidened() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        val rkey = uri.rkey!!
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), ticksAt(Visibility.FOLLOWERS), ActivityChanges(ticks = TicksChange(ticks)))
        s.outbox.drain()
        assertFalse("ticks" in record(repo, Nsid.FEED_ACTIVITY, rkey), "the public record holds no ticks")
        assertEquals(setOf(Visibility.FOLLOWERS), pds.placesOf(Nsid.FEED_ACTIVITY_DETAILS, rkey))
        assertEquals(ticks, ticksIn(Visibility.FOLLOWERS, Nsid.FEED_ACTIVITY_DETAILS, rkey))

        // Ticks widened to the activity's tier: written to the record before the details record goes.
        val details = ActivityDetailsRecord(uri, createdAt = Clock.System.now(), ticks = ticks)
        val shown = view(uri, Visibility.PUBLIC).copy(details = listOf(DetailsView(Visibility.FOLLOWERS, record = details)))
        s.manager.setVisibility(shown, ticksAt(Visibility.PUBLIC))
        s.outbox.drain()
        assertEquals(ticks, ticksIn(repo, Nsid.FEED_ACTIVITY, rkey))
        assertEquals(emptySet(), pds.placesOf(Nsid.FEED_ACTIVITY_DETAILS, rkey))
    }

    private fun routeView(ref: StrongRef, name: String, grade: String) =
        RouteViewBasic(
            ref.uri,
            crag = SiteViewBasic(crag, name = "Left Flank", kind = SiteKind.CRAG),
            name = name,
            style = ClimbingStyle.SPORT,
            grade = grade,
            gradeSystem = GradeSystem.YDS,
        )

    @Test
    fun anEditsTicksShowAtOnceUntilTheAppViewServesThem() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        val routes =
            mapOf(
                bathtub.uri.value to routeView(bathtub, "Bathtub Mary", "5.10a"),
                snyder.uri.value to routeView(snyder, "Return of Chris Snyder", "5.11c"),
            )
        val before = view(uri, Visibility.PUBLIC)
        s.manager.setVisibility(before, ticksAt(Visibility.FOLLOWERS), ActivityChanges(ticks = TicksChange(ticks, routes = routes)))

        // Before anything is sent, the athlete's own view shows the ticks and the summary the feed card reads.
        val shown = s.feed.state.rewrites.applyTo(before)
        assertEquals(listOf("Bathtub Mary", "Return of Chris Snyder"), shown.ticks?.map { it.route.name })
        assertEquals(ticks, shown.ticks?.map { it.tick })
        val climbs = listOf("5.10a", "5.11c").map { ClimbResult(it, gradeSystem = GradeSystem.YDS, sent = true) }
        val summary = TickSummary(2, sends = 2, firstSends = 0, hardestGrade = "5.11c", hardestSystem = GradeSystem.YDS, climbs = climbs)
        assertEquals(summary, shown.tickSummary)

        // Once the AppView serves the same ticks, its view (with its first sends) is shown as it is.
        val served =
            shown.copy(
                ticks = shown.ticks?.map { it.copy(firstSend = true) },
                tickSummary = TickSummary(2, sends = 2, firstSends = 2, hardestGrade = "5.11c", hardestSystem = GradeSystem.YDS),
            )
        assertEquals(served, s.feed.state.rewrites.applyTo(served))
        val later = served.copy(ticks = null, tickSummary = null)
        assertEquals(later, s.feed.state.rewrites.applyTo(later), "caught up: the edit's ticks are no longer laid over")
    }

    @Test
    fun removingEveryTickLeavesNone() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), VisibilityChoice.PUBLIC, ActivityChanges(ticks = TicksChange(ticks)))
        s.outbox.drain()
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), VisibilityChoice.PUBLIC, ActivityChanges(ticks = TicksChange(emptyList())))
        s.outbox.drain()
        assertFalse("ticks" in record(repo, Nsid.FEED_ACTIVITY, uri.rkey!!))
    }

    @Test
    fun ticksSavedOfflineReachThePdsOnceOnline() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        s.outbox.drain()
        pds.offline = true
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), ticksAt(Visibility.FOLLOWERS), ActivityChanges(ticks = TicksChange(ticks)))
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
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), VisibilityChoice.PUBLIC, ActivityChanges(ticks = TicksChange(listOf(tick))))
        pds.offline = false
        assertEquals(0, s.outbox.drain())

        val routeKeys = stored.getValue(repo).keys.filter { it.startsWith("${Nsid.FEED_ROUTE}/") }
        assertEquals(listOf("${Nsid.FEED_ROUTE}/${added.ref.uri.rkey}"), routeKeys, "one route written")
        assertEquals("athlete", record(repo, Nsid.FEED_ROUTE, added.ref.uri.rkey!!)["source"]?.toString()?.trim('"'))
        val saved = ticksIn(repo, Nsid.FEED_ACTIVITY, uri.rkey!!)!!.single()
        assertEquals(added.ref.uri, saved.route.uri)
        assertEquals(Cid(pds.cidOf(record(repo, Nsid.FEED_ROUTE, added.ref.uri.rkey!!))), saved.route.cid)
    }

    @Test
    fun anEditWithARouteAddedInItSettlesOnceTheAppViewServesTheRecord() = runTest {
        val s = pds.session()
        val routes = RouteRepository(s.clients, OutboxWriter(s.db, s.clients, Clock.System), s.outbox, Clock.System)
        val leftFlank = SiteViewBasic(uri = crag, kind = SiteKind.CRAG, name = "Left Flank")
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        s.outbox.drain()
        val published = view(uri, Visibility.PUBLIC).copy(record = storedRecord(uri))
        pds.offline = true
        val added = routes.publish(leftFlank, Cid("bafycrag"), "Crack Attack", ClimbingStyle.TRAD, "5.9", GradeSystem.YDS, 30)
        val tick = Tick(route = added.ref, result = TickResult.ONSIGHT)
        s.manager.setVisibility(published, VisibilityChoice.PUBLIC, ActivityChanges(ticks = TicksChange(listOf(tick))))
        pds.offline = false
        assertEquals(0, s.outbox.drain())

        // The AppView serves the record as sent: its tick names the route by the CID the repo gave it.
        val sent = storedRecord(uri)
        val served = published.copy(record = sent)
        assertEquals(sent, s.feed.state.rewrites.applyTo(served).record)
        val later = served.copy(record = sent.copy(title = "Renamed on another device"))
        assertEquals(later.record, s.feed.state.rewrites.applyTo(later).record, "caught up: the edit is no longer laid over")
    }

    @Test
    fun ticksSettleWhenTheAppViewServesEveryTickItCanResolve() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        val routes =
            mapOf(
                bathtub.uri.value to routeView(bathtub, "Bathtub Mary", "5.10a"),
                snyder.uri.value to routeView(snyder, "Return of Chris Snyder", "5.11c"),
            )
        val before = view(uri, Visibility.PUBLIC)
        s.manager.setVisibility(before, VisibilityChoice.PUBLIC, ActivityChanges(ticks = TicksChange(ticks, routes = routes)))
        val shown = s.feed.state.rewrites.applyTo(before)

        // The AppView counts both ticks, but serves a view only of the one whose route it has indexed.
        val served = shown.copy(ticks = shown.ticks?.take(1), tickSummary = shown.tickSummary?.copy(firstSends = 1))
        assertEquals(served, s.feed.state.rewrites.applyTo(served))
        val later = served.copy(ticks = null, tickSummary = null)
        assertEquals(later, s.feed.state.rewrites.applyTo(later), "caught up: the edit's ticks are no longer laid over")
    }

    @Test
    fun aTitleEditAfterAQueuedTickEditKeepsTheTicks() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        s.outbox.drain()
        // The tick edit can't be sent yet, but the PDS still answers reads.
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        pds.failPutsStatus = HttpStatusCode.ServiceUnavailable
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), VisibilityChoice.PUBLIC, ActivityChanges(ticks = TicksChange(ticks)))
        s.manager.edit(
            view(uri, Visibility.PUBLIC),
            ActivityEdit(title = "Left Flank, again", description = "", diveSite = null, media = emptyList()),
        )
        pds.failPutsOf = null
        assertEquals(0, s.outbox.drain())

        assertEquals("Left Flank, again", record(repo, Nsid.FEED_ACTIVITY, uri.rkey!!)["title"]?.toString()?.trim('"'))
        assertEquals(ticks, ticksIn(repo, Nsid.FEED_ACTIVITY, uri.rkey!!), "the title edit's put doesn't wipe the queued ticks")
    }

    @Test
    fun aTitleEditAfterAQueuedNarrowingNeverPutsTheTicksBackOnTheRecord() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), VisibilityChoice.PUBLIC, ActivityChanges(ticks = TicksChange(ticks)))
        s.outbox.drain()
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        pds.failPutsStatus = HttpStatusCode.ServiceUnavailable
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), ticksAt(Visibility.FOLLOWERS))
        s.manager.edit(
            view(uri, Visibility.PUBLIC),
            ActivityEdit(title = "Left Flank, again", description = "", diveSite = null, media = emptyList()),
        )
        pds.failPutsOf = null
        assertEquals(0, s.outbox.drain())

        val rkey = uri.rkey!!
        assertEquals("Left Flank, again", record(repo, Nsid.FEED_ACTIVITY, rkey)["title"]?.toString()?.trim('"'))
        assertFalse("ticks" in record(repo, Nsid.FEED_ACTIVITY, rkey), "the public record holds no followers' ticks")
        assertEquals(ticks, ticksIn(Visibility.FOLLOWERS, Nsid.FEED_ACTIVITY_DETAILS, rkey))
    }

    private fun routes(s: FakeAthletePds.Session) =
        RouteRepository(s.clients, OutboxWriter(s.db, s.clients, Clock.System), s.outbox, Clock.System)

    private suspend fun RouteRepository.add() =
        publish(
            SiteViewBasic(uri = crag, kind = SiteKind.CRAG, name = "Left Flank"),
            Cid("bafycrag"),
            "Crack Attack",
            ClimbingStyle.TRAD,
            "5.9",
            GradeSystem.YDS,
            30,
        )

    /** The activity and details records queued now, as written: what a blank CID must never be in. */
    private suspend fun queuedRecords(s: FakeAthletePds.Session) = s.db.outbox().pending(did.value).mapNotNull { it.recordJson }

    @Test
    fun aNewClimbsTicksGoToTheirTierWithIt() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.copy(ticks = ticks).withVisibility(ticksAt(Visibility.FOLLOWERS)))
        assertEquals(0, s.outbox.drain())
        assertFalse("ticks" in record(repo, Nsid.FEED_ACTIVITY, uri.rkey!!), "the public record holds no ticks")
        assertEquals(ticks, ticksIn(Visibility.FOLLOWERS, Nsid.FEED_ACTIVITY_DETAILS, uri.rkey!!))
    }

    @Test
    fun aNewClimbNamesARouteAddedOnlineByItsCid() = runTest {
        val s = pds.session()
        val added = routes(s).add()
        val tick = Tick(route = added.ref, result = TickResult.ONSIGHT)
        val uri = s.activities.publish(climb.copy(ticks = listOf(tick)).withVisibility(VisibilityChoice.PUBLIC))
        assertEquals(0, s.outbox.drain())
        val cid = Cid(pds.cidOf(record(repo, Nsid.FEED_ROUTE, added.ref.uri.rkey!!)))
        assertEquals(listOf(tick.copy(route = added.ref.copy(cid = cid))), ticksIn(repo, Nsid.FEED_ACTIVITY, uri.rkey!!))
    }

    @Test
    fun aNewClimbSavedOfflineIsQueuedWithoutTicksAndTheyFollowItsRoute() = runTest {
        val s = pds.session()
        pds.offline = true
        val added = routes(s).add()
        val listed = ticks.first()
        val tick = Tick(route = added.ref, result = TickResult.ONSIGHT)
        val uri = s.activities.publish(climb.copy(ticks = listOf(listed, tick)).withVisibility(ticksAt(Visibility.FOLLOWERS)))
        val activity = s.db.outbox().pending(did.value).single { it.collection == Nsid.FEED_ACTIVITY && it.recordJson != null }
        assertFalse("ticks" in activity.recordJson.orEmpty(), "the activity goes without them")
        assertTrue(queuedRecords(s).none { """"cid":"" """.trim() in it }, "no queued record holds a blank CID")

        pds.offline = false
        assertEquals(0, s.outbox.drain())
        val cid = Cid(pds.cidOf(record(repo, Nsid.FEED_ROUTE, added.ref.uri.rkey!!)))
        val saved = ticksIn(Visibility.FOLLOWERS, Nsid.FEED_ACTIVITY_DETAILS, uri.rkey!!)
        assertEquals(listOf(listed, tick.copy(route = added.ref.copy(cid = cid))), saved)
        assertFalse("ticks" in record(repo, Nsid.FEED_ACTIVITY, uri.rkey!!), "nor does the public record get them")
    }

    @Test
    fun aNewClimbKeepsItsOtherTicksWhenItsRefusedRouteIsDiscarded() = runTest {
        val s = pds.session()
        val routes = routes(s)
        pds.failPutsOf = Nsid.FEED_ROUTE
        val added = routes.add()
        val kept = ticks.first()
        val lost = Tick(route = added.ref, result = TickResult.FLASH)
        val uri = s.activities.publish(climb.copy(ticks = listOf(kept, lost)).withVisibility(VisibilityChoice.PUBLIC))
        s.outbox.drain()
        assertEquals(null, ticksIn(repo, Nsid.FEED_ACTIVITY, uri.rkey!!), "the climb is saved, its ticks waiting for the route")

        val routeRow = s.db.outbox().pending(did.value).single { it.collection == Nsid.FEED_ROUTE }
        s.rejected.discard(routeRow.holdKey)
        RouteDiscards(routes).forget(routeRow, AtUri.of(did, Nsid.FEED_ROUTE, routeRow.rkey))
        assertEquals(0, s.outbox.drain(), "the ticks follow with nothing more to do")
        assertEquals(listOf(kept), ticksIn(repo, Nsid.FEED_ACTIVITY, uri.rkey!!))
    }

    /** A new public climb whose [ticks] wait for a route the PDS refuses, sent but for them, with [tier] for its Ticks. */
    private suspend fun waitingClimb(s: FakeAthletePds.Session, tier: String): Pair<AtUri, Tick> {
        pds.failPutsOf = Nsid.FEED_ROUTE
        val added = routes(s).add()
        val tick = Tick(route = added.ref, result = TickResult.ONSIGHT)
        val uri = s.activities.publish(climb.copy(ticks = listOf(tick)).withVisibility(ticksAt(tier)))
        s.outbox.drain()
        assertTrue("$uri" in s.db.outbox().pending(did.value, uri.rkey!!).single().payload.orEmpty(), "only the ticks wait")
        return uri to tick
    }

    /** Lets the PDS take the refused route, sends everything, and returns [tick] as stored once its route has a CID. */
    private suspend fun sendRoute(s: FakeAthletePds.Session, tick: Tick): Tick {
        pds.failPutsOf = null
        val route = s.db.outbox().pending(did.value).single { it.collection == Nsid.FEED_ROUTE }
        s.rejected.retry(route.holdKey)
        assertEquals(0, s.outbox.drain())
        return tick.copy(route = tick.route.copy(cid = Cid(pds.cidOf(record(repo, Nsid.FEED_ROUTE, tick.route.uri.rkey!!)))))
    }

    @Test
    fun hiddenTicksStayHiddenWhenTheClimbIsEditedBeforeTheirRouteIsSent() = runTest {
        val s = pds.session()
        val (uri, tick) = waitingClimb(s, Visibility.SELF)
        // Edit shows no ticks, so its choice fills Ticks in at the activity's tier.
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), VisibilityChoice.PUBLIC.capped(), ActivityChanges(gear = emptyList()))
        val stored = sendRoute(s, tick)
        assertFalse("ticks" in record(repo, Nsid.FEED_ACTIVITY, uri.rkey!!), "the public record never gets the hidden ticks")
        assertEquals(listOf(stored), ticksIn(Visibility.SELF, Nsid.FEED_ACTIVITY_DETAILS, uri.rkey!!))
    }

    @Test
    fun hiddenTicksStayHiddenWhenTheViewEditedIsOlderThanThem() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(climb.copy(ticks = ticks).withVisibility(ticksAt(Visibility.SELF)))
        s.outbox.drain()
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), VisibilityChoice.PUBLIC.capped())
        assertEquals(0, s.outbox.drain())
        assertFalse("ticks" in record(repo, Nsid.FEED_ACTIVITY, uri.rkey!!))
        assertEquals(ticks, ticksIn(Visibility.SELF, Nsid.FEED_ACTIVITY_DETAILS, uri.rkey!!))
    }

    @Test
    fun narrowingAClimbDoesNotWaitForItsRefusedRoute() = runTest {
        val s = pds.session()
        val (uri, tick) = waitingClimb(s, Visibility.PUBLIC)
        s.manager.setVisibility(view(uri, Visibility.PUBLIC), VisibilityChoice(Visibility.SELF).capped())
        s.outbox.drain()
        assertEquals(setOf(Visibility.SELF), pds.placesOf(Nsid.FEED_ACTIVITY, uri.rkey!!), "hidden while the route is still refused")

        val stored = sendRoute(s, tick)
        assertEquals(setOf(Visibility.SELF), pds.placesOf(Nsid.FEED_ACTIVITY, uri.rkey!!))
        assertEquals(listOf(stored), ticksIn(Visibility.SELF, Nsid.FEED_ACTIVITY, uri.rkey!!), "and the ticks follow it there")
    }

    @Test
    fun aTitleEditKeepsTheTicksWaitingForTheirRoute() = runTest {
        val s = pds.session()
        val (uri, tick) = waitingClimb(s, Visibility.PUBLIC)
        s.manager.edit(
            view(uri, Visibility.PUBLIC),
            ActivityEdit(title = "Left Flank, again", description = "", diveSite = null, media = emptyList()),
        )
        s.outbox.drain()
        assertEquals("Left Flank, again", record(repo, Nsid.FEED_ACTIVITY, uri.rkey!!)["title"]?.toString()?.trim('"'))
        val stored = sendRoute(s, tick)
        assertEquals(listOf(stored), ticksIn(repo, Nsid.FEED_ACTIVITY, uri.rkey!!))
    }

    @Test
    fun deletingAClimbDoesNotWaitForItsRefusedRoute() = runTest {
        val s = pds.session()
        val (uri, _) = waitingClimb(s, Visibility.PUBLIC)
        s.manager.delete(view(uri, Visibility.PUBLIC), withRecordings = false)
        s.outbox.drain()
        assertEquals(emptySet(), pds.placesOf(Nsid.FEED_ACTIVITY, uri.rkey!!))
        assertEquals(emptyList(), s.db.outbox().pending(did.value, uri.rkey!!))
    }

    @Test
    fun aDiscardedRouteIsPublishedAgainAndItsTickDroppedFromTheMove() = runTest {
        val s = pds.session()
        val routes = RouteRepository(s.clients, OutboxWriter(s.db, s.clients, Clock.System), s.outbox, Clock.System)
        val leftFlank = SiteViewBasic(uri = crag, kind = SiteKind.CRAG, name = "Left Flank")
        val uri = s.activities.publish(climb.withVisibility(VisibilityChoice.PUBLIC))
        s.outbox.drain()
        // The PDS refuses the route for good.
        pds.failPutsOf = Nsid.FEED_ROUTE
        val added = routes.publish(leftFlank, Cid("bafycrag"), "Crack Attack", ClimbingStyle.TRAD, "5.9", GradeSystem.YDS, 30)
        val kept = Tick(route = bathtub, result = TickResult.ONSIGHT)
        val lost = Tick(route = added.ref, result = TickResult.FLASH)
        s.manager.setVisibility(
            view(uri, Visibility.PUBLIC),
            VisibilityChoice.PUBLIC,
            ActivityChanges(ticks = TicksChange(listOf(kept, lost))),
        )
        s.outbox.drain()
        assertEquals(null, ticksIn(repo, Nsid.FEED_ACTIVITY, uri.rkey!!), "held while the route's write is still queued")

        // The athlete discards the route: the move then saves the ticks it can resolve.
        val routeRow = s.db.outbox().pending(did.value).single { it.collection == Nsid.FEED_ROUTE }
        s.rejected.discard(routeRow.holdKey)
        RouteDiscards(routes).forget(routeRow, AtUri.of(did, Nsid.FEED_ROUTE, routeRow.rkey))
        pds.failPutsOf = null
        assertEquals(0, s.outbox.drain())
        assertEquals(listOf(kept), ticksIn(repo, Nsid.FEED_ACTIVITY, uri.rkey!!))

        // Adding the route again writes it again, rather than handing back the discarded one.
        val again = routes.publish(leftFlank, Cid("bafycrag"), "Crack Attack", ClimbingStyle.TRAD, "5.9", GradeSystem.YDS, 30)
        assertNotEquals(added.ref.uri, again.ref.uri)
        assertEquals(setOf(repo), pds.placesOf(Nsid.FEED_ROUTE, again.ref.uri.rkey!!))
    }
}
