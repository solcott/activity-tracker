package io.github.solcott.activitytracker.app.divesite

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.OwnPlaceBarTag
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBarTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Drags the sheet up to full height, as a reader does before the list scrolls, so what it scrolls to is on screen. */
private fun ComposeUiTest.expandSheet() {
    onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp() }
    waitForIdle()
}

/** The dive site screen (dive-sites), its Regulars board and creating a site, from their samples. */
@OptIn(ExperimentalTestApi::class)
class DiveSiteUiTest {
    @Test
    fun aSiteOpensWithItsSignAndLeaderCards() = runComposeUiTest {
        val events = mutableListOf<DiveSiteEvent>()
        setContent { AppPreview { DiveSiteUi(DiveSiteSamples.loaded.copy(eventSink = { events += it })) } }
        onNode(hasText("Dive site") and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true).assertExists()
        onNode(hasText("Active") and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true).assertDoesNotExist()
        expandSheet()
        onNodeWithText("42").assertExists()
        onNodeWithText("31 m").assertExists()
        onAllNodesWithText("Water").onFirst().assertExists()
        onNodeWithText("Top regular").assertExists()
        onNodeWithText("Your dives").assertExists()
        onNodeWithText("6 dives").assertExists()
        onNodeWithText("#4 on the board").assertExists()
        onNodeWithText("31 dives").performClick()
        assertEquals(DiveSiteEvent.OpenRegulars, events.single())
        val list = onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasText("Blue Hole wall"))
        onNodeWithText("Blue Hole wall").performClick()
        assertIs<DiveSiteEvent.OpenDive>(events.last())
    }

    @Test
    fun tappingAStripAsksToOpenIt() = runComposeUiTest {
        val events = mutableListOf<DiveSiteEvent>()
        setContent { AppPreview { DiveSiteUi(DiveSiteSamples.renamed.copy(eventSink = { events += it })) } }
        expandSheet()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(DiveSiteTags.ABOUT))
        onNodeWithTag(DiveSiteTags.NAMES).performClick()
        onNodeWithTag(DiveSiteTags.ABOUT).performClick()
        assertEquals(
            listOf(DiveSiteStrip.Names, DiveSiteStrip.About).map(DiveSiteEvent::ToggleStrip),
            events.toList(),
        )
    }

    @Test
    fun theConditionsCardShowsItsMonthsInTheViewersUnits() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { DiveSiteUi(DiveSiteSamples.loaded) } }
        // On the sign and in the card.
        assertEquals(2, onAllNodesWithText("79.7 °F", substring = true).fetchSemanticsNodes().size)
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("From 42 dives · Latest Aug 28, 2026"))
        onNodeWithText("May").assertExists()
        onNodeWithText("22 dives").assertExists()
    }

    @Test
    fun openNamesShowsTheProposals() = runComposeUiTest {
        setContent { AppPreview { DiveSiteUi(DiveSiteSamples.namesOpen) } }
        onNodeWithText("Shark Alley · 2 proposals to vote on").assertExists()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("The Wall"))
        onNodeWithText("The Wall").assertExists()
    }

    @Test
    fun namesWithNothingToShowDoesNotOpen() = runComposeUiTest {
        setContent { AppPreview { DiveSiteUi(DiveSiteSamples.loaded) } }
        onNodeWithTag(DiveSiteTags.NAMES).assertHasNoClickAction()
    }

    @Test
    fun aViewerWithNoDivesReadsNoneYet() = runComposeUiTest {
        setContent { AppPreview { DiveSiteUi(DiveSiteSamples.noViewerDives) } }
        onNodeWithText("None yet").assertExists()
    }

    @Test
    fun aSiteWithNoConditionsSaysSo() = runComposeUiTest {
        val events = mutableListOf<DiveSiteEvent>()
        setContent { AppPreview { DiveSiteUi(DiveSiteSamples.noConditions.copy(eventSink = { events += it })) } }
        onNodeWithText("No conditions yet").assertExists()
        onNodeWithText("Deepest").assertDoesNotExist()
    }

    @Test
    fun anOsmSiteIsCreditedAndAProposedOneSaysSo() = runComposeUiTest {
        setContent { AppPreview { DiveSiteUi(DiveSiteSamples.proposedAbout) } }
        onNode(hasText("Proposed") and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true).assertExists()
        expandSheet()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Within 150 m of its centre"))
        onNodeWithText("© OpenStreetMap contributors · Data licence: ODbL-1.0").assertExists()
        onNodeWithText("Proposed sites become active", substring = true).assertExists()
        onNodeWithText("Top regular").assertDoesNotExist()
    }

    @Test
    fun aDuplicateOpensItsOriginalFromAbout() = runComposeUiTest {
        val events = mutableListOf<DiveSiteEvent>()
        setContent { AppPreview { DiveSiteUi(DiveSiteSamples.duplicateAbout.copy(eventSink = { events += it })) } }
        expandSheet()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Open the original"))
        onNodeWithText("Open the original").performClick()
        assertEquals(DiveSiteEvent.OpenOriginal, events.single())
    }

    @Test
    fun theRegularsBoardRanksDivers() = runComposeUiTest {
        val events = mutableListOf<DiveSiteRegularsEvent>()
        setContent { AppPreview { DiveSiteRegularsUi(DiveSiteRegularsSamples.all.getValue("end").copy(eventSink = { events += it })) } }
        onNodeWithText("Regulars of Blue Hole").assertExists()
        onNodeWithText("31 dives").assertExists()
        onNodeWithText("Following").performClick()
        assertEquals(DiveSiteRegularsEvent.ScopeChanged("following"), events.single())
    }

    @Test
    fun theRegularsBoardPinsTheViewersPlaceWithNoGap() = runComposeUiTest {
        setContent { AppPreview { DiveSiteRegularsUi(DiveSiteRegularsSamples.variants.getValue("lastYear")) } }
        onNodeWithTag(OwnPlaceBarTag).assertExists()
        onNodeWithText("Your place").assertExists()
        onNodeWithText("4 dives").assertExists()
        onNodeWithText("behind", substring = true).assertDoesNotExist()
        onNodeWithText("Mayor", substring = true).assertDoesNotExist()
    }

    @Test
    fun aRegularAmongTheRowsIsMarkedAndNotPinned() = runComposeUiTest {
        setContent { AppPreview { DiveSiteRegularsUi(DiveSiteRegularsSamples.variants.getValue("ownRow")) } }
        onNodeWithTag(OwnPlaceBarTag).assertDoesNotExist()
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "You")).assertExists()
    }

    @Test
    fun creatingASiteOpensRadiusAndListsADuplicate() = runComposeUiTest {
        val events = mutableListOf<CreateDiveSiteEvent>()
        setContent {
            AppPreview {
                CreateDiveSiteUi(CreateDiveSiteSamples.all.getValue(CreateDiveSiteSamples.DUPLICATE).copy(eventSink = { events += it }))
            }
        }
        onNodeWithText("100 m").assertExists()
        onNodeWithText("Divers within it count as diving here.").assertExists()
        onNodeWithText("Publishes the site").assertExists()
        onNodeWithText("Ring, centre, name · for anyone to reuse").assertExists()
        onNodeWithText("Ras Mohammed Shark Reef").performClick()
        assertIs<CreateDiveSiteEvent.OpenSite>(events.single())
    }

    @Test
    fun publishIsUnavailableWithoutAName() = runComposeUiTest {
        setContent { AppPreview { CreateDiveSiteUi(CreateDiveSiteSamples.all.getValue(SampleKind.INVALID)) } }
        onNodeWithText("Not named yet").assertExists()
        onNodeWithText("Name the site to publish").assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsNotEnabled()
    }

    @Test
    fun publishSendsFromTheBar() = runComposeUiTest {
        val events = mutableListOf<CreateDiveSiteEvent>()
        setContent {
            AppPreview { CreateDiveSiteUi(CreateDiveSiteSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })) }
        }
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsEnabled().performClick()
        onNodeWithTag(CreateDiveSiteTags.NAME).performClick()
        assertEquals(listOf(CreateDiveSiteEvent.Publish, CreateDiveSiteEvent.ToggleStrip(CreateDiveSiteStrip.Name)), events.toList())
    }

    @Test
    fun aDiveInsideAZoneSaysWhy() = runComposeUiTest {
        setContent { AppPreview { CreateDiveSiteUi(CreateDiveSiteSamples.all.getValue(CreateDiveSiteSamples.INSIDE_ZONE)) } }
        onNodeWithText("inside one of your privacy zones", substring = true).assertExists()
        onNodeWithTag(AppSaveBarTags.BAR).assertDoesNotExist()
    }
}
