package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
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
import io.github.solcott.activitytracker.app.ui.WinnerBandTag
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
class SiteUiTest {
    @Test
    fun aCavesSignReadsItsBandAsOnePhraseAndAnOrdinarySiteHasNone() = runComposeUiTest {
        var state by mutableStateOf(SiteSamples.variants.getValue("cave"))
        setContent { AppPreview { SiteUi(state) } }
        onNode(hasText("Cave · Dive site") and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true).assertExists()
        val band = onNodeWithTag(TestTags.PLACE_SIGN_WARNING)
        band.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.ContentDescription,
                listOf("Overhead environment. Cave training required. Without it, stay at the entrance."),
            ),
        )
        // What a screen reader reads: the band alone, no separate title or line.
        onNode(hasText("Overhead environment")).assertDoesNotExist()
        onNode(hasText("Cave training required. Without it, stay at the entrance.")).assertDoesNotExist()
        state = SiteSamples.loaded
        waitForIdle()
        onNodeWithTag(TestTags.PLACE_SIGN_WARNING).assertDoesNotExist()
    }

    /** sites/venues: the steel sign's chips, Your sessions here, Sports here, the sport choice and one Regulars card, no Conditions. */
    @Test
    fun aVenueShowsItsChipsSportsAndRegulars() = runComposeUiTest {
        val events = mutableListOf<SiteEvent>()
        setContent { AppPreview { SiteUi(SiteSamples.venueRecCentre.copy(eventSink = { events += it })) } }
        onNodeWithTag(TestTags.PLACE_SIGN_CHIPS, useUnmergedTree = true).assertExists()
        onNode(hasText("Pool 50 m") and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true).assertExists()
        expandSheet()
        onNodeWithText("Your sessions here").assertExists()
        onNodeWithTag(SiteTags.CONDITIONS).assertDoesNotExist()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(SiteTags.SPORTS_HERE))
        onNodeWithText("Sports here").assertExists()
        onNodeWithText("3,880 visits").assertExists()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(SiteTags.VENUE_REGULARS))
        onNodeWithTag(SiteTags.SPORT_CHOICE).assertExists()
        onNodeWithTag(SiteTags.VENUE_REGULARS).performClick()
        assertEquals(SiteEvent.OpenRegulars, events.last())
    }

    /** sites/venues: a gym with climbing alone lists it in Sports here and offers no sport choice. */
    @Test
    fun aGymOffersNoSportChoice() = runComposeUiTest {
        setContent { AppPreview { SiteUi(SiteSamples.venueGym) } }
        expandSheet()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(SiteTags.SPORTS_HERE))
        onNodeWithTag(SiteTags.SPORT_CHOICE).assertDoesNotExist()
    }

    @Test
    fun aSiteOpensWithItsSignAndLeaderCards() = runComposeUiTest {
        val events = mutableListOf<SiteEvent>()
        setContent { AppPreview { SiteUi(SiteSamples.loaded.copy(eventSink = { events += it })) } }
        onNode(hasText("Dive site") and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true).assertExists()
        onNode(hasText("Active") and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true).assertDoesNotExist()
        expandSheet()
        onNodeWithText("42").assertExists()
        onNodeWithText("31 m").assertExists()
        onAllNodesWithText("Water").onFirst().assertExists()
        onNodeWithText("Top regular").assertExists()
        onNodeWithText("Your dives").assertExists()
        onNodeWithText("6 dives").assertExists()
        onNodeWithText("You: #4 on the board").assertExists()
        onNodeWithText("31 dives").performClick()
        assertEquals(SiteEvent.OpenRegulars, events.single())
        val list = onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasText("Blue Hole wall"))
        onNodeWithText("Blue Hole wall").performClick()
        assertIs<SiteEvent.OpenDive>(events.last())
    }

    @Test
    fun tappingAStripAsksToOpenIt() = runComposeUiTest {
        val events = mutableListOf<SiteEvent>()
        setContent { AppPreview { SiteUi(SiteSamples.renamed.copy(eventSink = { events += it })) } }
        expandSheet()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(SiteTags.ABOUT))
        onNodeWithTag(SiteTags.NAMES).performClick()
        onNodeWithTag(SiteTags.ABOUT).performClick()
        assertEquals(
            listOf(SiteStrip.Names, SiteStrip.About).map(SiteEvent::ToggleStrip),
            events.toList(),
        )
    }

    /** sites/water-spots: each of a spot's cells reads as one element, its water in the viewer's units. */
    @Test
    fun aSpotsCellsReadAsOneElementEach() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { SiteUi(SiteSamples.surfSpot) } }
        val described = { text: String ->
            SemanticsMatcher("described $text") { node ->
                text in node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
            }
        }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(described("Size, Waist–chest, from 3"))
        onNode(described("Size, Waist–chest, from 3")).assertExists()
        onNode(described("Water, 61 °F, from 2")).assertExists()
        // The cell's parts aren't read again on their own.
        onNode(hasText("Waist–chest")).assertDoesNotExist()
    }

    @Test
    fun theConditionsCardShowsItsMonthsInTheViewersUnits() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { SiteUi(SiteSamples.loaded) } }
        // On the sign and in the card.
        assertEquals(2, onAllNodesWithText("79.7 °F", substring = true).fetchSemanticsNodes().size)
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("From 42 dives · Latest Aug 28, 2026"))
        onNodeWithText("May").assertExists()
        onNodeWithText("22 dives").assertExists()
    }

    @Test
    fun openNamesShowsTheProposals() = runComposeUiTest {
        setContent { AppPreview { SiteUi(SiteSamples.namesOpen) } }
        onNodeWithText("Shark Alley · 2 proposals to vote on").assertExists()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("The Wall"))
        onNodeWithText("The Wall").assertExists()
    }

    @Test
    fun namesWithNothingToShowDoesNotOpen() = runComposeUiTest {
        setContent { AppPreview { SiteUi(SiteSamples.loaded) } }
        onNodeWithTag(SiteTags.NAMES).assertHasNoClickAction()
    }

    @Test
    fun aViewerWithNoDivesReadsNoneYet() = runComposeUiTest {
        setContent { AppPreview { SiteUi(SiteSamples.noViewerDives) } }
        onNodeWithText("None yet").assertExists()
    }

    @Test
    fun aSiteWithNoConditionsSaysSo() = runComposeUiTest {
        val events = mutableListOf<SiteEvent>()
        setContent { AppPreview { SiteUi(SiteSamples.noConditions.copy(eventSink = { events += it })) } }
        onNodeWithText("No conditions yet").assertExists()
        onNodeWithText("Deepest").assertDoesNotExist()
    }

    @Test
    fun anOsmSiteIsCreditedAndAProposedOneSaysSo() = runComposeUiTest {
        setContent { AppPreview { SiteUi(SiteSamples.proposedAbout) } }
        onNode(hasText("Proposed") and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true).assertExists()
        expandSheet()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Within 150 m of its centre"))
        // The strip credits OpenStreetMap; the licence is inside, with the credit's own line.
        onAllNodesWithText("© OpenStreetMap contributors").assertCountEquals(2)
        onNodeWithText("Data licence: ODbL-1.0").assertExists()
        onNodeWithText("Proposed sites become active", substring = true).assertExists()
        onNodeWithText("Top regular").assertDoesNotExist()
    }

    @Test
    fun aDuplicateOpensItsOriginalFromAbout() = runComposeUiTest {
        val events = mutableListOf<SiteEvent>()
        setContent { AppPreview { SiteUi(SiteSamples.duplicateAbout.copy(eventSink = { events += it })) } }
        expandSheet()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Open the original"))
        onNodeWithText("Open the original").performClick()
        assertEquals(SiteEvent.OpenOriginal, events.single())
    }

    @Test
    fun theRegularsBoardRanksDivers() = runComposeUiTest {
        val events = mutableListOf<SiteRegularsEvent>()
        setContent { AppPreview { SiteRegularsUi(SiteRegularsSamples.all.getValue("end").copy(eventSink = { events += it })) } }
        onNodeWithText("Regulars of Blue Hole").assertExists()
        onNodeWithTag(WinnerBandTag).assert(hasContentDescription("31 dives", substring = true))
        onNodeWithText("Following").performClick()
        assertEquals(SiteRegularsEvent.ScopeChanged("following"), events.single())
    }

    @Test
    fun theRegularsBoardPinsTheViewersPlaceWithNoGap() = runComposeUiTest {
        setContent { AppPreview { SiteRegularsUi(SiteRegularsSamples.variants.getValue("lastYear")) } }
        onNodeWithTag(OwnPlaceBarTag).assertExists()
        onNodeWithText("Your place").assertExists()
        onNodeWithText("4 dives").assertExists()
        onNodeWithText("behind", substring = true).assertDoesNotExist()
        onNodeWithText("Mayor", substring = true).assertDoesNotExist()
    }

    @Test
    fun aRegularAmongTheRowsIsMarkedAndNotPinned() = runComposeUiTest {
        setContent { AppPreview { SiteRegularsUi(SiteRegularsSamples.variants.getValue("ownRow")) } }
        onNodeWithTag(OwnPlaceBarTag).assertDoesNotExist()
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "You")).assertExists()
    }

    @Test
    fun creatingASiteOpensRadiusAndListsADuplicate() = runComposeUiTest {
        val events = mutableListOf<CreateSiteEvent>()
        setContent {
            AppPreview {
                CreateSiteUi(CreateSiteSamples.all.getValue(CreateSiteSamples.DUPLICATE).copy(eventSink = { events += it }))
            }
        }
        onNodeWithText("100 m").assertExists()
        onNodeWithText("Divers within it count as diving here.").assertExists()
        onNodeWithText("Publishes the site").assertExists()
        onNodeWithText("Ring, centre, name · for anyone to reuse").assertExists()
        onNodeWithText("Ras Mohammed Shark Reef").performClick()
        assertIs<CreateSiteEvent.OpenSite>(events.single())
    }

    @Test
    fun publishIsUnavailableWithoutAName() = runComposeUiTest {
        setContent { AppPreview { CreateSiteUi(CreateSiteSamples.all.getValue(SampleKind.INVALID)) } }
        onNodeWithText("Not named yet").assertExists()
        onNodeWithText("Name the site to publish").assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsNotEnabled()
    }

    @Test
    fun publishSendsFromTheBar() = runComposeUiTest {
        val events = mutableListOf<CreateSiteEvent>()
        setContent {
            AppPreview { CreateSiteUi(CreateSiteSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })) }
        }
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsEnabled().performClick()
        onNodeWithTag(CreateSiteTags.NAME).performClick()
        assertEquals(listOf(CreateSiteEvent.Publish, CreateSiteEvent.ToggleStrip(CreateSiteStrip.Name)), events.toList())
    }

    @Test
    fun aDiveInsideAZoneSaysWhy() = runComposeUiTest {
        setContent { AppPreview { CreateSiteUi(CreateSiteSamples.all.getValue(CreateSiteSamples.INSIDE_ZONE)) } }
        onNodeWithText("inside one of your privacy zones", substring = true).assertExists()
        onNodeWithTag(AppSaveBarTags.BAR).assertDoesNotExist()
    }
}
