package io.github.solcott.activitytracker.app.segment

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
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
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.browse.MapBrowseEvent
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentRecord
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.toImmutableList

/** Segment browse (segments/segment-browse): the area's runs, the zoom limit, name results and their scope. */
@OptIn(ExperimentalTestApi::class)
class SegmentBrowseUiTest {
    @Test
    fun anAreaListsItsRunsNearestFirstAndOpensOne() = runComposeUiTest {
        val events = mutableListOf<SegmentBrowseEvent>()
        setContent {
            AppPreview(platform = UiPlatform.Desktop) { SegmentBrowseUi(SegmentBrowseSamples.loaded.copy(eventSink = { events += it })) }
        }
        onNodeWithText("Ridge Trail").assertExists()
        onNodeWithText("Hogback Climb").assertExists()
        assertEquals(5, onAllNodesWithText("away", substring = true).fetchSemanticsNodes().size, "each row says how far away it is")
        onNodeWithText("Ann's").assertExists()
        onNodeWithText("Trail · ", substring = true).assertExists()
        onNodeWithText("Ride, Run, Hike · 2 segments", substring = true).assertExists()
        onNodeWithText("Pine St").assertExists()
        onNodeWithText("Ann's (eastbound)").assertDoesNotExist()
        onNodeWithText("This area").assertDoesNotExist()

        onNodeWithText("Hogback Climb").performClick()
        assertEquals(SegmentBrowseEvent.Open(SegmentBrowseSamples.runs[1].row.key), events.last(), "a click opens it")
    }

    @Test
    fun onAPhoneATapOnARowSelectsItAndTheSelectedRowOpens() = runComposeUiTest {
        val events = mutableListOf<SegmentBrowseEvent>()
        setContent {
            AppPreview(platform = UiPlatform.Android) { SegmentBrowseUi(SegmentBrowseSamples.selected.copy(eventSink = { events += it })) }
        }
        val hogback = SegmentBrowseSamples.runs[1].row
        row("Hogback Climb").assertIsSelected().assert(hasClickLabel("Open"))
        // Pine St, under the selection: the list scrolls the selected row into view, past Ridge Trail above it.
        row("Pine St").assertIsNotSelected().assert(hasClickLabel("Show on map"))

        row("Pine St").performClick()
        assertEquals(SegmentBrowseEvent.TapRow(SegmentBrowseSamples.runs[2].row.key), events.last())
        row("Hogback Climb").performClick()
        assertEquals(SegmentBrowseEvent.TapRow(hogback.key), events.last(), "the presenter opens the selected row")
    }

    @Test
    fun theHeadingCountsTheRowsShownAndTheChipsSayTheirFilters() = runComposeUiTest {
        setContent { AppPreview { SegmentBrowseUi(SegmentBrowseSamples.paved) } }
        onNodeWithText("In this area · 1").assertExists()
        onNodeWithText("Sport").assertExists()
        onNodeWithText("Paved").assertExists()
        onNode(hasContentDescription("Surface: Paved")).assertExists()
    }

    @Test
    fun aSelectionPinsItsCardWhoseOpenAndClearSendTheirEvents() = runComposeUiTest {
        val events = mutableListOf<SegmentBrowseEvent>()
        val browseEvents = mutableListOf<MapBrowseEvent>()
        val state = SegmentBrowseSamples.selectedTrail
        setContent {
            AppPreview(platform = UiPlatform.Android) {
                SegmentBrowseUi(state.copy(browse = state.browse.copy(eventSink = { browseEvents += it }), eventSink = { events += it }))
            }
        }
        val card = onNodeWithTag(TestTags.BROWSE_SELECTION)
        card.assertExists()
        onNode(hasAnyAncestor(hasTestTag(TestTags.BROWSE_SELECTION)) and hasText("Ann's")).assertExists()
        onNode(hasAnyAncestor(hasTestTag(TestTags.BROWSE_SELECTION)) and hasText("Length")).assertExists()
        onNode(hasAnyAncestor(hasTestTag(TestTags.BROWSE_SELECTION)) and hasText("Away")).assertExists()
        row("Ann's").assertIsSelected()

        onNodeWithText("Open trail").performClick()
        assertEquals(SegmentBrowseEvent.Open(SegmentBrowseSamples.annsTrail.uri), events.last())
        onNodeWithContentDescription("Clear selection").performClick()
        assertEquals(MapBrowseEvent.Select(null), browseEvents.last())
    }

    @Test
    fun recenterOnTheMapSendsItsEvent() = runComposeUiTest {
        val browseEvents = mutableListOf<MapBrowseEvent>()
        val state = SegmentBrowseSamples.loaded
        setContent { AppPreview { SegmentBrowseUi(state.copy(browse = state.browse.copy(eventSink = { browseEvents += it }))) } }
        onNodeWithContentDescription("Recenter on your location").performClick()
        assertEquals(MapBrowseEvent.Recenter, browseEvents.last())
    }

