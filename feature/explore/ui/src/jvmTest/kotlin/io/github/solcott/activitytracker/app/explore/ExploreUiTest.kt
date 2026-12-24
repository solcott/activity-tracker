package io.github.solcott.activitytracker.app.explore

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import io.github.solcott.activitytracker.app.browse.MapBrowseEvent
import io.github.solcott.activitytracker.app.browse.NameScope
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentRecord
import io.github.solcott.activitytracker.app.segment.BrowseRow
import io.github.solcott.activitytracker.app.segment.BrowseSport
import io.github.solcott.activitytracker.app.segment.RiverSamples
import io.github.solcott.activitytracker.app.segment.SegmentGroupRow
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Explore (places/explore): the map under its search, chips and places, on a phone's sheet and a wide window's panel. */
@OptIn(ExperimentalTestApi::class)
class ExploreUiTest {
    private val events = mutableListOf<ExploreEvent>()
    private val browseEvents = mutableListOf<MapBrowseEvent>()

    private fun ExploreState.listening() = copy(browse = browse.copy(eventSink = { browseEvents += it }), eventSink = { events += it })

    /** [state] in [platform]'s look; [width] null for the test's own window, wide enough for the panel. */
    private fun ComposeUiTest.show(
        state: ExploreState,
        platform: UiPlatform = UiPlatform.Android,
        width: WindowWidth? = WindowWidth.Compact,
        units: UnitSystem = UnitSystem.Metric,
    ) = setContent { AppPreview(platform = platform, width = width, units = units) { ExploreUi(state.listening()) } }

    private fun ComposeUiTest.showWide(state: ExploreState) = show(state, UiPlatform.Desktop, width = null)

