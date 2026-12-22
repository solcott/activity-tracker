package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.detail.ActivityDetailEvent
import io.github.solcott.activitytracker.app.detail.ActivityDetailPage
import io.github.solcott.activitytracker.app.detail.ActivityDetailPresenter
import io.github.solcott.activitytracker.app.segment.CreateSegmentScreen
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.site.CreateSiteScreen
import io.github.solcott.activitytracker.app.site.SiteScreen
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.NotRanked
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.location.LocationSample
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** The activity page's segments section (segments/segment-efforts): its efforts, in their own load that never holds up the page. */
class ActivityDetailSegmentsTest : ActivityDetailTestBase() {
    private val hill = "at://did:plc:carol/${Nsid.FEED_SEGMENT}/3kshill"
    private val bridge = "at://did:plc:carol/${Nsid.FEED_SEGMENT}/3ksbridge"

    @Suppress("LongParameterList") // The effort's fields a test sets.
    private fun effort(segment: String, name: String, offset: Int, elapsed: Int, best: Boolean, status: String = SegmentStatus.ACTIVE) =
        """{"segment":{"uri":"$segment","name":"$name","sport":"run","distanceMeters":1000,"status":"$status"},""" +
            """"activity":"$activityUri",""" +
            """"startOffset":$offset,"elapsed":$elapsed,"startedOn":"2026-09-30"${if (best) ""","best":true""" else ""}}"""

