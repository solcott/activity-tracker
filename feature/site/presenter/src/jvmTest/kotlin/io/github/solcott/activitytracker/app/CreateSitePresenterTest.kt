package io.github.solcott.activitytracker.app

import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.site.CreateSiteEvent
import io.github.solcott.activitytracker.app.site.CreateSitePresenter
import io.github.solcott.activitytracker.app.site.CreateSiteScreen
import io.github.solcott.activitytracker.app.site.CreateSiteState
import io.github.solcott.activitytracker.app.site.CreateSiteStrip
import io.github.solcott.activitytracker.app.site.CreateSiteUnavailable
import io.github.solcott.activitytracker.app.site.SiteScreen
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.PrivacyZone
import io.github.solcott.activitytracker.lexicon.app.PrivacyZonesRecord
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRecord
import io.github.solcott.activitytracker.lexicon.app.WaterSport
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.lexicon.community.CalendarLocation
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasLoaded
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest

/** A dive site's radius bounds, which the create screen keeps to. */
private val DIVE = SiteKind.boundsOf(SiteKind.DIVE)

/** Creating a dive site from one's own dive (sites/site-creation). */
class CreateSitePresenterTest : ActivityTestBase() {
    private val start = Instant.parse("2026-09-30T10:00:00Z")

    /** A shore dive's entry and exit fixes, 200 m apart, near Dahab. */
    private val fixes =
        listOf(
            LocationSample(28.5720, 34.5380, null, speed = null, accuracy = 5.0, time = start),
            LocationSample(28.5738, 34.5380, null, speed = null, accuracy = 5.0, time = start + 45.minutes),
        )

    private val createScreen = CreateSiteScreen(activityUri)

    private val existing =
        """{"uri":"at://did:plc:carol/${Nsid.FEED_SITE}/3kshark","cid":"bafysite","creator":$carol,""" +
            """"kind":"dive",""" +
            """"record":{"kind":"dive","name":"Shark Reef","lat":285720000,"lng":345380000,"radius":100,""" +
            """"source":"athlete","license":"CC0-1.0",""" +
            """"createdAt":"2026-09-01T00:00:00Z"},"status":"active"}"""

