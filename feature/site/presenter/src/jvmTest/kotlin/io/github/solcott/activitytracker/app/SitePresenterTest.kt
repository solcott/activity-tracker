package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import co.touchlab.kermit.Logger
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.amenity.AmenityCard
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.media.MediaGalleryScreen
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.names.PlaceNameEvent
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.segment.ReportEvent
import io.github.solcott.activitytracker.app.segment.SiteReportPhotosScreen
import io.github.solcott.activitytracker.app.segment.SiteReportsScreen
import io.github.solcott.activitytracker.app.site.CragRoutesScreen
import io.github.solcott.activitytracker.app.site.SiteEvent
import io.github.solcott.activitytracker.app.site.SitePhoto
import io.github.solcott.activitytracker.app.site.SitePresenter
import io.github.solcott.activitytracker.app.site.SiteRegularsEvent
import io.github.solcott.activitytracker.app.site.SiteRegularsPresenter
import io.github.solcott.activitytracker.app.site.SiteRegularsScreen
import io.github.solcott.activitytracker.app.site.SiteScreen
import io.github.solcott.activitytracker.app.site.SiteStrip
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.auth.AuthBrowser
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ClubTrailRepository
import io.github.solcott.activitytracker.data.clubs.testClubConfig
import io.github.solcott.activitytracker.data.clubs.testClubRepository
import io.github.solcott.activitytracker.data.clubs.testClubSessions
import io.github.solcott.activitytracker.data.clubs.testClubSignIns
import io.github.solcott.activitytracker.data.clubs.testClubTrailRepository
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.segments.SegmentNames
import io.github.solcott.activitytracker.data.segments.SiteReports
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.RegularsPeriod
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.SiteConditionGroup
import io.github.solcott.activitytracker.lexicon.app.SiteReportRecord
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasLoaded
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest

/** The dive site screen (dive-sites) and its Regulars board (sites/site-regulars). */
class SitePresenterTest {
    private val alice = Did("did:plc:alice")
    private val uri = "at://did:plc:carol/${Nsid.FEED_DIVE_SITE}/3ksite"
    private val screen = SiteScreen(uri)
    /** The URI the AppView answers with: another for a dive site moved to a `feed.site` (sites/site-moves). */
    private var servedUri = uri
    private var failSite = false
    private var status = "active"
    private var naming = ""
    /** The site's kind and anything a crag adds to its view (sites/crags). */
    private var kind = "dive"
    private var cragView = ""
    /** The conditions the AppView serves, as JSON; null fails the read. */
    private var conditions: String? = """{"dives":12,"medianTemperature":265,"months":[]}"""
    private var failDives = false
    /** The crag's routes the AppView serves, as JSON route views; empty for a crag without routes. */
    private var cragRoutes = emptyList<String>()
    private var styleCounts = ""
    private var failRoutes = false
    private val routesFailed = CompletableDeferred<Unit>()
    private val regularsRequested = mutableListOf<Map<String, String>>()
    private val visitsRequested = mutableListOf<Map<String, String>>()

