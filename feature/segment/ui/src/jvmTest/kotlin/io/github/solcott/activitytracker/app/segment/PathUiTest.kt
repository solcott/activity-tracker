package io.github.solcott.activitytracker.app.segment

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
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
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The Trail page (segments/path-page): what it says, and a selection shared with the map as browse's is. */
@OptIn(ExperimentalTestApi::class)
class PathUiTest {
    @Test
    fun aStretchFromAnotherSourceIsCreditedAfterThePathsOwn() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.agencyStretch) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Draper City GIS Division", substring = true))
        val osm = onNodeWithText("© OpenStreetMap contributors", substring = true).fetchSemanticsNode().positionInRoot.y
        val draper = onNodeWithText("Draper City GIS Division", substring = true).fetchSemanticsNode().positionInRoot.y
        assertTrue(osm < draper, "OpenStreetMap first, then Draper")
    }

    @Test
    fun theTrailSaysWhatItIsAndListsItsSegmentGroups() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.loaded) } }
        onNode(hasText("Trail · ", substring = true) and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true)
            .assertExists()
        onNode(hasText("Length") and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true).assertExists()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("© OpenStreetMap contributors", substring = true))
        onNodeWithText("© OpenStreetMap contributors", substring = true).assertExists()
        row("Ann's").assertExists()
        row("Ann's: Lupine Hiking → Potato Hill").assertExists()
        onNodeWithText("Show all sports").assertDoesNotExist()
    }

    /** segments/path-page: a road of unknown surface takes the paved sign, its centre line under the name. */
    @Test
    fun aRoadTakesThePavedSign() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.pavedRoad) } }
        onNodeWithTag(TestTags.PLACE_SIGN_CENTRE_LINE, useUnmergedTree = true).assertExists()
        onNode(hasText("Road · ", substring = true) and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true)
            .assertExists()
    }

    /** segments/path-page: a closed segment adds the sign's Closed figure. */
    @Test
    fun aClosedSegmentShowsOnTheSign() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.conditions) } }
        onNode(hasText("Closed") and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true).assertExists()
    }

    /** segments/path-page: each raced row ends with its leader, and the viewer's place shows under the details only when they're ranked. */
    @Test
    fun rowsShowTheirLeaderAndTheViewersPlace() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.loaded) } }
        onNodeWithText("12:48").assertExists()
        onNodeWithText("Kate").assertExists()
        onNodeWithText("You: 14:02 · #12").assertExists()
        onNodeWithText("You: 4:31 · #1").assertExists()
        assertEquals(2, onAllNodesWithTag(TestTags.PATH_LEADER, useUnmergedTree = true).fetchSemanticsNodes().size)
    }

    @Test
    fun aRowWithNoLeaderHasNoColumn() = runComposeUiTest {
        val content = PathSamples.loaded.content.data
        val unraced = PathSamples.loaded.copy(content = ContentStates.loaded(content.copy(leaders = persistentListOf())))
        setContent { AppPreview { PathUi(unraced) } }
        row("Ann's").assertExists()
        onAllNodesWithTag(TestTags.PATH_LEADER, useUnmergedTree = true).assertCountEquals(0)
        onNodeWithText("You:", substring = true).assertDoesNotExist()
    }

    /** segments/path-profile: a trail with a profile shows its chart and says how much it climbs; one without shows neither. */
    @Test
    fun aProfileShowsItsChartAndTheClimb() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.profile) } }
        onNodeWithTag(TestTags.PATH_PROFILE).assertExists()
        onNodeWithText("Elevation").assertExists()
        onNodeWithText("2,969 ft up · 2,959 ft down").assertExists()
    }

    @Test
    fun withoutAProfileThereIsNoChart() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.loaded) } }
        onNodeWithTag(TestTags.PATH_PROFILE).assertDoesNotExist()
        onNodeWithText(" ft up ", substring = true).assertDoesNotExist()
    }

    @Test
    fun onAPhoneATapSelectsAndTheSelectedRowOpens() = runComposeUiTest {
        val events = mutableListOf<PathEvent>()
        setContent { AppPreview(platform = UiPlatform.Android) { PathUi(PathSamples.selected.copy(eventSink = { events += it })) } }
        val stretch = PathSamples.selected.groups[1].shown.uri
        row("Ann's: Lupine Hiking → Potato Hill").assertIsSelected().assert(hasClickLabel("Open"))
        row("Ann's").assertIsNotSelected().assert(hasClickLabel("Show on map"))
        row("Ann's").performClick()
        assertEquals(PathEvent.TapRow(PathSamples.selected.groups[0].shown.uri), events.last())
        row("Ann's: Lupine Hiking → Potato Hill").performClick()
        assertEquals(PathEvent.TapRow(stretch), events.last())
    }

    @Test
    fun withAPointerAClickOpens() = runComposeUiTest {
        val events = mutableListOf<PathEvent>()
        setContent { AppPreview(platform = UiPlatform.Desktop) { PathUi(PathSamples.loaded.copy(eventSink = { events += it })) } }
        row("Ann's").performClick()
        assertEquals(PathEvent.Open(PathSamples.loaded.groups[0].shown.uri), events.last())
    }

    @Test
    fun narrowedToOneSportItsChipsOfferAll() = runComposeUiTest {
        val events = mutableListOf<PathEvent>()
        setContent { AppPreview { PathUi(PathSamples.ride.copy(eventSink = { events += it })) } }
        onNode(hasText("All") and hasClickAction()).performClick()
        assertEquals(PathEvent.SportChanged(null), events.last())
    }

    @Test
    fun fewRowsOfferNoSearch() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.loaded) } }
        onNodeWithTag(TestTags.PATH_SEARCH).assertDoesNotExist()
    }

    @Test
    fun choosingALevelFromItsChip() = runComposeUiTest {
        val events = mutableListOf<PathEvent>()
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.filters.copy(eventSink = { events += it })) } }
        onNodeWithTag(TestTags.PATH_SEARCH).assertExists()
        onNode(hasContentDescription("Difficulty") and hasClickAction()).performClick()
        onNode(hasText("Difficult") and hasClickAction()).performClick()
        assertEquals(PathEvent.ToggleLevel(LevelOption(TrailRating.DIFFICULT)), events.last())
    }

    @Test
    fun aChosenFilterNamesItsCountAndNarrowsTheRows() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.filtered) } }
        onNode(hasContentDescription("Difficulty: Difficult") and hasClickAction()).assertExists()
        onNode(hasContentDescription("Sort: Shortest") and hasClickAction()).assertExists()
        onNodeWithText("Lower Bobsled").assertExists()
        onNodeWithText("Clarks").assertDoesNotExist()
    }

    @Test
    fun nothingMatchingOffersToClear() = runComposeUiTest {
        val events = mutableListOf<PathEvent>()
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.noMatches.copy(eventSink = { events += it })) } }
        onNodeWithText("No segments match").assertExists()
        onNodeWithText("No segments here yet").assertDoesNotExist()
        // On a phone it lies below the window's edge under the half-raised sheet, so the test runs its click action rather than tapping it.
        onNodeWithTag(TestTags.PATH_CLEAR_FILTERS).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(PathEvent.ClearFilters, events.last())
    }

    @Test
    fun nothingToListSaysSo() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.empty) } }
        onNodeWithText("No segments here yet").assertExists()
    }

    @Test
    fun sectionsListTheirRowsAndCollapse() = runComposeUiTest {
        val events = mutableListOf<PathEvent>()
        setContent {
            AppPreview(platform = UiPlatform.Desktop, units = UnitSystem.Imperial) {
                PathUi(PathSamples.sections.copy(options = PathFilterOptions(), eventSink = { events += it }))
            }
        }
        row("Through the Trees Trail").assert(hasClickLabel("Collapse Through the Trees Trail"))
        onNodeWithText("4.16 mi · Ride · Downhill only · 3 segments").assertExists()
        row("Rush › Through the Trees Trail → Canyon Hollow").assertExists()
        row("Through the Trees Trail").performClick()
        assertEquals(PathEvent.ToggleSection("Through the Trees Trail"), events.last())
        onNodeWithTag(TestTags.PATH_ALL_SECTIONS).assert(hasText("Collapse all")).performClick()
        assertEquals(PathEvent.SetAllSections(expanded = false), events.last())
    }

    @Test
    fun aCollapsedSectionHidesItsRowsAndAllSectionsExpands() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.sectionsCollapsed.copy(options = PathFilterOptions())) } }
        row("Through the Trees Trail").assert(hasClickLabel("Expand Through the Trees Trail"))
        row("Rush › Through the Trees Trail").assertDoesNotExist()
        row("Rush › Exit Stage Left").assertExists()
        onNodeWithTag(TestTags.PATH_ALL_SECTIONS).assert(hasText("Expand all"))
    }

    @Test
    fun oneSectionOffersNoAllSectionsControl() = runComposeUiTest {
        val one =
            PathSamples.sections.let {
                it.copy(
                    content = it.content.copy(data = it.content.data.copy(sectioned = it.content.data.sectioned.drop(1).toImmutableList())),
                )
            }
        setContent { AppPreview { PathUi(one) } }
        onNodeWithTag(TestTags.PATH_ALL_SECTIONS).assertDoesNotExist()
    }

    /** segments/trail-attributes: the Trail details start folded to one line, and the control unfolds the cards. */
    @Test
    fun trailDetailsStartFoldedAndUnfold() = runComposeUiTest {
        val events = mutableListOf<PathEvent>()
        setContent { AppPreview { PathUi(PathSamples.trail.copy(eventSink = { events += it })) } }
        onNodeWithText("70% paved · 30% gravel · Rough · Singletrack · Dogs on leash").assertExists()
        onNodeWithText("Difficulty").assertDoesNotExist()
        onNodeWithTag(TestTags.PATH_DETAILS_TOGGLE).assert(hasClickLabel("Show trail details")).performClick()
        assertEquals(PathEvent.ToggleDetails, events.last())
    }

    @Test
    fun unfoldedTrailDetailsShowTheirCards() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.trailExpanded) } }
        onNodeWithTag(TestTags.PATH_DETAILS_TOGGLE).assert(hasClickLabel("Hide trail details"))
        onNodeWithText("Difficulty").assertExists()
        onNodeWithText("Surface & width").assertExists()
        onNodeWithText("Access & season").assertExists()
    }

    @Test
    fun aTrailWithoutDetailsHasNoFold() = runComposeUiTest {
        setContent { AppPreview { PathUi(PathSamples.loaded) } }
        onNodeWithTag(TestTags.PATH_DETAILS_TOGGLE).assertDoesNotExist()
    }

    /** The row named [name]: clickable, unlike the bar's title of the same name. */
    private fun androidx.compose.ui.test.SemanticsNodeInteractionsProvider.row(name: String) = onNode(hasText(name) and hasClickAction())

    private fun hasClickLabel(label: String) =
        SemanticsMatcher("click label $label") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }
}
