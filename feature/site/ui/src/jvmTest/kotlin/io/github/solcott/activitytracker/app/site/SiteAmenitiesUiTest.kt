package io.github.solcott.activitytracker.app.site

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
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
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.preview.RecordingUriHandler
import kotlin.test.Test
import kotlin.test.assertEquals

/** A site's nearby amenities (places/amenities): dive centres at a dive site, trailheads and parking at a crag. */
@OptIn(ExperimentalTestApi::class)
class SiteAmenitiesUiTest {
    @Test
    fun aDiveSiteListsDiveCentresNearbyNearestFirst() = runComposeUiTest {
        setContent { AppPreview() { SiteUi(SiteSamples.diveSiteNearby) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(TestTags.AMENITY_CARD))
        onNodeWithText("Dive centres nearby · 4").assertExists()
        val first = onAllNodesWithTag(TestTags.AMENITY_ROW).onFirst().fetchSemanticsNode()
        assertEquals("Red Sea Dive Co., Dive centre, 10.0 kilometers away", first.config[SemanticsProperties.ContentDescription].single())
    }

    @Test
    fun anOpenCentreLinksItsPhoneAndWebsite() = runComposeUiTest {
        val links = RecordingUriHandler()
        setContent { AppPreview(uriHandler = links) { SiteUi(SiteSamples.diveSiteAmenitySelected) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(TestTags.AMENITY_DIRECTIONS))
        onNode(hasTestTag(TestTags.AMENITY_ROW) and spoken("Red Sea Dive Co.")).assertIsSelected()
        onNodeWithText("+20 69 364 0000").performClick()
        onNodeWithText("https://redseadive.example").performClick()
        onNodeWithTag(TestTags.AMENITY_DIRECTIONS).performClick()
        assertEquals("tel:+20693640000", links.opened[0])
        assertEquals("https://redseadive.example", links.opened[1])
        assertEquals(3, links.opened.size)
    }

    @Test
    fun aCragShowsNearbyAndAMarkTapSelectsItsRow() = runComposeUiTest {
        val events = mutableListOf<AmenityEvent>()
        val state = SiteSamples.cragNearby
        val list = checkNotNull(state.amenities).copy(eventSink = { events += it })
        setContent { AppPreview() { SiteUi(state.copy(amenities = list)) } }
        onAllNodesWithTag(TestTags.AMENITY_MAP_MARK, useUnmergedTree = true).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(TestTags.AMENITY_CARD))
        onNodeWithText("Nearby · 2").assertExists()
        // Marks draw by priority (selected, then a rapid's class, then the rest), so the first mark tapped is the parking.
        assertEquals(listOf<AmenityEvent>(AmenityEvent.Select("w4002:parking")), events)
        assertEquals(AmenitySamples.crag(0, 0).size, onAllNodesWithTag(TestTags.AMENITY_ROW).fetchSemanticsNodes().size)
    }

    /** A node whose spoken phrase starts with [start]. */
    private fun spoken(start: String) =
        SemanticsMatcher("spoken starts with $start") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.startsWith(start) } == true
        }
}
