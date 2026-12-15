package io.github.solcott.activitytracker.app.segment

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.amenity.AmenityEvent
import io.github.solcott.activitytracker.app.amenity.AmenitySamples
import io.github.solcott.activitytracker.app.browse.MapBrowseEvent
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.preview.RecordingUriHandler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Amenities beside the trail, the segment, its enlarged map and Trails & roads browse (places/amenities). */
@OptIn(ExperimentalTestApi::class)
class AmenitiesUiTest {
    @Test
    fun theTrailsCardReadsEachRowAsOnePhraseAndFoldsToFive() = runComposeUiTest {
        setContent { AppPreview() { PathUi(PathSamples.trailWithAmenities) } }
        list().performScrollToNode(hasTestTag(TestTags.AMENITY_ROW) and spoken("Drinking water"))
        onNodeWithText("Along the way · 8").assertExists()
        val water = onNode(hasTestTag(TestTags.AMENITY_ROW) and spoken("Drinking water")).fetchSemanticsNode()
        val phrase = water.config[SemanticsProperties.ContentDescription].single()
        assertEquals("Drinking water, Untreated · Seasonal · May–Oct, 3.0 kilometers in", phrase)
        assertEquals(5, onAllNodesWithTag(TestTags.AMENITY_ROW).fetchSemanticsNodes().size)
        list().performScrollToNode(hasText("Show all 8"))
        onNodeWithText("Show all 8").assertExists()
    }

    @Test
    fun aRowTapAndAMarkTapSendTheirSelectionAndShowAllExpands() = runComposeUiTest {
        val events = mutableListOf<AmenityEvent>()
        val list = checkNotNull(PathSamples.trailWithAmenities.amenities).copy(eventSink = { events += it })
        setContent { AppPreview() { PathUi(PathSamples.trailWithAmenities.copy(amenities = list)) } }
        list().performScrollToNode(hasTestTag(TestTags.AMENITY_ROW) and spoken("Drinking water"))
        onNode(hasTestTag(TestTags.AMENITY_ROW) and spoken("Drinking water")).performClick()
        // The map's preview draws every disc it has room for, lowest priority first; with none selected and no rapids, the last one along
        // the trail comes first: the car park's.
        onAllNodesWithTag(TestTags.AMENITY_MAP_MARK, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        list().performScrollToNode(hasText("Show all 8"))
        onNode(hasText("Show all 8") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(
            listOf(AmenityEvent.Select(AmenitySamples.WATER_ID), AmenityEvent.Select("w1008:parking"), AmenityEvent.ShowAll),
            events,
        )
    }

    @Test
    fun theOpenRowShowsItsLinesAndDirectionsOpensTheMaps() = runComposeUiTest {
        val links = RecordingUriHandler()
        setContent { AppPreview(uriHandler = links) { PathUi(PathSamples.trailAmenitySelected) } }
        list().performScrollToNode(hasTestTag(TestTags.AMENITY_DIRECTIONS))
        onNode(hasTestTag(TestTags.AMENITY_ROW) and spoken("Drinking water")).assertIsSelected()
        onNodeWithText("Treat before drinking").assertExists()
        // The season is in the row's muted line, not said again below it.
        onNodeWithText("May–Oct").assertDoesNotExist()
        onNodeWithText("From OpenStreetMap, updated Dec 2026").assertExists()
        onNodeWithTag(TestTags.AMENITY_DIRECTIONS).performClick()
        assertTrue(links.opened.single().startsWith("https://www.google.com/maps/dir/"), "opened ${links.opened}")
    }

    @Test
    fun theSegmentPageShowsTheCardAfterTheProfile() = runComposeUiTest {
        setContent { AppPreview() { SegmentUi(SegmentSamples.segmentWithAmenities) } }
        list().performScrollToNode(hasTestTag(TestTags.AMENITY_CARD))
        onNodeWithText("Along the way · 2").assertExists()
        onNode(hasTestTag(TestTags.AMENITY_ROW) and spoken("Eagle Point")).assertExists()
        onNode(hasAnyAncestor(hasTestTag(TestTags.AMENITY_CARD)) and hasText("End"), useUnmergedTree = true).assertExists()
    }

    @Test
    fun theEnlargedMapsCardShowsThePinnedAmenityAloneInPlaceOfTheFigures() = runComposeUiTest {
        val links = RecordingUriHandler()
        setContent { AppPreview(uriHandler = links) { SegmentMapUi(SegmentMapSamples.amenityPinned) } }
        val inCard = hasAnyAncestor(hasTestTag(TestTags.MAP_FIGURES))
        onNode(inCard and hasText("Distance"), useUnmergedTree = true).assertDoesNotExist()
        onNode(inCard and hasText("Treat before drinking"), useUnmergedTree = true).assertExists()
        // The page's credit stays on the page, under the card that holds the amenity alone.
        onNode(inCard and hasText("© OpenStreetMap contributors", substring = true), useUnmergedTree = true).assertDoesNotExist()
        onNode(hasText("© OpenStreetMap contributors", substring = true), useUnmergedTree = true).assertExists()
        onNodeWithTag(TestTags.AMENITY_DIRECTIONS).performClick()
        assertEquals(1, links.opened.size)
    }

    @Test
    fun theEnlargedMapsMarkTapPinsIt() = runComposeUiTest {
        val events = mutableListOf<AmenityEvent>()
        val state = SegmentMapSamples.amenityPinned
        val list = checkNotNull(state.amenities).copy(eventSink = { events += it })
        setContent { AppPreview() { SegmentMapUi(state.copy(amenities = list)) } }
        onAllNodesWithTag(TestTags.AMENITY_MAP_MARK, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<AmenityEvent>(AmenityEvent.Select("n2003:viewpoint")), events)
    }

    @Test
    fun browsePinsAnAmenitysCardWithDirectionsAndNoOpen() = runComposeUiTest {
        val events = mutableListOf<MapBrowseEvent>()
        val state = SegmentBrowseSamples.browseAmenityPinned
        setContent {
            AppPreview() {
                SegmentBrowseUi(state.copy(browse = state.browse.copy(eventSink = { events += it })))
            }
        }
        val inCard = hasAnyAncestor(hasTestTag(TestTags.BROWSE_SELECTION))
        onNode(inCard and hasText("Rim Trailhead parking"), useUnmergedTree = true).assertExists()
        onNode(inCard and hasText("Directions"), useUnmergedTree = true).assertExists()
        onNode(inCard and hasText("Open"), useUnmergedTree = true).assertDoesNotExist()
        onNode(inCard and hasText("Open trail"), useUnmergedTree = true).assertDoesNotExist()
        // Discs, never rows: the list keeps its own rows alone.
        onNode(hasTestTag(TestTags.AMENITY_ROW)).assertDoesNotExist()
        onNode(inCard and SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Clear selection"))).performClick()
        assertEquals(listOf<MapBrowseEvent>(MapBrowseEvent.SelectAmenity(null)), events.filterIsInstance<MapBrowseEvent.SelectAmenity>())
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteractionsProvider.list() = onAllNodes(hasScrollAction()).onFirst()

    /** A node whose spoken phrase starts with [start]. */
    private fun spoken(start: String) =
        SemanticsMatcher("spoken starts with $start") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.startsWith(start) } == true
        }
}
