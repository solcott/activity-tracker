package io.github.solcott.activitytracker.app

import co.touchlab.kermit.Logger
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.segment.SiteReportPhotosPresenter
import io.github.solcott.activitytracker.app.segment.SiteReportPhotosScreen
import io.github.solcott.activitytracker.app.segment.SiteReportsPresenter
import io.github.solcott.activitytracker.app.segment.SiteReportsScreen
import io.github.solcott.activitytracker.app.segment.TrailPhotosEvent
import io.github.solcott.activitytracker.app.segment.TrailPhotosState
import io.github.solcott.activitytracker.app.segment.TrailReportsEvent
import io.github.solcott.activitytracker.app.segment.TrailReportsState
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.segments.SiteReports
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.GetSiteReports
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteReportView
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.Collections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.test.runTest

/** A crag's or spot's report list and its photos (sites/crags, sites/water-spots), read from `feed.getSiteReports`. */
class SiteReportsPresenterTest {
    private val alice = Did("did:plc:alice")
    private val bob = Did("did:plc:bob")
    private val carol = Did("did:plc:carol")
    private val site = AtUri.of(Did("did:plc:importer"), Nsid.FEED_SITE, "flank")
    private val now = Clock.System.now()

    private fun report(author: Did, rkey: String, age: Duration, photos: Int = 0, tag: String = SiteCondition.SEEPING) =
        SiteReportView(
            uri = AtUri.of(author, Nsid.FEED_SITE_REPORT, rkey),
            cid = Cid("bafy$rkey"),
            site = site,
            author = ProfileViewBasic(did = author, handle = Handle("${author.value.substringAfterLast(':')}.test")),
            conditions = listOf(tag),
            images = (1..photos).map { ActivityMediaView.Image("https://cdn.test/$rkey/$it.webp") },
            indexedAt = now - age,
            current = age < 14.days,
        )

    private val alices = report(alice, "a1", 2.hours, photos = 2)
    private val bobs = report(bob, "b1", 1.days, tag = SiteCondition.CLEAN).copy(waterTemp = 160)
    private val carols = report(carol, "c1", 20.days, photos = 1)
    private val older = report(bob, "b0", 30.days)
    private val oldest = report(carol, "c0", 40.days, photos = 1)

    /** The pages the AppView answers, by cursor (null: the first). */
    private val pages =
        mapOf(
            null to GetSiteReports.Output(listOf(alices, bobs, carols), cursor = "p2"),
            "p2" to GetSiteReports.Output(listOf(older), cursor = "p3"),
            "p3" to GetSiteReports.Output(listOf(oldest)),
        )

    /** The paths of the writes sent to the PDS. */
    private val writes: MutableList<String> = Collections.synchronizedList(mutableListOf())

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                val method = request.url.encodedPath.removePrefix("/xrpc/")
                when {
                    method == "com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    method == GetSiteReports.method.nsid -> {
                        assertEquals(site.value, request.url.parameters["site"])
                        val page = pages.getValue(request.url.parameters["cursor"])
                        respond(AtJson.encodeToString(GetSiteReports.Output.serializer(), page), headers = json)
                    }
                    method.startsWith("com.atproto.repo.") -> {
                        writes += method
                        respond("""{"uri":"${alices.uri.value}","cid":"bafyrecx"}""", headers = json)
                    }
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    private val screen = SiteReportsScreen(site.value, "Left Flank")

    private suspend fun test(
        navigator: FakeNavigator = FakeNavigator(screen),
        opened: SiteReportsScreen = screen,
        block: suspend CircuitReceiveTurbine<TrailReportsState>.(SiteReports) -> Unit,
    ) =
        with(repositories()) {
            presenterTestOf({ SiteReportsPresenter(opened, navigator, reports, sites, units, moderation, blocks, Clock.System) }) {
                block(reports)
            }
        }

    private suspend fun testPhotos(
        start: Int,
        navigator: FakeNavigator = FakeNavigator(screen),
        block: suspend CircuitReceiveTurbine<TrailPhotosState>.(SiteReports) -> Unit,
    ) =
        with(repositories()) {
            val opened = SiteReportPhotosScreen(site.value, start)
            presenterTestOf({ SiteReportPhotosPresenter(opened, navigator, reports, units, moderation, blocks, Clock.System) }) {
                block(reports)
            }
        }

    private class Repositories(
        val reports: SiteReports,
        val sites: SiteRepository,
        val units: UnitsRepository,
        val moderation: ReportRepository,
        val blocks: BlockRepository,
    )

    private suspend fun repositories(): Repositories {
        val (db, _, clients) = signedInTestSession(http, did = alice)
        val feed = FeedRepository(db, clients, LocalLikes(), Logger)
        val writer = OutboxWriter(db, clients, Clock.System)
        val outbox = OutboxProcessor(db, clients, Logger)
        return Repositories(
            SiteReports(clients, writer, outbox, Clock.System, feed.state),
            SiteRepository(clients),
            UnitsRepository(testProfiles(clients), Logger, UnitSystem.Imperial),
            ReportRepository(clients),
            BlockRepository(clients, writer, outbox, feed.state, Clock.System),
        )
    }