    private fun dive(rkey: String) =
        """{"uri":"at://did:plc:bob/${Nsid.FEED_ACTIVITY}/$rkey","cid":"bafy$rkey","author":{"did":"did:plc:bob","handle":"bob.test"},""" +
            """"record":{"sport":"dive","startedAt":"2026-09-30T10:00:00Z","elapsedTime":2400,"createdAt":"2026-09-30T11:00:00Z"},""" +
            """"likeCount":0,"commentCount":0,"indexedAt":"2026-09-30T11:00:01Z","visibility":"public"}"""

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                val params = request.url.parameters
                when (request.url.encodedPath) {
                    "/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    "/xrpc/${Nsid.FEED_GET_SITE}" ->
                        if (failSite) respond("""{"error":"NotFound","message":"Dive site not found"}""", HttpStatusCode.BadRequest, json)
                        else
                            respond(
                                """{"site":{"uri":"$servedUri","cid":"bafysite",""" +
                                    """"creator":{"did":"did:plc:carol","handle":"carol.test"},""" +
                                    """"kind":"$kind",""" +
                                    """"record":{"kind":"$kind","name":"Blue Hole","lat":274920000,"lng":343850000,"radius":120,""" +
                                    """"source":"athlete",""" +
                                    """"license":"CC0-1.0","createdAt":"2026-10-01T00:00:00Z"},"status":"$status"$naming$cragView}}""",
                                headers = json,
                            )
                    "/xrpc/${Nsid.FEED_GET_SITE_CONDITIONS}" ->
                        conditions?.let { respond("""{"conditions":$it}""", headers = json) }
                            ?: respond("", HttpStatusCode.InternalServerError)
                    "/xrpc/${Nsid.FEED_GET_SITE_VISITS}" -> {
                        visitsRequested += params.entries().associate { it.key to it.value.single() }
                        val sport = params["sport"]
                        if (sport != null) respond("""{"visits":[${dive("3k$sport")}]}""", headers = json)
                        else if (failDives) respond("", HttpStatusCode.InternalServerError)
                        else if (params["cursor"] == null) respond("""{"visits":[${dive("3kd2")}],"cursor":"3kd2"}""", headers = json)
                        else respond("""{"visits":[${dive("3kd1")}]}""", headers = json)
                    }
                    "/xrpc/${Nsid.FEED_GET_SITE_REGULARS}" -> {
                        regularsRequested += params.entries().associate { it.key to it.value.single() }
                        val visits = if (params["sport"] == null) 31 else 12
                        val bob =
                            """{"rank":1,"athlete":{"did":"did:plc:bob","handle":"bob.test"},"visits":$visits,"reachedOn":"2026-10-18"}"""
                        val own = """{"rank":9,"athlete":{"did":"$alice","handle":"alice.test"},"visits":3,"reachedOn":"2026-10-20"}"""
                        respond("""{"entries":[$bob],"viewer":$own}""", headers = json)
                    }
                    "/xrpc/${Nsid.FEED_GET_CRAG_ROUTES}" -> {
                        if (failRoutes)
                            return@MockEngine respond("", HttpStatusCode.InternalServerError).also { routesFailed.complete(Unit) }
                        val shown = cragRoutes.filter { r -> params["style"]?.let { r.contains(""""style":"$it"""") } ?: true }
                        respond(
                            """{"routes":[${shown.joinToString(",")}],"styleCounts":[$styleCounts],"total":${shown.size}}""",
                            headers = json,
                        )
                    }
                    "/xrpc/${Nsid.FEED_GET_MENTION_SUGGESTIONS}" -> respond(suggestions.answer(request), headers = json)
                    "/xrpc/${Nsid.FEED_GET_PLACE_AMENITIES}" ->
                        places.placeBody()?.let { respond(it, headers = json) }
                            ?: respond("""{"error":"MethodNotImplemented"}""", HttpStatusCode.NotImplemented, json)
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    private val suggestions = FakeMentions()

    private lateinit var names: SegmentNames
    private lateinit var reports: SiteReports
    private lateinit var clubs: ClubRepository
    private lateinit var clubTrails: ClubTrailRepository
    private lateinit var clubSignIn: ClubSignIn
    private lateinit var routes: RouteRepository
    private lateinit var units: UnitsRepository
    private lateinit var mentions: OwnTextMentions
    private lateinit var amenities: AmenityRepository
    private lateinit var photoReminder: PhotoReminderSetting

    /** What's near the site (places/amenities). */
    private val places = TestAmenities()

    private suspend fun sites(): SiteRepository {
        val session = signedInTestSession(http, did = alice)
        val (db, manager, clients) = session
        photoReminder = PhotoReminderSetting(db)
        val writer = OutboxWriter(db, clients, Clock.System)
        val outbox = OutboxProcessor(db, clients, Logger)
        names = SegmentNames(clients, writer, outbox, Clock.System)
        routes = RouteRepository(clients, writer, outbox, Clock.System)
        units = UnitsRepository(testProfiles(clients), Logger, UnitSystem.Imperial)
        amenities = AmenityRepository(clients)
        val feed = FeedRepository(db, clients, LocalLikes(), Logger)
        mentions = OwnTextMentions(feed, units)
        reports = SiteReports(clients, writer, outbox, Clock.System, feed.state)
        val clubSessions = testClubSessions(db)
        clubs = testClubRepository(session, http, sessions = clubSessions)
        clubTrails = testClubTrailRepository(session, http, sessions = clubSessions)
        clubSignIn =
            ClubSignIn(
                checkNotNull(manager.restore()) { "signed in" },
                testClubSignIns(db, http, testClubConfig(), clubSessions),
                AuthBrowser {},
            )
        return SiteRepository(clients)
    }

    @Composable
    private fun present(sites: SiteRepository, navigator: Navigator = FakeNavigator(screen)) =
        SitePresenter(
            screen,
            navigator,
            sites,
            names,
            reports,
            clubs,
            clubTrails,
            clubSignIn,
            routes,
            units,
            amenities,
            Clock.System,
            photoReminder,
            mentions,
        )

    @Test
    fun aCragOffersItsClimbersAReportAndPostsIt() = runTest {
        kind = "crag"
        cragView =
            ""","viewer":{"canReport":true},"cragConditions":{"climbers":1,"tags":[],"photoCount":0,"lead":"dry",""" +
                """"leadClimbers":1,"latestAt":"2026-09-30T10:00:00Z"}"""
        val sites = sites()
        val navigator = FakeNavigator(screen)
        presenterTestOf({ present(sites, navigator) }) {
            val loaded = awaitUntil { it.reports.card != null }
            assertTrue(loaded.isCrag)
            val card = assertNotNull(loaded.reports.card)
            assertTrue(card.offersReport)
            // The card's title opens the reports, and a photo the viewer there.
            assertTrue(card.opensReports)
            loaded.reports.eventSink(ReportEvent.OpenReports)
            assertEquals(SiteReportsScreen(uri, "Blue Hole"), navigator.awaitNextScreen())
            loaded.reports.eventSink(ReportEvent.OpenPhoto(2))
            assertEquals(SiteReportPhotosScreen(uri, start = 2), navigator.awaitNextScreen())
            loaded.reports.eventSink(ReportEvent.Open)
            val open = awaitUntil { it.reports.sheet != null }
            assertEquals(SiteConditionGroup.ROCK.tags, open.reports.sheet?.surface?.map { it.value })
            assertFalse(assertNotNull(open.reports.sheet).canPost)
            // Counted against a site report's limit, not a trail report's.
            assertEquals(
                AppText.named("trail_report_note_count", AppText.whole(0), AppText.whole(SiteReportRecord.MAX_NOTE_GRAPHEMES)),
                open.reports.sheet?.noteCount,
            )
            open.reports.eventSink(ReportEvent.Toggle(SiteCondition.SEEPING))
            val chosen = awaitUntil { it.reports.sheet?.canPost == true }
            chosen.reports.eventSink(ReportEvent.Post)
            // Sent twice while the first runs: one report.
            chosen.reports.eventSink(ReportEvent.Post)
            awaitUntil { it.reports.sheet == null }
            assertEquals(1, reports.changes.value.values.single().posted.size)
            assertEquals(listOf(SiteCondition.SEEPING), reports.changes.value.values.single().posted.single().conditions)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/mentions: a report's note mentions people and places like any other text. */
    @Test
    fun aReportsNoteKeepsWhomItMentions() = runTest {
        kind = "crag"
        cragView = ""","viewer":{"canReport":true},"cragConditions":{"climbers":1,"tags":[],"photoCount":0}"""
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            awaitUntil { it.reports.card != null }.reports.eventSink(ReportEvent.Open)
            val open = awaitUntil { it.reports.sheet != null }
            open.reports.eventSink(ReportEvent.Toggle(SiteCondition.SEEPING))
            val sheet = awaitUntil { it.reports.sheet?.canPost == true }.reports.sheet!!
            typeMention(sheet.note, "Wet, says @bo", "did:plc:bob") { it.reports.sheet?.mentions }.reports.eventSink(ReportEvent.Post)
            awaitUntil { it.reports.sheet == null }
            val posted = reports.changes.value.values.single().posted.single()
            assertEquals("Wet, says @bob.test", posted.note)
            assertEquals("did:plc:bob", MentionText.of(posted.note.orEmpty(), posted.noteFacets).links.single().target)
            assertEquals(listOf(mapOf("q" to listOf("bo"))), suggestions.asked)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** sites/water-spots: two taps and a step of the water make a surf report; a second size replaces the first. */
    @Test
    fun aSurfSpotsReportTakesOneSizeAndTheWater() = runTest {
        kind = "surf"
        cragView = ""","viewer":{"canReport":true},"spotConditions":{"groups":[],"hazards":[],"reporters":0,"photoCount":0}"""
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val loaded = awaitUntil { it.reports.card != null }
            assertTrue(loaded.isSpot)
            loaded.reports.eventSink(ReportEvent.Open)
            val open = awaitUntil { it.reports.sheet != null }
            val sheet = assertNotNull(open.reports.sheet)
            assertEquals(4, sheet.groups.size, "Size, Surface, Wind and Hazards")
            assertTrue(sheet.surface.isEmpty())
            assertNotNull(sheet.water)
            assertFalse(sheet.canPost)
            open.reports.eventSink(ReportEvent.Toggle(SiteCondition.WAIST_CHEST))
            open.reports.eventSink(ReportEvent.Toggle(SiteCondition.HEAD_HIGH))
            open.reports.eventSink(ReportEvent.Toggle(SiteCondition.CLEAN))
            open.reports.eventSink(ReportEvent.WaterTemp(170))
            val chosen = awaitUntil { it.reports.sheet?.water?.tenthsCelsius == 170 }
            assertTrue(assertNotNull(chosen.reports.sheet).canPost)
            chosen.reports.eventSink(ReportEvent.Post)
            awaitUntil { it.reports.sheet == null }
            val posted = reports.changes.value.values.single().posted.single()
            assertEquals(setOf(SiteCondition.HEAD_HIGH, SiteCondition.CLEAN), posted.conditions.toSet())
            assertEquals(170, posted.waterTemp)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun route(name: String, grade: String?, rkey: String, style: String = "sport") =
        """{"uri":"at://did:plc:imp/${Nsid.FEED_ROUTE}/$rkey","cid":"bafy$rkey","creator":{"did":"did:plc:imp","handle":"imp.test"},""" +
            """"record":{"crag":{"uri":"$uri","cid":"bafysite"},"name":"$name","style":"$style","source":"osm",""" +
            """"license":"ODbL-1.0","createdAt":"2026-09-01T00:00:00Z"""" +
            (grade?.let { ""","grade":"$it","gradeSystem":"yds"""" }.orEmpty()) +
            """},"crag":{"uri":"$uri","kind":"crag","name":"Blue Hole"},"ascents":3,"climbers":3,"status":"active"}"""

    /** sites/crags: the Routes card bands the crag's first routes, offers chips with two styles, and a chip narrows it. */
    @Test
    fun aCragsRoutesCardBandsItsRoutesWithStyleChips() = runTest {
        kind = "crag"
        cragView = ""","viewer":{"canReport":false},"cragConditions":{"climbers":0,"tags":[],"photoCount":0}"""
        cragRoutes =
            listOf(route("Bathtub Mary", "5.10a", "r1"), route("Crack Attack", "5.10b", "r2", "trad"), route("Snyder", "5.11c", "r3"))
        styleCounts = """{"style":"sport","count":58},{"style":"trad","count":6}"""
        val sites = sites()
        val navigator = FakeNavigator(screen)
        presenterTestOf({ present(sites, navigator) }) {
            val loaded = awaitUntil { it.routes != null }
            val card = assertNotNull(loaded.routes)
            assertEquals(listOf("5.10", "5.11"), card.bands.map { (it.heading as AppText.Written).text })
            assertEquals(64, card.summary.all)
            assertEquals(3, card.summary.chips.size, "All, Sport 58 and Trad 6")
            loaded.eventSink(SiteEvent.RouteStyleChosen("trad"))
            val trad = awaitUntil { it.routes?.style == "trad" && it.routes?.routes?.size == 1 }
            assertEquals("Crack Attack", trad.routes?.routes?.single()?.record?.name)
            trad.eventSink(SiteEvent.OpenCragRoutes)
            assertEquals(CragRoutesScreen(uri, "Blue Hole"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A chip whose read failed keeps the card as it was, and choosing it again asks again. */
    @Test
    fun aStyleChipThatFailedAsksAgainWhenChosenAgain() = runTest {
        kind = "crag"
        cragView = ""","viewer":{"canReport":false},"cragConditions":{"climbers":0,"tags":[],"photoCount":0}"""
        cragRoutes = listOf(route("Bathtub Mary", "5.10a", "r1"), route("Crack Attack", "5.10b", "r2", "trad"))
        styleCounts = """{"style":"sport","count":58},{"style":"trad","count":6}"""
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val loaded = awaitUntil { it.routes != null }
            failRoutes = true
            loaded.eventSink(SiteEvent.RouteStyleChosen("trad"))
            routesFailed.await()
            testScheduler.advanceUntilIdle()
            assertNull(expectMostRecentItem().routes?.style)
            failRoutes = false
            loaded.eventSink(SiteEvent.RouteStyleChosen("trad"))
            awaitUntil { it.routes?.style == "trad" }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aCragWithoutRoutesHasNoRoutesCard() = runTest {
        kind = "crag"
        cragView = ""","viewer":{"canReport":false},"cragConditions":{"climbers":0,"tags":[],"photoCount":0}"""
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val loaded = awaitUntil { it.reports.card != null }
            testScheduler.advanceUntilIdle()
            // No newer state means none added the card since.
            assertNull(runCatching { expectMostRecentItem() }.getOrDefault(loaded).routes)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aCragTheViewerHasntClimbedOffersNoReport() = runTest {
        kind = "crag"
        cragView = ""","viewer":{"canReport":false},"cragConditions":{"climbers":0,"tags":[],"photoCount":0}"""
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val loaded = awaitUntil { it.reports.card != null }
            assertFalse(assertNotNull(loaded.reports.card).offersReport)
            loaded.reports.eventSink(ReportEvent.Open)
            testScheduler.runCurrent()
            assertNull(mostRecentItemOr(loaded).reports.sheet)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aDiveSiteHasNoReports() = runTest {
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val loaded = awaitUntil { it.site != null }
            assertFalse(loaded.isCrag)
            assertNull(loaded.reports.card)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun loadsTheSiteItsOutlineConditionsTopRegularAndDives() = runTest {
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val state = awaitUntil { it.site != null && it.conditions != null && it.regulars != null && it.dives.items.isNotEmpty() }
            assertEquals("Blue Hole", state.site?.currentName)
            val outline = TrackMath.decodePolyline(assertNotNull<String>(state.outline))
            assertTrue(outline.size > 40, "a circle")
            assertEquals(outline.first(), outline.last(), "closed")
            assertEquals(12, state.conditions?.dives)
            assertEquals("bob.test", state.regulars?.leader?.athlete?.handle?.value)
            assertEquals(3, state.regulars?.viewer?.visits)
            assertEquals(
                mapOf("site" to uri, "period" to RegularsPeriod.ALL_TIME, "scope" to LeaderboardScope.EVERYONE, "limit" to "1"),
                regularsRequested.single(),
            )
            assertEquals(listOf("3kd2"), state.dives.items.map { it.uri.rkey })
            assertNull(visitsRequested.first()["sport"], "every sport's")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** sites/venues: choosing a sport reads Regulars and Activities again for it, and Regulars opens narrowed to it. */
    @Test
    fun choosingAVenuesSportReloadsRegularsAndActivitiesWithIt() = runTest {
        kind = "venue"
        cragView = ""","venueSports":[{"sport":"swim","visits":3880},{"sport":"iceSkate","visits":720}]"""
        val sites = sites()
        val navigator = FakeNavigator(screen)
        presenterTestOf({ present(sites, navigator) }) {
            val first = awaitUntil { it.regulars != null && it.dives.items.isNotEmpty() }
            assertTrue(first.isVenue)
            assertEquals(listOf("swim", "iceSkate"), first.sportRows.map { it.sport })
            assertEquals(listOf(null, "swim", "iceSkate"), assertNotNull(first.sportChoice).options.map { it.value })
            assertTrue(first.sportSegmented)
            first.eventSink(SiteEvent.SportChosen("swim"))
            val swim = awaitUntil {
                it.sport == "swim" && it.regulars?.leader?.visits == 12 && it.dives.items.map { d -> d.uri.rkey } == listOf("3kswim")
            }
            assertEquals("1", regularsRequested.last { it["sport"] == "swim" }["limit"])
            assertTrue(visitsRequested.any { it["sport"] == "swim" })
            swim.eventSink(SiteEvent.SportChosen("curling"))
            swim.eventSink(SiteEvent.OpenRegulars)
            assertEquals(SiteRegularsScreen(uri, "Blue Hole", "venue", "swim"), navigator.awaitNextScreen(), "an unlisted sport is ignored")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** sites/venues: a venue with one sport lists it in Sports here and offers no choice. */
    @Test
    fun aVenueWithOneSportOffersNoChoice() = runTest {
        kind = "venue"
        cragView = ""","venueSports":[{"sport":"climb","visits":6240}]"""
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val state = awaitUntil { it.site != null }
            assertEquals(listOf("climb"), state.sportRows.map { it.sport })
            assertNull(state.sportChoice)
            assertNull(state.sport)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aProposedSiteHasNoRegularsAndFailedConditionsShowNone() = runTest {
        status = "proposed"
        conditions = null
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val state = awaitUntil { it.site != null && it.dives.items.isNotEmpty() }
            assertNull(state.regulars)
            assertNull(state.conditions)
            assertNull(state.content.errorOrNull, "the extras fail quietly")
            assertEquals(emptyList(), regularsRequested)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedLoadIsAnErrorThatRetries() = runTest {
        failSite = true
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val failed = awaitUntil { it.content.errorOrNull != null }
            assertEquals(DataError.Api(listOf("Dive site not found"), code = "NotFound"), failed.content.errorOrNull)
            failSite = false
            failed.eventSink(SiteEvent.Retry)
            assertTrue(awaitUntil { it.site != null }.content.hasLoaded)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun divesPageAndOpen() = runTest {
        val sites = sites()
        val navigator = FakeNavigator(screen)
        presenterTestOf({ present(sites, navigator) }) {
            val first = awaitUntil { it.dives.items.isNotEmpty() }
            first.eventSink(SiteEvent.LoadMoreDives)
            val both = awaitUntil { it.dives.items.size == 2 }
            assertEquals(listOf("3kd2", "3kd1"), both.dives.items.map { it.uri.rkey })
            both.eventSink(SiteEvent.OpenDive(both.dives.items.last().uri))
            assertEquals(ActivityDetailScreen("at://did:plc:bob/${Nsid.FEED_ACTIVITY}/3kd1"), navigator.awaitNextScreen())
            both.eventSink(SiteEvent.OpenRegulars)
            assertEquals(SiteRegularsScreen(uri, "Blue Hole", "dive"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedDivesPageLeavesTheSite() = runTest {
        failDives = true
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val state = awaitUntil { it.site != null && it.dives.refresh is LoadStatus.Failed }
            assertNull(state.content.errorOrNull)
            failDives = false
            state.eventSink(SiteEvent.RetryDives)
            awaitUntil { it.dives.items.isNotEmpty() }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun stripsStartClosedAndOpenOneAtATime() = runTest {
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val loaded = awaitUntil { it.site != null && it.conditions != null }
            assertNull(loaded.openStrip, "all closed on arrival")
            loaded.eventSink(SiteEvent.ToggleStrip(SiteStrip.About))
            awaitUntil { it.openStrip == SiteStrip.About }.eventSink(SiteEvent.ToggleStrip(SiteStrip.Names))
            val names = awaitUntil { it.openStrip == SiteStrip.Names }
            assertFalse(names.isOpen(SiteStrip.About), "opening Names closes About")
            names.eventSink(SiteEvent.ToggleStrip(SiteStrip.Names))
            assertNull(awaitUntil { it.openStrip == null }.openStrip)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theOpenStripIsKeptAcrossOpeningADive() = runTest {
        val sites = sites()
        val navigator = FakeNavigator(screen)
        presenterTestOf({ present(sites, navigator) }) {
            val loaded = awaitUntil { it.site != null && it.dives.items.isNotEmpty() }
            loaded.eventSink(SiteEvent.ToggleStrip(SiteStrip.Names))
            val open = awaitUntil { it.openStrip == SiteStrip.Names }
            open.eventSink(SiteEvent.OpenDive(open.dives.items.first().uri))
            navigator.awaitNextScreen()
            // Retained with the record, which the return shows again, and never saved, so a new visit starts closed.
            assertEquals(SiteStrip.Names, open.openStrip)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun tappingAPhotoOpensItInItsDivesGallery() = runTest {
        val sites = sites()
        val navigator = FakeNavigator(screen)
        presenterTestOf({ present(sites, navigator) }) {
            val loaded = awaitUntil { it.site != null && it.dives.items.isNotEmpty() }
            val photo = SitePhoto(loaded.dives.items.first().uri, index = 2, url = "https://appview.example/p.webp", alt = null)
            loaded.eventSink(SiteEvent.OpenPhoto(photo))
            assertEquals(MediaGalleryScreen(photo.dive.value, 2), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aProposalIsOfferedAndOpensTheSharedSheet() = runTest {
        naming = ""","viewer":{"canProposeName":true,"canVoteOnNames":true}"""
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val loaded = awaitUntil { it.site != null }
            assertTrue(loaded.canPropose)
            assertTrue(loaded.canVote)
            loaded.names.eventSink(PlaceNameEvent.ProposeName)
            val sheet = awaitUntil { it.names.sheet != null }.names.sheet
            assertEquals(uri, sheet?.place)
            assertEquals("Blue Hole", sheet?.currentName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aMovedSitesNamesAreKeptUnderTheUriTheAppViewAnswersWith() = runTest {
        servedUri = "at://did:plc:carol/${Nsid.FEED_SITE}/3ksite"
        naming = ""","viewer":{"canProposeName":true,"canVoteOnNames":true}"""
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val loaded = awaitUntil { it.site != null }
            assertEquals(servedUri, loaded.site?.uri?.value)
            loaded.names.eventSink(PlaceNameEvent.ProposeName)
            val sheet = awaitUntil { it.names.sheet != null }.names.sheet
            assertEquals(servedUri, sheet?.place, "not the old feed.diveSite URI the screen was opened with")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun regularsLoadTheSitesNameWhenOpenedByLink() = runTest {
        val sites = sites()
        val linked = SiteRegularsScreen(uri)
        presenterTestOf({ SiteRegularsPresenter(linked, FakeNavigator(linked), sites) }) {
            assertEquals("Blue Hole", awaitUntil { it.name.isNotEmpty() }.name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** sites/venues: a venue's board opened from its page's sport choice counts that sport's visits. */
    @Test
    fun regularsOpenedForASportAskForIt() = runTest {
        val sites = sites()
        val swim = SiteRegularsScreen(uri, "Rec Center", "venue", "swim")
        presenterTestOf({ SiteRegularsPresenter(swim, FakeNavigator(swim), sites) }) {
            awaitUntil { it.entries.items.isNotEmpty() }
            assertEquals("swim", regularsRequested.last()["sport"])
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun regularsOpenOnAllTimeEveryoneAndFollowChoices() = runTest {
        val sites = sites()
        val regulars = SiteRegularsScreen(uri, "Blue Hole")
        val navigator = FakeNavigator(regulars)
        presenterTestOf({ SiteRegularsPresenter(regulars, navigator, sites) }) {
            val first = awaitUntil { it.entries.items.isNotEmpty() }
            assertEquals(RegularsPeriod.ALL_TIME, first.period)
            assertEquals(LeaderboardScope.EVERYONE, first.scope)
            assertEquals(3, first.viewerEntry?.visits, "the viewer's own place, off the list")

            first.eventSink(SiteRegularsEvent.PeriodChanged(RegularsPeriod.THIS_YEAR))
            awaitUntil { it.period == RegularsPeriod.THIS_YEAR && it.entries.items.isNotEmpty() }
            first.eventSink(SiteRegularsEvent.ScopeChanged(LeaderboardScope.FOLLOWING))
            val following = awaitUntil { it.scope == LeaderboardScope.FOLLOWING && it.entries.items.isNotEmpty() }
            assertEquals(
                listOf(
                    RegularsPeriod.ALL_TIME to LeaderboardScope.EVERYONE,
                    RegularsPeriod.THIS_YEAR to LeaderboardScope.EVERYONE,
                    RegularsPeriod.THIS_YEAR to LeaderboardScope.FOLLOWING,
                ),
                regularsRequested.map { it["period"] to it["scope"] },
            )

            // An unknown scope or period is ignored, as on the segment boards: the choice stays and nothing more is asked for.
            first.eventSink(SiteRegularsEvent.ScopeChanged("nearby"))
            first.eventSink(SiteRegularsEvent.PeriodChanged("forever"))
            testScheduler.runCurrent()
            // The load answers on a real thread, so a last recomposition from it can land after runCurrent, as a state with a new
            // eventSink and nothing else changed. Only a different choice or board shown, or a fourth load, is the change this rules out.
            val latest = mostRecentItemOr(following)
            assertEquals(RegularsPeriod.THIS_YEAR, latest.period)
            assertEquals(LeaderboardScope.FOLLOWING, latest.scope)
            assertEquals(following.entries, latest.entries)
            assertEquals(3, regularsRequested.size)

            first.eventSink(SiteRegularsEvent.OpenAthlete(Did("did:plc:bob")))
            assertEquals(ProfileScreen("did:plc:bob"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** places/amenities, sites/site-records: a dive site's dive centres and slipway, nearest first, in "mi away". */
    @Test
    fun aDiveSitesCardListsItsDiveCentresNearestFirst() = runTest {
        kind = "dive"
        places.along =
            listOf(
                TestAmenities.view("n1", AmenityKind.DIVE_CENTRE, name = "Blue Water", away = 9_978),
                TestAmenities.view("w2", AmenityKind.SLIPWAY, away = 10_944),
                TestAmenities.view("n3", AmenityKind.DIVE_CENTRE, name = "Reef Divers", away = 11_265),
            )
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val card = assertNotNull(awaitUntil { it.amenities != null }.amenities)
            assertEquals(AmenityCard.Nearby, card.card)
            assertEquals(listOf("n1", "w2", "n3"), card.shownRows.map { it.id.substringBefore(':') })
            assertEquals(AppText.named("map_browse_mi_away"), card.rows.first().value?.unit)
            assertEquals(AppText.written("6.2"), card.rows.first().value?.value)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** sites/site-records: a crag's trailhead and car park make a Nearby card, and its Conditions card still leads. */
    @Test
    fun cragWithATrailhead() = runTest {
        kind = "crag"
        cragView =
            ""","viewer":{"canReport":true},"cragConditions":{"climbers":1,"tags":[],"photoCount":0,"lead":"dry",""" +
                """"leadClimbers":1,"latestAt":"2026-09-30T10:00:00Z"}"""
        places.along =
            listOf(
                TestAmenities.view("n1", AmenityKind.TRAILHEAD, away = 1_200),
                TestAmenities.view("w2", AmenityKind.PARKING, away = 1_350),
            )
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            val state = awaitUntil { it.amenities != null && it.site != null }
            assertEquals(AmenityCard.Nearby, state.amenities!!.card)
            assertEquals(2, state.amenities!!.total)
            assertNotNull(state.site?.cragConditions, "the Conditions card still leads")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** sites/site-records: a site with none has no card. */
    @Test
    fun aRemoteSiteHasNoNearbyCard() = runTest {
        kind = "dive"
        places.along = emptyList()
        val sites = sites()
        presenterTestOf({ present(sites) }) {
            awaitUntil { it.site != null }
            places.answered.await()
            testScheduler.runCurrent()
            assertNull(expectMostRecentItem().amenities)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