    /** The list row named [name], not the card's title. */
    private fun ComposeUiTest.row(name: String) = onNode(hasText(name) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))

    private val inCard = hasAnyAncestor(hasTestTag(TestTags.BROWSE_SELECTION))

    private fun hasClickLabel(label: String) =
        SemanticsMatcher("click label $label") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }

    @Test
    fun anAreaListsEveryKindOfPlaceAndAClickOpensOne() = runComposeUiTest {
        showWide(ExploreSamples.loaded)
        onNodeWithText("In this area · 8").assertExists()
        listOf("Ridge Trail", "General Butler", "Pine St", "Queen City Climbing").forEach { row(it).assertExists() }
        row("General Butler").performClick()
        assertEquals(ExploreEvent.Open(ExploreSamples.wreck.place.key), events.last())
        row("Ridge Trail").performClick()
        assertEquals(ExploreEvent.Open(ExploreSamples.ridge.place.key), events.last())
    }

    @Test
    fun onAPhoneATapChoosesARow() = runComposeUiTest {
        show(ExploreSamples.loaded)
        row("Ridge Trail").assertIsNotSelected().assert(hasClickLabel("Show on map")).performClick()
        assertEquals(ExploreEvent.TapRow(ExploreSamples.ridge.place.key), events.last())
    }

    @Test
    fun theKindChipsChooseOneKind() = runComposeUiTest {
        show(ExploreSamples.diveSites)
        onNodeWithText("Dive sites").assertIsSelected()
        onNodeWithText("All").assertIsNotSelected().performClick()
        assertEquals(ExploreEvent.KindChanged(null), events.last())
        onNodeWithText("Venues").performScrollTo().performClick()
        assertEquals(ExploreEvent.KindChanged(ExploreKind.VENUES), events.last())
        onNodeWithText("Sport").assertDoesNotExist()
    }

    @Test
    fun trailsOfferTheirSportAsAMenu() = runComposeUiTest {
        show(ExploreSamples.paved)
        onNodeWithText("In this area · 1").assertExists()
        onNode(hasContentDescription("Surface: Paved")).assertExists()
        onNodeWithText("Sport").performClick()
        onNodeWithText("Ride").performClick()
        assertEquals(ExploreEvent.SportChanged(BrowseSport.RIDE), events.last())
    }

    @Test
    fun onlyAWideWindowHasThePanel() = runComposeUiTest {
        var width by mutableStateOf<WindowWidth?>(null)
        setContent { AppPreview(platform = UiPlatform.Desktop, width = width) { ExploreUi(ExploreSamples.loaded) } }
        onNodeWithTag(TestTags.EXPLORE_PANEL).assertExists()
        listOf(WindowWidth.Medium, WindowWidth.Compact).forEach {
            width = it
            onNodeWithTag(TestTags.EXPLORE_PANEL).assertDoesNotExist()
            row("Ridge Trail").assertExists()
        }
    }

    @Test
    fun aChosenPlacesCardTakesTheListsPlaceOnAPhone() = runComposeUiTest {
        show(ExploreSamples.selectedTrail)
        onNodeWithTag(TestTags.BROWSE_SELECTION).assertIsDisplayed()
        listOf("Ann's", "Length", "Away").forEach { onNode(inCard and hasText(it)).assertExists() }
        onNodeWithText("Open trail").performClick()
        assertEquals(ExploreEvent.Open(ExploreSamples.anns.place.key), events.last())
        onNodeWithContentDescription("Clear selection").performClick()
        assertEquals(MapBrowseEvent.Select(null), browseEvents.last())
    }

    private fun ComposeUiTest.pullCard(down: Dp) =
        onNodeWithTag(TestTags.BROWSE_SELECTION).performTouchInput {
            swipe(center, center + Offset(0f, down.toPx()), durationMillis = 800)
        }

    @Test
    fun pullingTheCardDownClosesIt() = runComposeUiTest {
        show(ExploreSamples.selectedTrail)
        // A nudge springs back.
        pullCard(24.dp)
        waitForIdle()
        assertTrue(MapBrowseEvent.Select(null) !in browseEvents)
        pullCard(120.dp)
        waitForIdle()
        assertEquals(MapBrowseEvent.Select(null), browseEvents.last())
    }

    @Test
    fun aPhoneOnItsSideListsBesideTheMapAndItsCardTakesTheListsPlace() = runComposeUiTest {
        var state by mutableStateOf(ExploreSamples.loaded)
        setContent {
            Box(Modifier.requiredSize(740.dp, 360.dp)) {
                AppPreview(platform = UiPlatform.Android, width = null) { ExploreUi(state.listening()) }
            }
        }
        onNodeWithTag(TestTags.EXPLORE_PANEL).assertDoesNotExist()
        onNodeWithTag(TestTags.EXPLORE_SIDE).assertWidthIsAtLeast(360.dp)
        onNodeWithText("In this area · 8").assertIsDisplayed()
        row("Ridge Trail").assertExists()
        state = ExploreSamples.selectedSite
        waitForIdle()
        onNode(inCard and hasText("General Butler")).assertIsDisplayed()
        onNodeWithText("In this area · 8").assertDoesNotExist()
        onNodeWithText("Open dive site").assertIsDisplayed()
    }

    @Test
    fun theHeadingGivesNoNumberUntilTheAreaHasLoaded() = runComposeUiTest {
        show(ExploreSamples.all.getValue(SampleKind.LOADING))
        onNodeWithText("In this area").assertExists()
        onNodeWithText("In this area · 0").assertDoesNotExist()
    }

    @Test
    fun aChosenPlacesCardFloatsBesideTheWideWindowsList() = runComposeUiTest {
        showWide(ExploreSamples.selectedSite)
        row("General Butler").assertIsSelected()
        onNode(inCard and hasText("General Butler")).assertIsDisplayed()
        onNodeWithText("Open dive site").performClick()
        assertEquals(ExploreEvent.Open(ExploreSamples.wreck.place.key), events.last())
    }

    @Test
    fun theCardStaysWhenTheListNoLongerHasItsPlace() = runComposeUiTest {
        showWide(ExploreSamples.selectedOffTheMap)
        onNodeWithText("In this area · 1").assertExists()
        onNode(inCard and hasText("Ann's")).assertExists()
    }

    @Test
    fun withNothingChosenThereIsNoCard() = runComposeUiTest {
        show(ExploreSamples.loaded)
        onNodeWithTag(TestTags.BROWSE_SELECTION).assertDoesNotExist()
    }

    @Test
    fun theMapMarksItsSites() = runComposeUiTest {
        show(ExploreSamples.loaded)
        val sites = ExploreSamples.places.count { it.place is ExplorePlace.Site }
        assertEquals(sites, onAllNodes(hasTestTag(TestTags.PLACE_MAP_MARK), useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun recenterSendsItsEvent() = runComposeUiTest {
        show(ExploreSamples.loaded)
        onNodeWithContentDescription("Recenter on your location").performClick()
        assertEquals(MapBrowseEvent.Recenter, browseEvents.last())
    }

    @Test
    fun withoutLocationThereIsNoRecenter() = runComposeUiTest {
        show(ExploreSamples.loaded.let { it.copy(browse = it.browse.copy(offersRecenter = false)) })
        onNodeWithContentDescription("Recenter on your location").assertDoesNotExist()
    }

    @Test
    fun aMouseOverARowMarksItWithoutChoosingIt() = runComposeUiTest {
        var marked = Color.Unspecified
        setContent {
            AppPreview(platform = UiPlatform.Desktop, width = null) {
                marked = MaterialTheme.colorScheme.secondaryContainer
                ExploreUi(ExploreSamples.loaded.listening())
            }
        }
        val ridge = row("Ridge Trail")
        val plain = ridge.edgeColor()
        assertTrue(plain.distanceTo(marked) > MARK_TOLERANCE, "not marked before the pointer comes")

        // Material's own hover layer tints whatever the row draws, so the marked background shows a shade darker.
        ridge.performMouseInput { enter(center) }
        val hovering = ridge.edgeColor()
        assertTrue(hovering.distanceTo(marked) < hovering.distanceTo(plain), "marked while the pointer is over it, was $hovering")
        ridge.assertIsNotSelected()
        assertTrue(events.isEmpty() && browseEvents.none { it is MapBrowseEvent.Select }, "hovering sends nothing")

        ridge.performMouseInput { exit(Offset(-10f, -10f)) }
        assertEquals(plain, ridge.edgeColor(), "unmarked once it leaves")
    }

    /** The colour just inside a row's start edge, halfway down, where only its background is drawn (its corners are rounded). */
    private fun SemanticsNodeInteraction.edgeColor(): Color = captureToImage().toPixelMap().let { it[2, it.height / 2] }

    private fun Color.distanceTo(other: Color): Float = abs(red - other.red) + abs(green - other.green) + abs(blue - other.blue)

    @Test
    fun zoomedOutItAsksToZoomIn() = runComposeUiTest {
        show(ExploreSamples.tooWide)
        onNodeWithText("Zoom in to see places").assertExists()
    }

    @Test
    fun withNowhereToOpenItAsksTheAthlete() = runComposeUiTest {
        show(ExploreSamples.nowhere)
        onNodeWithText("Move the map to a place, or search by name.").assertExists()
    }

    @Test
    fun aKindWithNoneHereSaysSo() = runComposeUiTest {
        show(ExploreSamples.noCrags)
        onNodeWithText("No crags here yet").assertExists()
    }

    @Test
    fun nameResultsSayWhereTheyLookInAChip() = runComposeUiTest {
        show(ExploreSamples.nameResults)
        onNodeWithText("Hogback Climb").assertExists()
        onNodeWithText("away", substring = true).assertDoesNotExist()
        onNodeWithText("Everywhere").assertDoesNotExist()
        onNodeWithText("This area").performClick()
        onNodeWithText("Everywhere").performClick()
        assertEquals(MapBrowseEvent.ScopeChanged(NameScope.Everywhere), browseEvents.last())
    }

    @Test
    fun browsingOffersNoScope() = runComposeUiTest {
        show(ExploreSamples.loaded)
        onNodeWithText("This area").assertDoesNotExist()
    }

    @Test
    fun aNameFindsPlacesOfEveryKind() = runComposeUiTest {
        showWide(ExploreSamples.mixedResults)
        listOf("Ann's", "Annapolis", "Hogback Climb").forEach { row(it).assertExists() }
        assertEquals(1, onAllNodesWithText("Ann's").fetchSemanticsNodes().size, "a trail's segments are one row")
        row("Annapolis").performClick()
        assertEquals(ExploreEvent.Open(ExploreSamples.mixedResults.results.items[1].key), events.last())
    }

    @Test
    fun nothingInThisAreaOffersEverywhere() = runComposeUiTest {
        show(ExploreSamples.nothingHere)
        onNodeWithText("No place in this area matches “hog”.").assertExists()
        onNodeWithText("Search everywhere").performClick()
        assertEquals(MapBrowseEvent.SearchEverywhere, browseEvents.last())
    }

    @Test
    fun aNewSearchOpensAtItsBestMatch() = runComposeUiTest {
        fun places(key: String, name: (Int) -> String) =
            (1..30).map<Int, ExplorePlace> {
                ExplorePlace.Trail(
                    BrowseRow.Group(SegmentGroupRow.groupOf(listOf(fakeSegment("$key$it", record = fakeSegmentRecord(name(it)))))),
                )
            }
        val old = places("3kold") { "Hog Canyon $it" }
        val new = places("3knew") { if (it == 1) "Hogback Climb" else "Hogback $it" }
        var results by mutableStateOf(PagedStates.loaded(old))
        setContent { AppPreview { ExploreUi(ExploreSamples.nameResults.copy(results = results)) } }
        onNodeWithText("Hog Canyon 1").assertIsDisplayed()

        // The old results stay under a refresh row while the new search loads, then the new ones replace them.
        results = PagedStates.refreshing(old, Unit)
        waitForIdle()
        results = PagedStates.end(new, Unit)
        onNodeWithText("Hogback Climb").assertIsDisplayed()
    }

    /** The list anchors on the row that was first, which would leave a new area's nearer places, and the cap notice, above the fold. */
    @Test
    fun aNewAreaOpensAtItsNearestPlace() = runComposeUiTest {
        fun places(numbers: IntRange) = numbers.map { number ->
            val run = fakeSegment("3karea$number", record = fakeSegmentRecord("Ridge $number"))
            FoundPlace(ExplorePlace.Trail(BrowseRow.Group(SegmentGroupRow.groupOf(listOf(run)))), metersAway = number * 100)
        }
        var area by mutableStateOf(ExploreArea(places(21..50).toImmutableList()))
        setContent { AppPreview { ExploreUi(ExploreSamples.loaded.copy(area = ContentStates.loaded(area))) } }
        onNodeWithText("Ridge 21").assertIsDisplayed()

        area = ExploreArea(places(1..50).toImmutableList(), capped = true)
        onNodeWithText("Ridge 1").assertIsDisplayed()
        onNodeWithText("More here than shown. Zoom in to see it all.").assertIsDisplayed()
    }

    @Test
    fun theWebNamesTheTabAndShowsNoFooterUnderTheMap() = runComposeUiTest {
        val chrome = WebChrome(footer = { Text("Site footer") })
        setContent {
            AppPreview(platform = UiPlatform.Web, width = null) {
                CompositionLocalProvider(LocalWebChrome provides chrome) {
                    ExploreUi(ExploreSamples.loaded)
                }
            }
        }
        row("Ridge Trail").assertExists()
        onNodeWithText("Site footer").assertDoesNotExist()
        assertEquals("Explore", chrome.page?.title, "it has no bar to take the title from")
        assertEquals(false, chrome.page?.titleInBar)
    }

    /** segments/trail-ratings: among other places' marks an unrated trail shows the map's grey line, named "Unrated". */
    @Test
    fun anUnratedTrailSaysSo() = runComposeUiTest {
        showWide(ExploreSamples.mixedResults)
        val unrated = hasTestTag(TestTags.TRAIL_RATING_SWATCH) and hasContentDescription("Unrated")
        assertTrue(onAllNodes(unrated, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        onNodeWithTag(TestTags.TRAIL_RATING_LEGEND).assertDoesNotExist()
    }

    /** What the window does with Escape and Android with Back: a completed back request through the scene's dispatcher. */
    private class BackInput : NavigationEventInput() {
        fun press() = dispatchOnBackCompleted()
    }

    @Test
    fun backClosesTheCardFirst() = runComposeUiTest {
        val back = BackInput()
        var state by mutableStateOf(ExploreSamples.selectedTrail)
        setContent {
            val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
            DisposableEffect(dispatcher) {
                dispatcher?.addInput(back)
                onDispose { dispatcher?.removeInput(back) }
            }
            AppPreview { ExploreUi(state.listening()) }
        }
        waitForIdle()
        runOnIdle { back.press() }
        assertEquals<List<MapBrowseEvent>>(listOf(MapBrowseEvent.Select(null)), browseEvents)

        state = ExploreSamples.loaded
        waitForIdle()
        runOnIdle { back.press() }
        assertEquals(1, browseEvents.size, "with no card, Back is the page's own")
    }

    /** A clicked map has the keyboard and takes an Escape for itself, so the card must hear it first. */
    @Test
    fun escapeClosesTheCardWhateverHasTheKeyboard() = runComposeUiTest {
        showWide(ExploreSamples.selectedTrail)
        val open = onNodeWithText("Open trail")
        open.requestFocus()
        open.performKeyInput { pressKey(Key.Escape) }
        assertEquals<List<MapBrowseEvent>>(listOf(MapBrowseEvent.Select(null)), browseEvents)
    }

    @Test
    fun winterOnlyTrailsSaySoAtTheirLinesEnd() = runComposeUiTest {
        showWide(ExploreSamples.winterValley)
        assertEquals(2, onAllNodesWithText("Winter only", substring = true).fetchSemanticsNodes().size)
    }

    // Whitewater sections (segments/segment-browse).

    @Test
    fun aRunnableSectionSaysSo() = runComposeUiTest {
        show(ExploreSamples.sections, units = UnitSystem.Imperial)
        onNodeWithText("Section · 17.1 mi · Class III (IV) · Runnable now · 4 segments", substring = true).assertExists()
        onNodeWithTag(TestTags.PLACE_MARK_WATER, useUnmergedTree = true).assertExists()
        onNodeWithTag(TestTags.DOWNSTREAM_CHEVRONS, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun aStaleReadingSaysNothingOfTheFlow() = runComposeUiTest {
        val stale = FoundPlace(ExplorePlace.Trail(RiverSamples.sectionRow.copy(verdict = null)), 400)
        show(ExploreSamples.sections.copy(area = ContentStates.loaded(ExploreArea(persistentListOf(stale)))), units = UnitSystem.Imperial)
        onNodeWithText("Section · 17.1 mi · Class III (IV) · 4 segments", substring = true).assertExists()
        onNodeWithText("Runnable now", substring = true).assertDoesNotExist()
    }

    @Test
    fun aChosenSectionsCardReadsAsItsRowAndItsLineHasChevrons() = runComposeUiTest {
        show(ExploreSamples.sectionSelected, units = UnitSystem.Imperial)
        onNode(inCard and hasText("Section · 17.1 mi · Class III (IV) · Runnable now · 4 segments"), useUnmergedTree = true).assertExists()
        onNode(inCard and hasText("Open section"), useUnmergedTree = true).assertExists()
        onNodeWithTag(TestTags.DOWNSTREAM_CHEVRONS, useUnmergedTree = true).assertExists()
    }

    @Test
    fun aCanyonUpCloseDrawsItsRapidsAndListsNone() = runComposeUiTest {
        show(ExploreSamples.canyonZoomed, units = UnitSystem.Imperial)
        onNode(hasTestTag(TestTags.AMENITY_MAP_MARK) and hasAnyDescendant(hasText("IV")), useUnmergedTree = true).assertExists()
        assertEquals(2, onAllNodes(hasTestTag(TestTags.AMENITY_MAP_MARK), useUnmergedTree = true).fetchSemanticsNodes().size)
        onNode(hasTestTag(TestTags.AMENITY_ROW)).assertDoesNotExist()
        onNodeWithText("In this area · 1").assertExists()
    }

    @Test
    fun aRapidsCardHasItsClassAndNoDirectionsOrOpen() = runComposeUiTest {
        show(ExploreSamples.canyonRapidPinned, units = UnitSystem.Imperial)
        onNode(inCard and hasText("Skull"), useUnmergedTree = true).assertExists()
        onNode(inCard and hasText("Class IV rapid"), useUnmergedTree = true).assertExists()
        onNode(inCard and hasTestTag(TestTags.PLACE_MARK_RAPID), useUnmergedTree = true).assertExists()
        onNode(inCard and hasText("Directions"), useUnmergedTree = true).assertDoesNotExist()
        onNode(inCard and hasText("Open section"), useUnmergedTree = true).assertDoesNotExist()
    }

    /** places/amenities: a tapped car park's card offers Directions and no page, and closing it unpins it. */
    @Test
    fun anAmenitysCardOffersDirections() = runComposeUiTest {
        show(ExploreSamples.amenityPinned)
        onNode(inCard and hasText("Directions"), useUnmergedTree = true).assertExists()
        onNode(inCard and hasText("Open trail"), useUnmergedTree = true).assertDoesNotExist()
        onNodeWithContentDescription("Clear selection").performClick()
        assertEquals(MapBrowseEvent.SelectAmenity(null), browseEvents.last())
    }

    private companion object {
        /** How far apart, summed over red, green and blue, two backgrounds must be to tell them apart. */
        const val MARK_TOLERANCE = 0.05f
    }
}
