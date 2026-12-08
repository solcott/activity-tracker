package io.github.solcott.activitytracker.app

import co.touchlab.kermit.Logger
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.segment.LevelOption
import io.github.solcott.activitytracker.app.segment.PathEvent
import io.github.solcott.activitytracker.app.segment.PathListItem
import io.github.solcott.activitytracker.app.segment.PathPresenter
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.segment.PathSort
import io.github.solcott.activitytracker.app.segment.PathState
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.segment.SortOption
import io.github.solcott.activitytracker.app.segment.SportOption
import io.github.solcott.activitytracker.app.segment.TrailPhotosScreen
import io.github.solcott.activitytracker.app.segment.TrailRating
import io.github.solcott.activitytracker.app.segment.contentOf
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.segments.TrailReports
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.OfficialPhotoView
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.OfficialTextView
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.SegmentViewBasic
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailClubView
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.TrailConditions
import io.github.solcott.activitytracker.lexicon.app.TrailSacScale
import io.github.solcott.activitytracker.lexicon.app.TrailStewardship
import io.github.solcott.activitytracker.lexicon.app.TrailWorkdayView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.uistate.ContentState
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/** The Trail page (segments/path-page): its segment groups longest first, the sport filter, and a selection shared with the map. */
class PathPresenterTest {
    private val carol = Did("did:plc:carol")
    private val start = GeoPoint(44.4759, -73.2121)

    private fun line(meters: Double, back: Boolean = false): String {
        val points = listOf(start, GeoPoint(start.lat + meters / 111_320.0, start.lng))
        return SegmentGeometry.encodePolyline(if (back) points.reversed() else points)
    }

    @Suppress("LongParameterList") // A segment's every field a test sets.
    private fun segment(rkey: String, name: String, sport: String, meters: Double, back: Boolean = false, group: String? = null) =
        SegmentView(
            AtUri.of(carol, Nsid.FEED_SEGMENT, rkey),
            cid = Cid("bafy$rkey"),
            creator = ProfileViewBasic(did = carol, handle = Handle("carol.test")),
            record =
                SegmentRecord(
                    name,
                    sport = sport,
                    line = line(meters, back),
                    source = "osm",
                    license = "ODbL-1.0",
                    createdAt = Instant.parse("2026-10-01T00:00:00Z"),
                ),
            distanceMeters = meters.toLong(),
            group = group?.let { AtUri.of(carol, Nsid.FEED_SEGMENT, it) },
        )

    private val wholeRide = segment("3kwr", "Ann's (northbound)", "ride", 5_000.0, group = "3kwr")
    private val wholeRun = segment("3kwn", "Ann's (southbound)", "run", 5_000.0, back = true, group = "3kwr")
    private val stretch = segment("3ks", "Ann's: Lot → Ridge", "run", 1_200.0)

    private val anns =
        PathView(
            AtUri.of(Did("did:plc:importer"), Nsid.FEED_PATH, "anns"),
            cid = Cid("bafyanns"),
            kind = PathKind.TRAIL,
            name = "Ann's",
            lines = listOf(line(5_000.0)),
            lengthMeters = 5_000,
            source = "osm",
            license = "ODbL-1.0",
            sports = listOf("ride", "run"),
            groupCount = 2,
        )

