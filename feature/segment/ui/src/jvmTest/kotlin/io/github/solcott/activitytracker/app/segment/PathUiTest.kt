package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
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
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.preview.RecordingUriHandler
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

    /** segments/path-page: beside the map the profile is docked, so narrowing the window opens the list on it, not just past it. */
    @Test
    fun narrowingTheWindowOpensTheListOnItsProfile() = runComposeUiTest {
        var width by mutableStateOf(1000.dp)
        setContent { AppPreview(width = null) { Box(Modifier.size(width, 440.dp)) { PathUi(PathSamples.profile) } } }
        waitForIdle()
        width = 390.dp
        onNodeWithTag(TestTags.PATH_PROFILE).assertIsDisplayed()
        onNodeWithText("Elevation").assertIsDisplayed()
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

    // Whitewater sections (segments/path-page).

    private fun SemanticsNodeInteractionsProvider.inFlow(text: String) =
        onNode(hasText(text) and hasAnyAncestor(hasTestTag(TestTags.RIVER_FLOW)), useUnmergedTree = true)

    @Test
    fun westwaterCanyonTakesTheWaterSignWithItsClass() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.section) } }
        onNode(hasText("Whitewater · Paddle") and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true).assertExists()
        onNodeWithTag(TestTags.PLACE_SIGN_TILE)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Class III, hardest rapid IV")))
        onNode(hasText("9 ft/mi") and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true).assertExists()
    }

    @Test
    fun runnableAndRising() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.section) } }
        inFlow("Runnable").assertExists()
        inFlow("4,860 cfs").assertExists()
        inFlow("Rising").assertExists()
        inFlow("USGS gauge · Colorado River near CO-UT state line\u00A0·\u00A025\u00A0min\u00A0ago").assertExists()
        onNodeWithTag(TestTags.RIVER_FLOW_BAR, useUnmergedTree = true).assertExists()
    }

    @Test
    fun theGaugeLineOpensItsUsgsPage() = runComposeUiTest {
        val links = RecordingUriHandler()
        setContent { AppPreview(units = UnitSystem.Imperial, uriHandler = links) { PathUi(PathSamples.section) } }
        onNodeWithTag(TestTags.RIVER_GAUGE_LINE).performClick()
        assertEquals(listOf("https://waterdata.usgs.gov/monitoring-location/USGS-09163500/"), links.opened)
    }

    @Test
    fun closedSection() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.sectionClosed) } }
        val flow = onNodeWithTag(TestTags.RIVER_FLOW).fetchSemanticsNode().positionInRoot.y
        val closed =
            onNode(hasText("Closed", substring = true) and hasAnyAncestor(hasTestTag(PATH_CONDITIONS_TAG)), useUnmergedTree = true)
                .fetchSemanticsNode()
                .positionInRoot
                .y
        assertTrue(closed < flow, "the official status leads, then the flow")
        inFlow("Runnable").assertExists()
    }

    @Test
    fun lowFlow() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.sectionLow) } }
        // The word, and the bar's label under it.
        assertEquals(
            2,
            onAllNodes(hasText("Low") and hasAnyAncestor(hasTestTag(TestTags.RIVER_FLOW)), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .size,
        )
        inFlow("1,120 cfs").assertExists()
        inFlow("Falling").assertExists()
        inFlow("1,500 – 12,000 cfs").assertExists()
        inFlow("High").assertExists()
    }

    @Test
    fun staleReading() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.sectionStale) } }
        inFlow("4,860 cfs").assertExists()
        inFlow("Last reading\u00A07\u00A0hours\u00A0ago\u00A0· USGS gauge · Colorado River near CO-UT state line").assertExists()
        inFlow("Runnable").assertDoesNotExist()
        inFlow("Rising").assertDoesNotExist()
        onNodeWithTag(TestTags.RIVER_FLOW_BAR, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun noRange() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.sectionNoRange) } }
        inFlow("4,860 cfs").assertExists()
        inFlow("Steady").assertExists()
        inFlow("Runnable").assertDoesNotExist()
        onNodeWithTag(TestTags.RIVER_FLOW_BAR, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun noGauge() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.sectionNoGauge) } }
        inFlow("No flow gauge for this section.").assertExists()
        // Its rapids still count on the sign, from the view the AppView serves without a gauge.
        onNode(hasText("Rapids") and hasAnyAncestor(hasTestTag(TestTags.PLACE_SIGN)), useUnmergedTree = true).assertExists()
    }

    @Test
    fun theFlowTakesNoRedAmberGreenOrViolet() {
        for (dark in listOf(false, true)) {
            runComposeUiTest {
                var colors: RiverFlowColors? = null
                setContent { AppPreview(darkTheme = dark, units = UnitSystem.Imperial) { colors = RiverFlowColors.current() } }
                waitForIdle()
                checkNotNull(colors).all.forEach { color ->
                    // Neutral: its channels within a few percent of each other, whatever the brand's tint.
                    val channels = listOf(color.red, color.green, color.blue)
                    assertTrue(channels.max() - channels.min() < NEUTRAL_SPREAD, "$color isn't neutral (dark $dark)")
                }
            }
        }
    }

    @Test
    fun elevenRapids() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.section) } }
        list().performScrollToNode(hasText("Rapids · 11"))
        onNodeWithText("Rapids · 11").assertExists()
        list().performScrollToNode(hasText("Show all 11"))
        onNodeWithText("Show all 11").assertExists()
        list().performScrollToNode(hasText("Along the way · 3"))
        val rapids = onNodeWithText("Rapids · 11").fetchSemanticsNode().positionInRoot.y
        val along = onNodeWithText("Along the way · 3").fetchSemanticsNode().positionInRoot.y
        assertTrue(rapids < along, "the Rapids card comes before Along the way")
        // Rapids aren't listed along the way: the put-in, the portage and the take-out.
        list().performScrollToNode(hasTestTag(TestTags.AMENITY_ROW) and spokenStart("Cisco Landing"))
        onNode(hasTestTag(TestTags.AMENITY_ROW) and spokenStart("Portage")).assertExists()
    }

    @Test
    fun anOpenRapidReadsItsClassAndDescriptionWithNoDirections() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.sectionRapidSelected) } }
        list().performScrollToNode(hasText("The Room of Doom", substring = true))
        val skull = onNode(hasTestTag(TestTags.AMENITY_ROW) and spokenStart("Class IV rapid, Skull")).fetchSemanticsNode()
        assertEquals("Class IV rapid, Skull, 8.6 miles in", skull.config[SemanticsProperties.ContentDescription].single())
        onNode(hasTestTag(TestTags.AMENITY_ROW) and spokenStart("Class IV rapid, Skull")).assertIsSelected()
        onNodeWithTag(TestTags.AMENITY_DIRECTIONS).assertDoesNotExist()
        // Every row shows: Skull is the eighth.
        onNodeWithText("Show all 11").assertDoesNotExist()
    }

    @Test
    fun theMapDrawsRapidNumeralsAndChevrons() = runComposeUiTest {
        setContent { AppPreview(units = UnitSystem.Imperial) { PathUi(PathSamples.section) } }
        onNodeWithTag(TestTags.DOWNSTREAM_CHEVRONS, useUnmergedTree = true).assertExists()
        onNode(hasTestTag(TestTags.AMENITY_MAP_MARK) and hasAnyDescendant(hasText("IV")), useUnmergedTree = true).assertExists()
    }

    private fun SemanticsNodeInteractionsProvider.list() = onAllNodes(hasScrollAction()).onFirst()

    private fun spokenStart(start: String) =
        SemanticsMatcher("spoken starts with $start") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.startsWith(start) } == true
        }

    /** The row named [name]: clickable, unlike the bar's title of the same name. */
    private fun androidx.compose.ui.test.SemanticsNodeInteractionsProvider.row(name: String) = onNode(hasText(name) and hasClickAction())

    private fun hasClickLabel(label: String) =
        SemanticsMatcher("click label $label") { it.config.getOrNull(SemanticsActions.OnClick)?.label == label }
}

/** How far apart a neutral colour's channels may be. */
private const val NEUTRAL_SPREAD = 0.06f