    /** Runs [block] on the page once [ready] holds for it, with its sink and the efforts it shows as "name elapsed[ PR]". */
    private suspend fun withDetail(
        navigator: FakeNavigator = FakeNavigator(screen),
        ready: (ActivityDetailPage) -> Boolean = { true },
        block: suspend ((ActivityDetailEvent) -> Unit, List<String>) -> Unit,
    ) {
        val r = repos()
        presenterTestOf({
            ActivityDetailPresenter(
                screen,
                navigator,
                r.feed,
                r.activities,
                r.profiles,
                localLikes,
                r.manager,
                r.exporter,
                r.units,
                r.suggestions,
                r.blocks,
                r.reports,
                r.segments,
                r.diveSites,
                r.groups,
                r.races,
                r.auth,
                shareLinks = TEST_SHARE_LINKS,
                bluesky = testBlueskyPosting(r.db, r.clients),
            )
        }) {
            val state = awaitUntil { s -> s.loaded()?.let(ready) == true }.page()!!
            block(
                state.eventSink,
                state.segments
                    .flatMap { it.rows }
                    .map { it.effort }
                    .map { "${it.segment.name} ${it.elapsed}${if (it.best == true) " PR" else ""}" },
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun listsTheEffortsInOrderWithTheirBest() = runTest {
        segmentsFromAppView = "[${effort(hill, "Hill", 120, 611, best = true)},${effort(bridge, "Bridge", 900, 95, best = false)}]"
        withDetail(ready = { it.segments.isNotEmpty() }) { _, shown -> assertEquals(listOf("Hill 611 PR", "Bridge 95"), shown) }
    }

    @Test
    fun noEffortsShowNoSection() = runTest {
        segmentsFromAppView = "[]"
        withDetail { _, shown -> assertTrue(shown.isEmpty()) }
    }

    @Test
    fun aFailedLoadShowsThePageWithoutTheSection() = runTest {
        segmentsFromAppView = null
        withDetail { _, shown -> assertTrue(shown.isEmpty()) }
    }

    @Test
    fun tappingAnEffortOpensItsSegment() = runTest {
        segmentsFromAppView = "[${effort(hill, "Hill", 120, 611, best = true)}]"
        val navigator = FakeNavigator(screen)
        withDetail(navigator, ready = { it.segments.isNotEmpty() }) { send, _ ->
            send(ActivityDetailEvent.SegmentOpened(AtUri(hill)))
            assertEquals(SegmentScreen(hill, board = "run"), navigator.awaitNextScreen())
        }
    }

    @Test
    fun aSegmentOpensOnTheActivitysType() = runTest {
        sport = "canoe"
        segmentsFromAppView = "[${effort(hill, "Hill", 120, 611, best = true)}]"
        val navigator = FakeNavigator(screen)
        withDetail(navigator, ready = { it.segments.isNotEmpty() }) { send, _ ->
            send(ActivityDetailEvent.SegmentOpened(AtUri(hill)))
            assertEquals(SegmentScreen(hill, board = "canoe"), navigator.awaitNextScreen())
        }
    }

    @Test
    fun anEBikeEffortOpensTheEBikeBoard() = runTest {
        sport = "ride"
        recordExtra = """"subSport":"eMountain","""
        segmentsFromAppView = "[${effort(hill, "Hill", 120, 611, best = true)}]"
        val navigator = FakeNavigator(screen)
        withDetail(navigator, ready = { it.segments.isNotEmpty() }) { send, _ ->
            send(ActivityDetailEvent.SegmentOpened(AtUri(hill), eBike = true))
            assertEquals(SegmentScreen(hill, board = "eBike"), navigator.awaitNextScreen())
        }
    }

    @Test
    fun effortsCarryTheirSegmentsStatus() = runTest {
        segmentsFromAppView = "[${effort(hill, "Hill", 120, 611, best = true, status = SegmentStatus.PROPOSED)}]"
        val r = repos()
        detail(r) {
            val loaded = awaitUntil { it.loaded()?.segments?.isNotEmpty() == true }.loaded()!!
            assertEquals(SegmentStatus.PROPOSED, loaded.segments.single().rows.single().effort.segment.status)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun effortsCarryTheirRankAndWhyTheyArentRanked() = runTest {
        val ranked = effort(hill, "Hill", 120, 611, best = true).dropLast(1) + ""","rank":2}"""
        val excluded = effort(bridge, "Bridge", 900, 95, best = true).dropLast(1) + ""","notRanked":"${NotRanked.EXCLUDED}"}"""
        segmentsFromAppView = "[$ranked,$excluded]"
        val r = repos()
        detail(r) {
            val loaded = awaitUntil { it.loaded()?.segments?.isNotEmpty() == true }.loaded()!!
            assertEquals(listOf(2, null), loaded.segments.flatMap { it.rows }.map { it.effort.rank })
            assertEquals(listOf(null, NotRanked.EXCLUDED), loaded.segments.flatMap { it.rows }.map { it.effort.notRanked })
            cancelAndIgnoreRemainingEvents()
        }
    }

    private val route =
        (0..300).map {
            LocationSample(
                51.5,
                -0.12 + it * 0.0001,
                null,
                speed = null,
                accuracy = 5.0,
                time = Instant.parse("2026-09-30T10:00:00Z") + it.seconds,
            )
        }

    /**
     * Whether the page offers Create segment once [settled] holds: by default, once the owner's track is drawn with its ends marked by
     * their privacy zones. The track and the zones load apart, and until the zones are read its ends are [RouteEnds.HIDDEN].
     */
    private suspend fun canCreate(
        settled: (ActivityDetailPage) -> Boolean = { it.route?.ends.let { ends -> ends != null && ends != RouteEnds.HIDDEN } },
    ): Boolean {
        var can = false
        detail(repos()) {
            can = awaitUntil { s -> s.loaded()?.let { it.canCreateSegment || settled(it) } == true }.loaded()!!.canCreateSegment
            cancelAndIgnoreRemainingEvents()
        }
        return can
    }

    @Test
    fun theOwnerCanCreateASegmentFromTheirOutdoorRoute() = runTest {
        author = staleAlice
        track = route
        assertTrue(canCreate())
    }

    @Test
    fun noSegmentFromSomeoneElsesIndoorOrRoutelessActivity() = runTest {
        track = route
        assertFalse(canCreate { true }, "someone else's")

        author = staleAlice
        recordExtra = """"subSport":"treadmill","""
        assertFalse(canCreate(), "indoor")

        recordExtra = ""
        track = null
        assertFalse(canCreate { true }, "no track")
    }

    @Test
    fun noSegmentWhileTheZonesCantBeRead() = runTest {
        author = staleAlice
        track = route
        failZones = true
        // The zones never arrive, so the ends stay hidden: settled once the track is drawn.
        assertFalse(canCreate { it.route?.ends != null })
    }

    @Test
    fun createSegmentOpensItsScreenAndAPublishedOneIsConfirmed() = runTest {
        author = staleAlice
        track = route
        val navigator = FakeNavigator(screen)
        val r = repos()
        withDetail(navigator, ready = { it.canCreateSegment }) { send, _ ->
            send(ActivityDetailEvent.CreateSegment)
            assertEquals(CreateSegmentScreen(activityUri), navigator.awaitNextScreen())
        }
        r.segments.markCreated(AtUri(activityUri))
        detail(r) {
            assertTrue(awaitUntil { it.loaded()?.segmentCreated == true }.loaded()!!.segmentCreated)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(emptySet(), r.segments.createdFrom.value, "said once, then forgotten when the page goes")
    }

    @Test
    fun theOwnerCanCreateADiveSiteFromADiveWithAPositionAndNoSite() = runTest {
        author = staleAlice
        sport = "dive"
        track = route.take(2)
        val navigator = FakeNavigator(screen)
        val r = repos()
        withDetail(navigator, ready = { it.canCreateDiveSite }) { send, _ ->
            send(ActivityDetailEvent.CreateDiveSite)
            assertEquals(CreateSiteScreen(activityUri), navigator.awaitNextScreen())
        }
        r.diveSites.markCreated(AtUri(activityUri))
        detail(r) {
            assertTrue(awaitUntil { it.loaded()?.diveSiteCreated == true }.loaded()!!.diveSiteCreated)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(emptySet(), r.diveSites.createdFrom.value, "said once, then forgotten when the page goes")
    }

    @Test
    fun aDiveAtALiveSiteOpensItAndOffersNoNewOne() = runTest {
        author = staleAlice
        sport = "dive"
        track = route.take(2)
        val site = "at://did:plc:carol/${Nsid.FEED_SITE}/3kshark"
        viewExtra = """"site":{"uri":"$site","kind":"dive","name":"Shark Reef","status":"active"},"""
        val navigator = FakeNavigator(screen)
        var offered: Boolean? = null
        val settled = { page: ActivityDetailPage -> page.route?.ends.let { ends -> ends != null && ends != RouteEnds.HIDDEN } }
        withDetail(navigator, ready = { page -> settled(page).also { if (it) offered = page.canCreateDiveSite } }) { send, _ ->
            send(ActivityDetailEvent.OpenDiveSite)
            assertEquals(SiteScreen(site), navigator.awaitNextScreen())
        }
        assertEquals(false, offered)
    }

    @Test
    fun anActivityAtAClubEventOpensTheEventAndItsClub() = runTest {
        val event = "at://did:plc:lonepeak/${Nsid.CALENDAR_EVENT}/3kevent1"
        viewExtra =
            """"clubEvent":{"uri":"$event","name":"Saturday dawn patrol","club":"did:plc:lonepeak","clubName":"Lone Peak Riders"},"""
        val navigator = FakeNavigator(screen)
        withDetail(navigator, ready = { it.activity.clubEvent != null }) { send, _ ->
            send(ActivityDetailEvent.OpenClubEvent)
            assertEquals(ClubEventScreen("did:plc:lonepeak", "3kevent1"), navigator.awaitNextScreen())
            send(ActivityDetailEvent.OpenClubOfEvent)
            assertEquals(ClubScreen("did:plc:lonepeak"), navigator.awaitNextScreen())
        }
    }
}