    @Test
    fun withoutLocationThereIsNoRecenter() = runComposeUiTest {
        val state = SegmentBrowseSamples.loaded
        setContent { AppPreview { SegmentBrowseUi(state.copy(browse = state.browse.copy(offersRecenter = false))) } }
        onNodeWithContentDescription("Recenter on your location").assertDoesNotExist()
    }

    @Test
    fun withoutASelectionThereIsNoCard() = runComposeUiTest {
        setContent { AppPreview { SegmentBrowseUi(SegmentBrowseSamples.loaded) } }
        onNodeWithTag(TestTags.BROWSE_SELECTION).assertDoesNotExist()
    }

    /** The list row named [name], not the pinned card's title. */
    private fun ComposeUiTest.row(name: String) = onNode(hasText(name) and SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected))

    @Test
    fun aMouseOverARowMarksItWithoutSelectingIt() = runComposeUiTest {
        val events = mutableListOf<SegmentBrowseEvent>()
        var marked = Color.Unspecified
        setContent {
            AppPreview(platform = UiPlatform.Desktop) {
                marked = MaterialTheme.colorScheme.secondaryContainer
                SegmentBrowseUi(SegmentBrowseSamples.loaded.copy(eventSink = { events += it }))
            }
        }
        val ridge = row("Ridge Trail")
        val plain = ridge.cornerColor()
        assertTrue(plain.distanceTo(marked) > MARK_TOLERANCE, "not marked before the pointer comes")

        // Material's own hover layer tints whatever the row draws, so the marked background shows a shade darker.
        ridge.performMouseInput { enter(center) }
        val hovering = ridge.cornerColor()
        assertTrue(hovering.distanceTo(marked) < hovering.distanceTo(plain), "marked while the pointer is over it, was $hovering")
        ridge.assertIsNotSelected()
        assertTrue(events.isEmpty(), "hovering sends nothing")

        ridge.performMouseInput { exit(Offset(-10f, -10f)) }
        assertEquals(plain, ridge.cornerColor(), "unmarked once it leaves")
    }

    /** The colour just inside a row's start edge, halfway down, where only its background is drawn (the card rounds its corners). */
    private fun SemanticsNodeInteraction.cornerColor(): Color = captureToImage().toPixelMap().let { it[2, it.height / 2] }

    private fun Color.distanceTo(other: Color): Float = abs(red - other.red) + abs(green - other.green) + abs(blue - other.blue)

    private fun hasClickLabel(label: String) =
        SemanticsMatcher("click label $label") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }

    private companion object {
        /** How far apart, summed over red, green and blue, two backgrounds must be to tell them apart. */
        const val MARK_TOLERANCE = 0.05f
    }

    @Test
    fun zoomedOutItAsksToZoomIn() = runComposeUiTest {
        setContent { AppPreview { SegmentBrowseUi(SegmentBrowseSamples.tooWide) } }
        onNodeWithText("Zoom in to see trails and roads").assertExists()
    }

    @Test
    fun nameResultsOfferTheScope() = runComposeUiTest {
        val events = mutableListOf<SegmentBrowseEvent>()
        setContent { AppPreview { SegmentBrowseUi(SegmentBrowseSamples.nameResults.copy(eventSink = { events += it })) } }
        onNodeWithText("Hogback Climb").assertExists()
        onNodeWithText("This area").assertExists()
        onNodeWithText("Everywhere").assertExists()
        onNodeWithText("away", substring = true).assertDoesNotExist()
    }

    @Test
    fun aRoutesSegmentsAreOneResult() = runComposeUiTest {
        val events = mutableListOf<SegmentBrowseEvent>()
        setContent {
            AppPreview(platform = UiPlatform.Desktop) {
                SegmentBrowseUi(SegmentBrowseSamples.groupResults.copy(eventSink = { events += it }))
            }
        }
        assertEquals(1, onAllNodesWithText("Ann's").fetchSemanticsNodes().size)
        onNodeWithText("Trail · ", substring = true).assertExists()
        onNodeWithText("Ann's").performClick()
        val trail = SegmentBrowseSamples.groupResults.results.items.first()
        assertEquals(SegmentBrowseEvent.Open(trail.key), events.last(), "opens the trail")
    }

    @Test
    fun nothingInThisAreaOffersEverywhere() = runComposeUiTest {
        val events = mutableListOf<MapBrowseEvent>()
        val state = SegmentBrowseSamples.nothingHere
        setContent { AppPreview { SegmentBrowseUi(state.copy(browse = state.browse.copy(eventSink = { events += it }))) } }
        onNodeWithText("Nothing here matches “hog”.").assertExists()
        onNodeWithText("Search everywhere").performClick()
        assertEquals(MapBrowseEvent.SearchEverywhere, events.last())
    }

    @Test
    fun withNowhereToOpenItAsksTheAthlete() = runComposeUiTest {
        setContent { AppPreview { SegmentBrowseUi(SegmentBrowseSamples.nowhere) } }
        onNodeWithText("Move the map to a place, or search trails and roads by name.").assertExists()
    }

    @Test
    fun aNewSearchOpensAtItsBestMatch() = runComposeUiTest {
        val old =
            (1..30).map<Int, BrowseRow> {
                BrowseRow.Group(SegmentGroupRow.groupOf(listOf(fakeSegment("3kold$it", record = fakeSegmentRecord("Hog Canyon $it")))))
            }
        val new =
            (1..30).map<Int, BrowseRow> {
                BrowseRow.Group(
                    SegmentGroupRow.groupOf(
                        listOf(fakeSegment("3knew$it", record = fakeSegmentRecord(if (it == 1) "Hogback Climb" else "Hogback $it"))),
                    ),
                )
            }
        var results by mutableStateOf(PagedStates.loaded(old))
        setContent { AppPreview { SegmentBrowseUi(SegmentBrowseSamples.nameResults.copy(results = results)) } }
        onNodeWithText("Hog Canyon 1").assertIsDisplayed()

        // The old results stay under a refresh row while the new search loads, then the new ones replace them.
        results = PagedStates.refreshing(old, Unit)
        waitForIdle()
        results = PagedStates.end(new, Unit)
        onNodeWithText("Hogback Climb").assertIsDisplayed()
    }

    // Whitewater sections (segments/segment-browse).

    @Test
    fun runnableSection() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { SegmentBrowseUi(SegmentBrowseSamples.sections) } }
        onNodeWithText("Section · 17.1 mi · Class III (IV) · Runnable now · 4 segments", substring = true).assertExists()
        onNodeWithTag(TestTags.PLACE_MARK_WATER, useUnmergedTree = true).assertExists()
    }

    @Test
    fun staleReading() = runComposeUiTest {
        val state = SegmentBrowseSamples.sections
        val stale = state.area.data.rows.map { it.copy(row = RiverSamples.sectionRow.copy(verdict = null)) }
        setContent {
            AppPreview(units = UnitSystem.Imperial) {
                SegmentBrowseUi(state.copy(area = ContentStates.loaded(state.area.data.copy(rows = stale.toImmutableList()))))
            }
        }
        onNodeWithText("Section · 17.1 mi · Class III (IV) · 4 segments", substring = true).assertExists()
        onNodeWithText("Runnable now", substring = true).assertDoesNotExist()
    }

    @Test
    fun theSectionsPinnedCardReadsAsItsRow() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { SegmentBrowseUi(SegmentBrowseSamples.sectionSelected) } }
        val inCard = hasAnyAncestor(hasTestTag(TestTags.BROWSE_SELECTION))
        onNode(inCard and hasText("Section · 17.1 mi · Class III (IV) · Runnable now · 4 segments"), useUnmergedTree = true).assertExists()
        onNode(inCard and hasText("Open section"), useUnmergedTree = true).assertExists()
    }

    @Test
    fun zoomedInOnACanyon() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { SegmentBrowseUi(SegmentBrowseSamples.canyonZoomed) } }
        // The inspection-mode stand-in draws the rapid's numeral and the portage's disc, never listed or counted.
        onNode(hasTestTag(TestTags.AMENITY_MAP_MARK) and hasAnyDescendant(hasText("IV")), useUnmergedTree = true).assertExists()
        assertEquals(2, onAllNodes(hasTestTag(TestTags.AMENITY_MAP_MARK), useUnmergedTree = true).fetchSemanticsNodes().size)
        onNode(hasTestTag(TestTags.AMENITY_ROW)).assertDoesNotExist()
        onNodeWithText("Westwater Canyon").assertExists()
    }

    @Test
    fun anUnselectedSectionDrawsNoChevrons() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { SegmentBrowseUi(SegmentBrowseSamples.sections) } }
        onNodeWithTag(TestTags.DOWNSTREAM_CHEVRONS, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun aSelectedSectionsLineDrawsItsChevrons() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { SegmentBrowseUi(SegmentBrowseSamples.sectionSelected) } }
        onNodeWithTag(TestTags.DOWNSTREAM_CHEVRONS, useUnmergedTree = true).assertExists()
    }

    @Test
    fun aRapidsPinnedCardHasItsClassAndNameAndNoDirectionsOrOpen() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { SegmentBrowseUi(SegmentBrowseSamples.canyonRapidPinned) } }
        val inCard = hasAnyAncestor(hasTestTag(TestTags.BROWSE_SELECTION))
        onNode(inCard and hasText("Skull"), useUnmergedTree = true).assertExists()
        onNode(inCard and hasText("Class IV rapid"), useUnmergedTree = true).assertExists()
        onNode(inCard and hasTestTag(TestTags.PLACE_MARK_RAPID), useUnmergedTree = true).assertExists()
        onNode(inCard and hasText("Directions"), useUnmergedTree = true).assertDoesNotExist()
        onNode(inCard and hasText("Open section"), useUnmergedTree = true).assertDoesNotExist()
    }
}