    // Rush: two branches, each with its whole path, a span and its section trail; a span named after the family; a lone section row.
    private val throughTheTrees = segment("ttt", "Rush › Through the Trees Trail", "ride", 4_000.0)
    private val tttSpan = segment("tttspan", "Rush › Through the Trees Trail → Canyon Hollow", "ride", 3_000.0)
    private val tttSection = segment("tttsec", "Rush - Through the Trees Trail", "ride", 1_000.0)
    private val exitStageLeft = segment("esl", "Rush › Exit Stage Left", "ride", 3_500.0)
    private val eslSection = segment("eslsec", "Rush - Exit Stage Left", "run", 900.0)
    private val familySpan = segment("famspan", "Rush → Bonneville Shoreline", "ride", 2_000.0)
    private val limelight = segment("lime", "Rush - Limelight", "ride", 800.0)
    private val rushSections =
        listOf(
            GetPath.SectionView("Through the Trees Trail", segments = listOf(tttSection.uri, throughTheTrees.uri, tttSpan.uri)),
            GetPath.SectionView("Exit Stage Left", segments = listOf(exitStageLeft.uri, eslSection.uri)),
            GetPath.SectionView("Limelight", segments = listOf(limelight.uri)),
        )
    private val rush =
        GetPath.Output(
            anns,
            segments = listOf(throughTheTrees, tttSpan, tttSection, exitStageLeft, eslSection, familySpan, limelight),
            sections = rushSections,
        )

    /** What the AppView answers. */
    private var output = GetPath.Output(anns, segments = listOf(stretch, wholeRide, wholeRun))
    /** What `getPathConditions` answers (segments/trail-reports); null answers not found, which the page shows without. */
    private var rollUp: GetPathConditions.Output? = null

    /** How many times the page asked for the path. */
    private val pathLoads = AtomicInteger()

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                when (request.url.encodedPath.removePrefix("/xrpc/")) {
                    "com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    Nsid.FEED_GET_PATH -> {
                        pathLoads.incrementAndGet()
                        respond(
                            AtJson.encodeToString(GetPath.Output.serializer(), output),
                            headers = json,
                        )
                    }
                    Nsid.FEED_GET_PATH_CONDITIONS ->
                        rollUp?.let { respond(AtJson.encodeToString(GetPathConditions.Output.serializer(), it), headers = json) }
                            ?: respond("", HttpStatusCode.NotFound)
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    private suspend fun test(screen: PathScreen, navigator: FakeNavigator, block: suspend CircuitReceiveTurbine<PathState>.() -> Unit) {
        val (db, _, clients) = signedInTestSession(http, did = Did("did:plc:alice"))
        val units = UnitsRepository(testProfiles(clients), Logger, UnitSystem.Metric)
        val feed = FeedRepository(db, clients, LocalLikes(), Logger)
        val reports =
            TrailReports(clients, OutboxWriter(db, clients, Clock.System), OutboxProcessor(db, clients, Logger), Clock.System, feed.state)
        presenterTestOf({ PathPresenter(screen, navigator, SegmentRepository(clients), units, reports, Clock.System) }, block = block)
    }