    private suspend fun create(
        navigator: FakeNavigator = FakeNavigator(createScreen),
        block: suspend app.cash.turbine.ReceiveTurbine<CreateSiteState>.(Repos) -> Unit,
    ) {
        val r = repos()
        presenterTestOf({
            CreateSitePresenter(createScreen, navigator, r.feed, r.activities, r.privacy, r.diveSites, r.sitePublisher)
        }) {
            block(r)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private suspend fun app.cash.turbine.ReceiveTurbine<CreateSiteState>.awaitReady() = awaitUntil { it.outline != null }

    private suspend fun app.cash.turbine.ReceiveTurbine<CreateSiteState>.awaitUnavailable() = awaitUntil {
        it.unavailable != null
    }
        .unavailable

    private suspend fun Repos.queuedSites(): List<SiteRecord> =
        db.outbox()
            .pending(alice.value)
            .filter { it.collection == Nsid.FEED_SITE }
            .map { AtJson.decodeFromString(SiteRecord.serializer(), it.recordJson!!) }

    private fun ownDive(site: String? = null) {
        author = staleAlice
        sport = "dive"
        track = fixes
        recordExtra = site?.let { """"dive":{"site":"$it"},""" }.orEmpty()
    }

    private fun zones(zone: PrivacyZone? = null, hideEnds: Int = 0) {
        privacyZones =
            AtJson.encodeToString(
                PrivacyZonesRecord.serializer(),
                PrivacyZonesRecord("3m3ygsw4ngk2c", zones = listOfNotNull(zone), hideEndsMeters = hideEnds),
            )
    }

    @Test
    fun anOwnDiveAtANewPlacePublishesASiteAtItsEntry() = runTest {
        ownDive()
        val navigator = FakeNavigator(createScreen)
        create(navigator) { r ->
            val ready = awaitReady()
            assertNull(ready.unavailable)
            assertEquals(DIVE.default, ready.radius)
            assertTrue(ready.namesDive, "a public dive with a public map")
            assertFalse(ready.canPublish, "no name yet")

            ready.name.edit { replace(0, length, "  Lighthouse  ") }
            awaitUntil { it.canPublish }.eventSink(CreateSiteEvent.Publish)
            navigator.awaitPop()

            val record = r.queuedSites().single()
            assertEquals("Lighthouse", record.name)
            assertEquals(285_720_000 to 345_380_000, record.lat to record.lng, "the entry, not the exit")
            assertEquals(
                CalendarLocation.Geo("28.5720000", longitude = "34.5380000", name = "Lighthouse"),
                record.location,
                "the community geo",
            )
            assertEquals(DIVE.default, record.radius)
            assertEquals("athlete" to "CC0-1.0", record.source to record.license)
            assertEquals(activityUri, record.derivedFrom?.uri?.value)
            assertEquals(setOf(AtUri(activityUri)), r.diveSites.createdFrom.value)
        }
    }

    /**
     * A kite session from a beach out over the bay and back (sites/water-spots): five fixes from home's beach, three of them 1 km out, so
     * the middle of where it spent its time is out in the bay, far from where it started and ended.
     */
    private val session =
        listOf(
            LocationSample(20.9000, -156.4300, null, speed = null, accuracy = 5.0, time = start),
            LocationSample(20.9090, -156.4300, null, speed = null, accuracy = 5.0, time = start + 20.minutes),
            LocationSample(20.9095, -156.4310, null, speed = null, accuracy = 5.0, time = start + 40.minutes),
            LocationSample(20.9090, -156.4320, null, speed = null, accuracy = 5.0, time = start + 60.minutes),
            LocationSample(20.9000, -156.4300, null, speed = null, accuracy = 5.0, time = start + 80.minutes),
        )

    private fun ownSession(sportName: String = "kiteboard", subSportName: String? = null) {
        author = staleAlice
        sport = sportName
        track = session
        recordExtra = subSportName?.let { """"subSport":"$it",""" }.orEmpty()
    }

    /** sites/water-spots: a kite session makes a surf spot at its middle, with the surf spot's radius and Kite prefilled. */
    @Test
    fun aKiteSessionPublishesASurfSpotAtItsMiddleWithKitePrefilled() = runTest {
        ownSession()
        val navigator = FakeNavigator(createScreen)
        create(navigator) { r ->
            val ready = awaitReady()
            assertNull(ready.unavailable)
            assertEquals(SiteKind.SURF, ready.kind)
            assertEquals(SiteKind.boundsOf(SiteKind.SURF).default, ready.radius)
            assertEquals(listOf(WaterSport.KITE), ready.sports)

            ready.name.edit { replace(0, length, "Kanaha") }
            awaitUntil { it.canPublish }.eventSink(CreateSiteEvent.Publish)
            navigator.awaitPop()

            val record = r.queuedSites().single()
            assertEquals(SiteKind.SURF, record.kind)
            assertEquals(209_090_000 to -1_564_300_000, record.lat to record.lng, "the median of the session's fixes")
            assertEquals("20.9090000" to "-156.4300000", record.location?.let { it.latitude to it.longitude })
            assertEquals(listOf(WaterSport.KITE), record.water?.sports)
        }
    }

    /** sites/water-spots: the break in front of home stays offerable when its middle is beyond the hidden distance of both ends. */
    @Test
    fun aBreakInFrontOfHomeIsOfferedWhenItsMiddleIsOutsideTheHiddenEnds() = runTest {
        ownSession()
        zones(hideEnds = 200)
        create { _ -> assertNull(awaitReady().unavailable) }
    }

    /** sites/water-spots: a swim spot's centre is the swim's start, so any hidden distance refuses it. */
    @Test
    fun anOpenWaterSwimsStartInTheHiddenEndsIsRefused() = runTest {
        ownSession("swim", "openWater")
        zones(hideEnds = 200)
        create { _ -> assertEquals(CreateSiteUnavailable.HiddenStart, awaitUnavailable()) }
    }

    @Test
    fun theNameStartsAsTheLogbooksSite() = runTest {
        ownDive(site = "Ras Mohammed")
        create { _ -> assertEquals("Ras Mohammed", awaitUntil { it.named }.name.text.toString()) }
    }

    @Test
    fun radiusStartsOpenAndOneStripIsOpenAtATime() = runTest {
        ownDive()
        create { _ ->
            val ready = awaitReady()
            assertEquals(CreateSiteStrip.Radius, ready.openStrip)
            ready.eventSink(CreateSiteEvent.ToggleStrip(CreateSiteStrip.Name))
            val name = awaitUntil { it.openStrip == CreateSiteStrip.Name }
            assertFalse(name.isOpen(CreateSiteStrip.Radius))
            name.eventSink(CreateSiteEvent.ToggleStrip(CreateSiteStrip.Name))
            awaitUntil { it.openStrip == null }
        }
    }

    @Test
    fun theRadiusStaysWithinItsBounds() = runTest {
        ownDive()
        create { _ ->
            val ready = awaitReady()
            ready.eventSink(CreateSiteEvent.RadiusChanged(250))
            val moved = awaitUntil { it.radius == 250 }
            assertTrue(moved.outline != ready.outline, "the map shows the new radius")
            moved.eventSink(CreateSiteEvent.RadiusChanged(5))
            awaitUntil { it.radius == DIVE.min }
            moved.eventSink(CreateSiteEvent.RadiusChanged(5_000))
            awaitUntil { it.radius == DIVE.max }
        }
    }

    @Test
    fun anOnlyMeDiveNamesNoSourceDive() = runTest {
        ownDive()
        visibility = "self"
        val navigator = FakeNavigator(createScreen)
        create(navigator) { r ->
            val ready = awaitReady()
            assertFalse(ready.namesDive)
            ready.name.edit { replace(0, length, "Canyon") }
            awaitUntil { it.canPublish }.eventSink(CreateSiteEvent.Publish)
            navigator.awaitPop()
            assertNull(r.queuedSites().single().derivedFrom)
        }
    }

    @Test
    fun aDiveAlreadyAtASiteIsntOffered() = runTest {
        ownDive()
        viewExtra = """"site":{"uri":"at://did:plc:carol/${Nsid.FEED_SITE}/3kshark","kind":"dive","name":"Shark Reef","status":"active"},"""
        create { _ -> assertEquals(CreateSiteUnavailable.AtSite, awaitUnavailable()) }
    }

    @Test
    fun anEntryInsideAPrivacyZoneIsRefused() = runTest {
        ownDive()
        zones(PrivacyZone(latitudeE7 = 285_721_000, longitudeE7 = 345_380_000, radiusMeters = 200))
        create { r ->
            assertEquals(CreateSiteUnavailable.InsideZone, awaitUnavailable())
            assertEquals(emptyList(), r.queuedSites())
        }
    }

    @Test
    fun anEntryInTheHiddenStartIsRefused() = runTest {
        ownDive()
        zones(hideEnds = 200)
        create { _ -> assertEquals(CreateSiteUnavailable.HiddenStart, awaitUnavailable()) }
    }

    @Test
    fun aDiveWithNoPositionIsRefused() = runTest {
        ownDive()
        track = null
        create { _ -> assertEquals(CreateSiteUnavailable.NoPosition, awaitUnavailable()) }
    }

    @Test
    fun aTrackThatCantBeReadSaysSoAndRetries() = runTest {
        ownDive()
        trackUnreachable = true
        create { _ ->
            val failed = awaitUntil { it.content.errorOrNull != null }
            assertEquals(UiError.Kind.LoadDivePosition, failed.loadErrorKind)
            assertEquals(DataError.Network, failed.content.errorOrNull)
            assertNull(failed.unavailable, "not taken for no position")
            trackUnreachable = false
            failed.eventSink(CreateSiteEvent.Retry)
            assertTrue(awaitReady().content.hasLoaded)
        }
    }

    @Test
    fun unreadableZonesOfferNothingUntilARetryReadsThem() = runTest {
        ownDive()
        failZones = true
        create { _ ->
            val failed = awaitUntil { it.content.errorOrNull != null }
            assertEquals(UiError.Kind.LoadPrivacyZones, failed.loadErrorKind)
            assertNull(failed.outline)
            failZones = false
            failed.eventSink(CreateSiteEvent.Retry)
            awaitReady()
        }
    }

    @Test
    fun aDuplicateIsShownAndNotPublished() = runTest {
        ownDive()
        checkDiveSite = """{"duplicates":[$existing],"remaining":9}"""
        val navigator = FakeNavigator(createScreen)
        create(navigator) { r ->
            val ready = awaitReady()
            ready.name.edit { replace(0, length, "Shark Reef again") }
            awaitUntil { it.canPublish }.eventSink(CreateSiteEvent.Publish)
            val shown = awaitUntil { it.duplicates.isNotEmpty() }
            assertEquals("Shark Reef", shown.duplicates.single().currentName)
            assertEquals(emptyList(), r.queuedSites())
            shown.eventSink(CreateSiteEvent.OpenSite(shown.duplicates.single().uri))
            assertEquals(SiteScreen("at://did:plc:carol/${Nsid.FEED_SITE}/3kshark"), navigator.awaitNextScreen())
        }
    }

    @Test
    fun noAllowanceLeftPublishesNothing() = runTest {
        ownDive()
        checkDiveSite = """{"duplicates":[],"remaining":0}"""
        create { r ->
            val ready = awaitReady()
            ready.name.edit { replace(0, length, "One more") }
            awaitUntil { it.canPublish }.eventSink(CreateSiteEvent.Publish)
            assertFalse(awaitUntil { it.limitReached }.canPublish)
            assertEquals(emptyList(), r.queuedSites())
        }
    }

    @Test
    fun aFailedCheckPublishesNothingAndCanBeRetried() = runTest {
        ownDive()
        checkDiveSite = null
        create { r ->
            val ready = awaitReady()
            ready.name.edit { replace(0, length, "Offline") }
            awaitUntil { it.canPublish }.eventSink(CreateSiteEvent.Publish)
            val failed = awaitUntil { it.actionError != null }
            assertEquals(UiError.Kind.CheckDiveSite, failed.actionError?.kind)
            assertEquals(emptyList(), r.queuedSites())
            assertTrue(failed.canPublish)
            assertTrue(failed.content.hasLoaded, "not a failed load")
        }
    }

    @Test
    fun aDoubleTapPublishesOnce() = runTest {
        ownDive()
        val gate = CompletableDeferred<Unit>()
        checkDiveSiteGate = gate
        val navigator = FakeNavigator(createScreen)
        create(navigator) { r ->
            val ready = awaitReady()
            ready.name.edit { replace(0, length, "Once") }
            val named = awaitUntil { it.canPublish }
            named.eventSink(CreateSiteEvent.Publish)
            named.eventSink(CreateSiteEvent.Publish)
            awaitUntil { it.publishing }
            gate.complete(Unit)
            navigator.awaitPop()
            assertEquals(1, checkDiveSiteRequests)
            assertEquals(1, r.queuedSites().size)
        }
    }
}