    @Test
    fun listsNewestFirstWithTheSitesOwnTagsAndItsWater() = runTest {
        test { _ ->
            val loaded = awaitUntil { it.reports.items.isNotEmpty() }
            val rows = loaded.reports.items
            assertEquals(listOf(alices, bobs, carols).map { it.uri.value }, rows.map { it.uri })
            assertEquals(listOf(true, false, true), rows.indices.map { loaded.heading(it) != null }, "Last 14 days, then Older")
            assertEquals(listOf(AppText.named("crag_condition_seeping")), rows[0].shownTags)
            assertEquals(AppText.named("spot_condition_clean"), rows[1].shownTags.first())
            assertEquals(
                AppText.named("spot_report_water", StatText.wholeTemperature(160, UnitSystem.Imperial)),
                rows[1].shownTags.last(),
                "in the viewer's units",
            )
            assertEquals(listOf(true, false, false), rows.map { it.own })
            assertEquals("Left Flank", loaded.name)
            assertEquals(alices.uri.value, loaded.openReport)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun openedAtAReportItReadsUntilItsListedAndOpensIt() = runTest {
        test(opened = screen.copy(report = oldest.uri.value)) { _ ->
            val first = awaitUntil { it.reports.items.isNotEmpty() }
            assertEquals(5, first.reports.items.size, "nothing shows before the third page has it")
            assertEquals(oldest.uri.value, first.openReport)
            assertEquals(oldest.uri.value, first.landOn)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun openedAtAReportThatIsGoneItOpensAsUsual() = runTest {
        test(opened = screen.copy(report = "at://did:plc:bob/${Nsid.FEED_SITE_REPORT}/gone")) { _ ->
            val loaded = awaitUntil { it.reports.items.isNotEmpty() }
            assertEquals(alices.uri.value, loaded.openReport)
            assertNull(loaded.landOn)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aMentionInANoteOpensItsPage() = runTest {
        val navigator = FakeNavigator(screen)
        test(navigator) { _ ->
            awaitUntil { it.reports.items.isNotEmpty() }.eventSink(TrailReportsEvent.OpenMention(bob.value))
            assertEquals(ProfileScreen(bob.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun deletingTheViewersOwnRemovesItAtOnceAndNobodyElses() = runTest {
        test { reports ->
            val loaded = awaitUntil { it.reports.items.isNotEmpty() }
            loaded.eventSink(TrailReportsEvent.Delete(bobs.uri.value))
            loaded.eventSink(TrailReportsEvent.Delete(alices.uri.value))
            val after = awaitUntil { it.reports.items.size == 2 }
            assertEquals(listOf(bobs, carols).map { it.uri.value }, after.reports.items.map { it.uri })
            val change = assertNotNull(reports.changes.value[site.value])
            assertEquals(setOf(alices.uri.value), change.deleted)
            assertEquals(setOf("1.webp", "2.webp"), change.deletedPhotos[alices.uri.value], "which leave the site's strip")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun reportOnAnothersReportNamesThatReport() = runTest {
        test { _ ->
            awaitUntil { it.reports.items.isNotEmpty() }.eventSink(TrailReportsEvent.Report(bobs.uri.value))
            val sheet = assertNotNull(awaitUntil { it.reporting.sheet != null }.reporting.sheet)
            assertEquals(ReportTarget.TrailReport(bobs.uri, bobs.cid, bob), sheet.target)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aPhotoOpensTheViewerAtItAcrossTheList() = runTest {
        val navigator = FakeNavigator(screen)
        test(navigator) { _ ->
            awaitUntil { it.reports.items.isNotEmpty() }.eventSink(TrailReportsEvent.OpenPhoto(carols.uri.value, 1))
            assertEquals(SiteReportPhotosScreen(site.value, start = 2), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theViewerReadsOnToThePhotoOpenedPastReportsWithoutAny() = runTest {
        val navigator = FakeNavigator(screen)
        testPhotos(start = 3, navigator) { _ ->
            val shown = awaitUntil { it.pages.isNotEmpty() }
            assertEquals(4, shown.pages.size, "nothing shows before the third page has it")
            assertEquals(3, shown.index)
            assertEquals(oldest.uri.value, shown.pages[3].report)
            assertEquals(4, shown.total)
            shown.eventSink(TrailPhotosEvent.OpenReport)
            assertEquals(SiteReportsScreen(site.value, report = oldest.uri.value), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aReportDeletedMeanwhileTakesItsPhotosOutOfTheViewer() = runTest {
        testPhotos(start = 0) { reports ->
            assertEquals(alices.uri.value, awaitUntil { it.pages.isNotEmpty() }.pages[0].report)
            reports.delete(alices.uri, site)
            val after = awaitUntil { state -> state.pages.none { it.report == alices.uri.value } }
            assertEquals(carols.uri.value, after.pages[after.index].report)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSitesPhotoOffersNoSegmentAndTheViewersOwnNoMenu() = runTest {
        testPhotos(start = 0) { _ ->
            val shown = awaitUntil { it.pages.isNotEmpty() }
            assertEquals(0, shown.index)
            assertTrue(shown.pages.none { it.offersSegment })
            assertFalse(shown.pages[0].offersMenu, "alice's own")
            assertTrue(shown.pages[2].offersMenu)
            shown.eventSink(TrailPhotosEvent.Report)
            shown.eventSink(TrailPhotosEvent.Show(2))
            awaitUntil { it.index == 2 }.eventSink(TrailPhotosEvent.Report)
            val sheet = assertNotNull(awaitUntil { it.reporting.sheet != null }.reporting.sheet)
            assertEquals(ReportTarget.TrailPhoto(ReportTarget.TrailReport(carols.uri, carols.cid, carol), 1), sheet.target)
            assertTrue(writes.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