    @Test
    fun listsTheTrailsGroupsLongestFirstAndFramesIt() = runTest {
        val screen = PathScreen(anns.uri.value)
        test(screen, FakeNavigator(screen)) {
            val loaded = awaitUntil { it.path != null && it.camera != null }
            assertEquals(listOf(wholeRide.uri, stretch.uri), loaded.groups.map { it.shown.uri }, "the whole line, then the stretch")
            assertTrue(loaded.groups.first().bothWays)
            assertEquals("OpenStreetMap", loaded.credit?.let { it::class.simpleName })
            assertEquals(3, loaded.mapLines.size, "the trail's line and each group's")
            assertTrue(loaded.mapLines.first().lift, "the trail's line drawn muted under them")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/trail-ratings: each segment's line takes its own sport group's level; the muted path line is never rated. */
    @Test
    fun segmentLinesTakeTheirLevelOverAnUnratedPath() = runTest {
        val easyRide = wholeRide.copy(trail = TrailAttributes(mtbScaleImba = 1))
        val hardRun = stretch.copy(trail = TrailAttributes(sacScale = TrailSacScale.DEMANDING_MOUNTAIN_HIKING, mtbScaleImba = 1))
        output = GetPath.Output(anns.copy(trail = TrailAttributes(mtbScaleImba = 4)), segments = listOf(hardRun, easyRide, wholeRun))
        val screen = PathScreen(anns.uri.value)
        test(screen, FakeNavigator(screen)) {
            val loaded = awaitUntil { it.path != null }
            assertEquals(
                listOf(null, TrailRating.EASY, TrailRating.DIFFICULT),
                loaded.mapLines.map { it.rating },
                "the path, the ride by IMBA, the run by SAC",
            )
            assertEquals(listOf(TrailRating.EASY, TrailRating.DIFFICULT), loaded.groups.map { it.rating }, "rows agree with their lines")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/trail-attributes: the Trail page shows every scale its trail holds, whatever sport it was opened with. */
    @Test
    fun theTrailPageShowsEveryScale() = runTest {
        output =
            GetPath.Output(anns.copy(trail = TrailAttributes(sacScale = "hiking", mtbScale = 1, lit = "yes")), segments = listOf(stretch))
        val screen = PathScreen(anns.uri.value, sport = "ride")
        test(screen, FakeNavigator(screen)) {
            val rows = awaitUntil { it.path != null }.trailDetails()
            assertEquals(
                listOf("trail_detail_hiking", "trail_detail_mtb", "trail_detail_lit"),
                rows.map { (it.label as AppText.Named).name },
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/trail-attributes: a path served with no `trail` has no Trail details. */
    @Test
    fun aPathWithoutTrailAttributesHasNoTrailDetails() = runTest {
        val screen = PathScreen(anns.uri.value)
        test(screen, FakeNavigator(screen)) {
            val loaded = awaitUntil { it.path != null }
            assertTrue(loaded.trailDetails().isEmpty())
            assertFalse(loaded.offersDetails, "no Trail details line or control")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/trail-attributes: the Trail details open folded, and the control unfolds and folds them. */
    @Test
    fun trailDetailsOpenFoldedAndToggle() = runTest {
        output = GetPath.Output(anns.copy(trail = TrailAttributes(dog = "leashed", mtbScale = 1)), segments = listOf(stretch))
        val screen = PathScreen(anns.uri.value)
        test(screen, FakeNavigator(screen)) {
            val folded = awaitUntil { it.path != null }
            assertFalse(folded.detailsExpanded)
            assertTrue(folded.offersDetails)
            assertEquals(AppText.named("trail_dog_leashed"), folded.detailsSummary())
            folded.eventSink(PathEvent.ToggleDetails)
            awaitUntil { it.detailsExpanded }.eventSink(PathEvent.ToggleDetails)
            awaitUntil { !it.detailsExpanded }
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/path-media: the description opens folded and toggles; the official photo leads the viewer, before the strip's photos. */
    @Test
    fun theOfficialMediaFoldAndLeadThePhotos() = runTest {
        val photo =
            OfficialPhotoView(
                ActivityMediaView.Image("https://appview.test/img/media/x/bafkreioak", alt = "Ann's"),
                attribution = "Draper City",
                license = "CC-BY-4.0",
            )
        val text = OfficialTextView("A loop.\n\nBring water.", attribution = "Draper City", license = "CC-BY-4.0")
        output = GetPath.Output(anns.copy(description = text, photo = photo), segments = listOf(stretch))
        val screen = PathScreen(anns.uri.value)
        val navigator = FakeNavigator(screen)
        test(screen, navigator) {
            val folded = awaitUntil { it.path != null }
            assertFalse(folded.descriptionExpanded)
            assertEquals(listOf("A loop.", "Bring water."), folded.paragraphs)
            assertNull(folded.descriptionCredit, "the photo's line credits both")
            assertEquals(
                AppText.named("path_media_credit", AppText.written("Draper City"), AppText.written("CC BY 4.0")),
                folded.photoCredit?.text,
            )
            folded.eventSink(PathEvent.ToggleDescription)
            awaitUntil { it.descriptionExpanded }.eventSink(PathEvent.OpenOfficialPhoto)
            assertEquals(TrailPhotosScreen(path = anns.uri.value, official = true), navigator.awaitNextScreen())
            folded.eventSink(PathEvent.OpenPhoto(2))
            assertEquals(
                TrailPhotosScreen(path = anns.uri.value, start = 2),
                navigator.awaitNextScreen(),
                "the viewer places the official photo",
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** segments/path-media: a lone row stays under a section with media, whose description folds and whose photo leads the viewer. */
    @Test
    fun aSectionsMediaKeepItAndLeadItsPhotos() = runTest {
        val photo =
            OfficialPhotoView(
                ActivityMediaView.Image("https://appview.test/img/media/x/bafkreilime", alt = "Limelight"),
                attribution = "Draper City",
                license = "CC-BY-4.0",
            )
        val text = OfficialTextView("Downhill only.", attribution = "Draper City", license = "CC-BY-4.0")
        output =
            GetPath.Output(
                anns,
                segments = listOf(stretch),
                sections = listOf(GetPath.SectionView("Limelight", segments = listOf(stretch.uri), description = text, photo = photo)),
            )
        val screen = PathScreen(anns.uri.value)
        val navigator = FakeNavigator(screen)
        test(screen, navigator) {
            val loaded = awaitUntil { it.path != null }
            val section = loaded.shown.items.single() as PathListItem.Section
            assertEquals(1, section.rows.size, "one row, kept as a section for its media")
            assertEquals(listOf("Downhill only."), section.paragraphs)
            assertEquals(
                AppText.named("path_media_credit", AppText.written("Draper City"), AppText.written("CC BY 4.0")),
                section.photoCredit?.text,
            )
            assertFalse(loaded.isTextExpanded(section))
            loaded.eventSink(loaded.toggleTextEvent(section))
            awaitUntil { it.isTextExpanded(section) }.eventSink(loaded.openPhotoEvent(section))
            assertEquals(TrailPhotosScreen(path = anns.uri.value, section = "Limelight", official = true), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aTapSelectsThenOpensAndAClickOpens() = runTest {
        val screen = PathScreen(anns.uri.value)
        val navigator = FakeNavigator(screen)
        test(screen, navigator) {
            val loaded = awaitUntil { it.path != null }
            val stretchRow = loaded.groups.last()
            loaded.eventSink(loaded.tapRowEvent(stretchRow))
            val selected = awaitUntil { it.selected == stretch.uri }
            assertTrue(selected.isSelected(stretchRow))
            selected.eventSink(selected.tapRowEvent(stretchRow))
            assertEquals(SegmentScreen(stretch.uri.value), navigator.awaitNextScreen())
            selected.eventSink(selected.openEvent(selected.groups.first()))
            assertEquals(SegmentScreen(wholeRide.uri.value), navigator.awaitNextScreen())
            selected.eventSink(selected.selectEvent(null))
            awaitUntil { it.selected == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun opensOnTheBrowseSportAndAnySportCanBeChosen() = runTest {
        val screen = PathScreen(anns.uri.value, sport = "ride")
        test(screen, FakeNavigator(screen)) {
            val ride = awaitUntil { it.path != null }
            assertEquals(listOf(null, "ride", "run"), ride.sportOptions.map { it.sport }, "All, then the path's sport groups")
            assertEquals(listOf(false, true, false), ride.sportOptions.map { ride.isChosen(it) })
            assertEquals(listOf(wholeRide.uri), ride.groups.map { it.shown.uri }, "only the ride group")
            ride.eventSink(ride.sportEvent(SportOption("run")))
            val run = awaitUntil { it.sport == "run" }
            assertEquals(listOf(wholeRun.uri, stretch.uri), run.groups.map { it.shown.uri })
            run.eventSink(run.sportEvent(SportOption(null)))
            val all = awaitUntil { it.sport == null && it.groups.size == 2 }
            assertEquals(listOf(wholeRide.uri, stretch.uri), all.groups.map { it.shown.uri })
            assertEquals(1, pathLoads.get(), "choosing a sport regroups what loaded")
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun rated(segment: SegmentView, imba: Int) = segment.copy(trail = TrailAttributes(mtbScaleImba = imba))

    /** Four ride rows on Ann's, so the search and filters show: Easy, Intermediate, Difficult and an unrated one. */
    private val ratedRides =
        listOf(
            rated(segment("r1", "Ann's: Lot → Ridge", "ride", 1_200.0), 1),
            rated(segment("r2", "Ann's: Ridge → Summit", "ride", 2_400.0), 2),
            rated(segment("r3", "Ann's: Summit Drop", "ride", 3_600.0), 3),
            segment("r4", "Carol's Loop", "ride", 800.0),
        )

    @Test
    fun aFilterNarrowsTheRowsAndLinesAndDropsAHiddenSelection() = runTest {
        output = GetPath.Output(anns, segments = ratedRides)
        val screen = PathScreen(anns.uri.value, sport = "ride")
        test(screen, FakeNavigator(screen)) {
            val loaded = awaitUntil { it.path != null && it.groups.size == 4 }
            assertTrue(loaded.searchable)
            assertEquals(
                listOf(TrailRating.EASY, TrailRating.INTERMEDIATE, TrailRating.DIFFICULT, null),
                loaded.levels.map { it.rating },
            )
            loaded.eventSink(loaded.selectEvent(ratedRides[0].uri.value))
            val selected = awaitUntil { it.selected == ratedRides[0].uri }
            selected.eventSink(selected.levelEvent(LevelOption(TrailRating.INTERMEDIATE)))
            val blue = awaitUntil { it.groups.size == 1 && it.selected == null }
            assertEquals(listOf(ratedRides[1].uri), blue.groups.map { it.shown.uri })
            assertEquals(2, blue.mapLines.size, "the path's line and the one row's")
            assertTrue(blue.filtersActive)
            blue.eventSink(PathEvent.ClearFilters)
            awaitUntil { it.groups.size == 4 && !it.filtersActive }
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Ann's profile (segments/path-profile): its one piece, with each rated ride's stretch along it, end to end. */
    private val annsProfile =
        GetPath.PathProfile(
            pieces = listOf(GetPath.PieceProfile(0, heights = List(101) { 15_000 + it * 20 }, lengthMeters = 5_000, maxGrade = 40)),
            gain = 200,
            loss = 0,
            spans =
                listOf(
                    GetPath.SegmentSpan(ratedRides[0].uri, piece = 0, startMeters = 0, endMeters = 1_200),
                    GetPath.SegmentSpan(ratedRides[1].uri, piece = 0, startMeters = 1_200, endMeters = 3_600),
                    GetPath.SegmentSpan(ratedRides[2].uri, piece = 0, startMeters = 1_400, endMeters = 5_000),
                ),
        )

    @Test
    fun theProfilesStretchesFollowTheFiltersAndTheSelection() = runTest {
        output = GetPath.Output(anns, segments = ratedRides, profile = annsProfile)
        val screen = PathScreen(anns.uri.value, sport = "ride")
        test(screen, FakeNavigator(screen)) {
            val loaded = awaitUntil { it.path != null && it.profileChart != null }
            assertEquals(3, loaded.profileChart?.spanCount, "the unrated loop has no span")
            assertEquals(null, loaded.profileChart?.selectedSpan)
            assertTrue(loaded.summary(UnitSystem.Metric).toString().contains("path_climb_up"), "the summary says how much it climbs")

            loaded.eventSink(loaded.selectEvent(ratedRides[1].uri.value))
            val selected = awaitUntil { it.selected == ratedRides[1].uri && it.profileChart?.selectedSpan != null }
            assertEquals(TrailRating.INTERMEDIATE, selected.profileChart?.selectedSpan?.rating)
            val base = selected.profileBase

            selected.eventSink(selected.sortEvent(SortOption(PathSort.Name)))
            val sorted = awaitUntil { it.filter.sort == PathSort.Name }
            assertEquals(selected.profileChart?.spans, sorted.profileChart?.spans, "sorting changes no stretch")
            assertTrue(base === sorted.profileBase, "nor the chart under them")

            sorted.eventSink(sorted.levelEvent(LevelOption(TrailRating.DIFFICULT)))
            val black = awaitUntil { it.groups.size == 1 }
            assertEquals(1, black.profileChart?.spanCount, "only the Difficult row's stretch")
            assertEquals(null, black.profileChart?.selectedSpan, "the hidden selection is no longer shaded")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun noProfileNoChart() = runTest {
        output = GetPath.Output(anns, segments = ratedRides)
        val screen = PathScreen(anns.uri.value, sport = "ride")
        test(screen, FakeNavigator(screen)) {
            val loaded = awaitUntil { it.path != null && it.groups.size == 4 }
            assertEquals(null, loaded.profileChart)
            assertEquals(null, loaded.profile)
            assertTrue(!loaded.summary(UnitSystem.Metric).toString().contains("path_climb_up"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theSearchNarrowsAndNothingMatchingIsNotEmpty() = runTest {
        output = GetPath.Output(anns, segments = ratedRides)
        val screen = PathScreen(anns.uri.value, sport = "ride")
        test(screen, FakeNavigator(screen)) {
            val loaded = awaitUntil { it.path != null && it.groups.size == 4 }
            loaded.query.edit { replace(0, length, "SUMMIT") }
            val found = awaitUntil { it.groups.size == 2 }
            assertEquals(listOf(ratedRides[2].uri, ratedRides[1].uri), found.groups.map { it.shown.uri })
            found.query.edit { replace(0, length, "nowhere") }
            val none = awaitUntil { it.groups.isEmpty() }
            assertTrue(none.noMatches)
            assertFalse(none.empty)
            none.eventSink(PathEvent.ClearFilters)
            val cleared = awaitUntil { it.groups.size == 4 }
            assertEquals("", cleared.query.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun switchingSportDropsALevelNoRowHas() = runTest {
        output =
            GetPath.Output(
                anns,
                segments =
                    ratedRides +
                        segment("h1", "Ann's Hike", "hike", 1_000.0).copy(trail = TrailAttributes(sacScale = TrailSacScale.HIKING)),
            )
        val screen = PathScreen(anns.uri.value, sport = "ride")
        test(screen, FakeNavigator(screen)) {
            val loaded = awaitUntil { it.path != null && it.groups.size == 4 }
            loaded.eventSink(loaded.levelEvent(LevelOption(TrailRating.DIFFICULT)))
            val black = awaitUntil { it.groups.size == 1 }
            black.eventSink(black.sportEvent(SportOption("hike")))
            val hike = awaitUntil { it.sport == "hike" && it.groups.size == 1 && !it.filtersActive }
            assertEquals("Ann's Hike", hike.groups.single().shown.currentName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun names(items: List<PathListItem>): List<String> = items.map { item ->
        when (item) {
            is PathListItem.Group -> item.group.shown.currentName
            is PathListItem.Section -> "[${item.name}: ${item.rows.joinToString { it.shown.currentName }}]"
        }
    }

    @Test
    fun aServedLeaderReachesItsSegmentsRow() {
        fun entry(rank: Int, elapsed: Long) =
            LeaderboardEntry(
                rank,
                athlete = ProfileViewBasic(did = carol, handle = Handle("carol.test")),
                effort =
                    EffortView(
                        SegmentViewBasic(stretch.uri, name = "Stretch", sport = "ride", distanceMeters = 2_100),
                        activity = stretch.uri,
                        startOffset = 0,
                        elapsed = elapsed,
                        startedOn = "2026-10-06",
                    ),
            )
        val leader = GetPath.SegmentLeader(stretch.uri, board = "ride", leader = entry(1, 768), viewer = entry(12, 842))
        val content = contentOf(output.copy(leaders = listOf(leader)), sport = null)
        val row = content.groups.single { it.shown.uri == stretch.uri }
        assertEquals(leader, content.leaderOf(row))
        assertEquals(listOf(null), content.groups.filter { it !== row }.map(content::leaderOf).distinct(), "the others have none")
    }

    @Test
    fun aSectionsRowsFoldUnderItLongestFirstAndALoneOneStaysARow() {
        val content = contentOf(rush, sport = null)
        assertEquals(
            listOf(
                "[Through the Trees Trail: Rush › Through the Trees Trail, Rush › Through the Trees Trail → Canyon Hollow, " +
                    "Rush - Through the Trees Trail]",
                "[Exit Stage Left: Rush › Exit Stage Left, Rush - Exit Stage Left]",
                "Rush → Bonneville Shoreline",
                "Rush - Limelight",
            ),
            names(content.items),
            "by each section's longest row; a section of one row is that row",
        )
        val ttt = content.items.first() as PathListItem.Section
        assertEquals(throughTheTrees.uri, ttt.summary.shown.uri, "it reads as its longest row")
        assertEquals(listOf("ride", "run"), (content.items[1] as PathListItem.Section).summary.sports)
        assertEquals(7, content.groups.size, "the map still holds every row")
        assertEquals(
            names(contentOf(output, null).items),
            contentOf(output, null).groups.map { it.shown.currentName },
            "no sections, plain rows",
        )
    }

    @Test
    fun theSportFilterLeavesASectionOfOneAsARow() {
        assertEquals(
            listOf(
                "[Through the Trees Trail: Rush › Through the Trees Trail, Rush › Through the Trees Trail → Canyon Hollow, " +
                    "Rush - Through the Trees Trail]",
                "Rush › Exit Stage Left",
                "Rush → Bonneville Shoreline",
                "Rush - Limelight",
            ),
            names(contentOf(rush, sport = "ride").items),
        )
    }

    @Test
    fun sectionsOpenExpandedCollapseAndASelectedLineExpandsItsSection() = runTest {
        output = rush
        val screen = PathScreen(anns.uri.value)
        test(screen, FakeNavigator(screen)) {
            val loaded = awaitUntil { it.path != null }
            assertTrue(loaded.sections.all(loaded::isExpanded), "expanded when loaded")
            assertTrue(loaded.offersAllSections && loaded.allSectionsExpanded)
            loaded.eventSink(loaded.allSectionsEvent)
            val folded = awaitUntil { it.sections.none(it::isExpanded) }
            assertTrue(!folded.allSectionsExpanded, "the control now expands them")
            folded.eventSink(folded.toggleEvent(folded.sections.first()))
            val one = awaitUntil { it.isExpanded(it.sections.first()) }
            assertTrue(!one.isExpanded(one.sections.last()) && !one.allSectionsExpanded)
            one.eventSink(one.selectEvent(eslSection.uri.value))
            val revealed = awaitUntil { it.selected == eslSection.uri }
            assertTrue(revealed.isExpanded(revealed.sections.last()), "selecting a line in a collapsed section expands it")
            assertTrue(revealed.allSectionsExpanded)
            revealed.eventSink(PathEvent.SetAllSections(expanded = false))
            awaitUntil { it.sections.none(it::isExpanded) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun oneSectionOffersNoAllSectionsControl() {
        val single = rush.copy(sections = rushSections.take(1))
        val state = PathState(ContentState(contentOf(single, null)))
        assertEquals(1, state.sections.size)
        assertTrue(!state.offersAllSections)
    }

    /** segments/trail-reports: the Trail page lists its segments' conditions, closed first, and marks a closed line on its map. */
    @Test
    fun conditionsListClosedFirstAndMarkTheMap() = runTest {
        fun conditions(lead: String) =
            TrailConditions(lead = lead, leadRiders = 1, riders = 1, latestAt = Clock.System.now(), tags = emptyList(), photoCount = 0)
        rollUp =
            GetPathConditions.Output(
                segments =
                    listOf(
                        GetPathConditions.SegmentConditions(
                            stretch.uri,
                            name = stretch.currentName,
                            conditions = conditions(TrailCondition.CLOSED),
                        ),
                        GetPathConditions.SegmentConditions(
                            wholeRide.uri,
                            name = wholeRide.currentName,
                            conditions = conditions(TrailCondition.MUDDY),
                        ),
                    ),
                segmentCount = 3,
                photoCount = 0,
            )
        val screen = PathScreen(anns.uri.value)
        test(screen, FakeNavigator(screen)) {
            val loaded = awaitUntil { it.path != null && it.conditions != null }
            assertEquals(listOf(stretch.uri.value, wholeRide.uri.value), loaded.conditions!!.segments.map { it.uri })
            assertNotNull(loaded.conditions!!.closedLine(stretch.uri.value))
            assertEquals(listOf(stretch.uri.value), loaded.mapLines.filter { it.closed }.map { it.uri })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * segments/official-trail-status: the trail's own official status heads its card, and an officially closed segment is Closed on the
     * map.
     */
    @Test
    fun anOfficialClosureHeadsTheCardAndMarksTheMap() = runTest {
        val closed = OfficialStatus(OfficialTrailState.CLOSED, checkedAt = Clock.System.now(), source = "Draper City")
        output = GetPath.Output(anns.copy(officialStatus = closed), segments = listOf(stretch, wholeRide, wholeRun))
        rollUp =
            GetPathConditions.Output(
                segments =
                    listOf(
                        GetPathConditions.SegmentConditions(
                            stretch.uri,
                            name = stretch.currentName,
                            conditions = TrailConditions(riders = 0, tags = emptyList(), photoCount = 0),
                            officialStatus = closed,
                        ),
                    ),
                segmentCount = 3,
                photoCount = 0,
            )
        val screen = PathScreen(anns.uri.value)
        test(screen, FakeNavigator(screen)) {
            val loaded = awaitUntil { it.path != null && it.conditions?.official != null }
            assertTrue(loaded.conditions!!.official!!.closed)
            assertNotNull(loaded.conditions!!.closedLine(stretch.uri.value))
            assertEquals(listOf(stretch.uri.value), loaded.mapLines.filter { it.closed }.map { it.uri })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * segments/trail-updates: a stewarded trail's card leads with its steward's word even while no segment has reports, the steward line
     * opens the club, and the work day opens its event.
     */
    @Test
    fun aStewardsWordMakesTheCardWithoutReports() = runTest {
        val club =
            TrailClubView(
                Did("did:plc:draper"),
                handle = Handle("drapertrails.org"),
                displayName = "Draper Trail Alliance",
                domain = Handle("drapertrails.org"),
            )
        val update = AtUri("at://did:plc:draper/${Nsid.CLUB_TRAIL_UPDATE}/3k")
        val stewardship =
            TrailStewardship(club, status = StewardStatus(OfficialTrailState.CLOSED, setAt = Clock.System.now() - 1.days, update = update))
        val event = AtUri("at://did:plc:draper/${Nsid.CALENDAR_EVENT}/3kwork")
        val workday =
            TrailWorkdayView(
                event,
                club = club,
                name = "Bridge approach",
                startsAt = Clock.System.now() + 6.days,
                timeZone = "America/Denver",
                goingCount = 9,
            )
        output =
            GetPath.Output(anns.copy(stewardship = stewardship, nextWorkday = workday), segments = listOf(stretch, wholeRide, wholeRun))
        rollUp = null
        val screen = PathScreen(anns.uri.value)
        val navigator = FakeNavigator(screen)
        test(screen, navigator) {
            val loaded = awaitUntil { it.path != null && it.conditions != null }
            val steward = assertNotNull(loaded.conditions!!.steward)
            assertEquals(1, steward.lines.size)
            assertTrue(steward.lines.single().closed)
            assertNotNull(steward.workday)
            assertEquals("did:plc:draper", loaded.steward?.club)
            loaded.eventSink(PathEvent.OpenClub("did:plc:draper"))
            assertEquals(ClubScreen("did:plc:draper"), navigator.awaitNextScreen())
            loaded.eventSink(PathEvent.OpenWorkday(event.value))
            assertEquals(ClubEventScreen("did:plc:draper", "3kwork"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
