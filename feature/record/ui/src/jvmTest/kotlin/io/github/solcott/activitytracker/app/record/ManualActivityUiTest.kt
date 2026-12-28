package io.github.solcott.activitytracker.app.record

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.edit.EditActivitySamples
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.ActivityFormTags
import io.github.solcott.activitytracker.app.ui.ActivityFormTicksTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.data.units.formatWhole
import kotlin.test.Test
import kotlin.test.assertEquals

/** What manual entry says when the athlete can't choose who sees an activity (spaces/client-protocol), and its description field. */
@OptIn(ExperimentalTestApi::class)
class ManualActivityUiTest {
    @Test
    fun aPdsWithoutSpacesSaysTheServerCantNotToSignInAgain() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.all.getValue("spacesUnsupported")) } }
        onNodeWithTag(ActivityFormTags.VISIBILITY).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("Your server doesn't support private activities yet, so they're Public.").assertExists()
        onNodeWithText("Your server doesn't support private activities and details yet", substring = true).assertExists()
        onNodeWithText("Sign in again", substring = true).assertDoesNotExist()
    }

    @Test
    fun aSessionFromBeforeTheSpaceScopeIsAskedToSignInAgain() = runComposeUiTest {
        val state = ManualActivitySamples.all.getValue(SampleKind.LOADED).copy(visibility = VisibilityFields(canChoose = false))
        setContent { AppPreview { ManualActivityUi(state) } }
        onNodeWithTag(ActivityFormTags.VISIBILITY).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("Sign in again to choose who sees your activities", substring = true).assertExists()
    }

    @Test
    fun theDescriptionIsShownToEdit() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.variants.getValue("full")) } }
        onNodeWithText("Evening Ride · Easy spin along the river.").assertExists()
        onNodeWithTag(ActivityFormTags.TITLE).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("Description").assertExists()
        onNodeWithText("Easy spin along the river.").assertExists()
    }

    @Test
    fun aDescriptionPastItsLimitShowsItsCounterAndHoldsSaveBack() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.variants.getValue("tooLong")) } }
        onNodeWithTag(ActivityFormTags.TITLE).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("${formatWhole(1_005L)}/${formatWhole(1_000L)}").assertExists()
        onNode(hasText("Save") and hasClickAction()).assertIsNotEnabled()
    }

    /** ui/card-pages, Adding a ride by hand: the figures, the sport, Photos with Add, then title and description, gear and who sees it. */
    @Test
    fun theFormIsTheSharedActivityForm() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.variants.getValue("full")) } }
        onNodeWithTag(ActivityFormTags.FIGURES).assertExists()
        onNodeWithText("Minutes").assertExists()
        onNodeWithTag(ActivityFormTags.PHOTOS).assertExists()
        onNodeWithTag(ActivityFormTags.ADD_PHOTOS).assertExists()
        onNodeWithTag(ActivityFormTags.SPORT).assertExists()
        onNodeWithTag(ActivityFormTags.GEAR).assertExists()
        onNodeWithTag(ActivityFormTags.VISIBILITY).assertExists()
    }

    /** adopt-save-bar, A create form held: with no duration the bar says one is needed and Save is unavailable. */
    @Test
    fun withNoDurationTheBarSaysOneIsNeeded() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.all.getValue(SampleKind.INVALID)) } }
        onNodeWithText("Enter a duration to save").assertExists()
        onNode(hasText("Save") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun aFilledFormSavesFromTheBarSayingWhatItSaves() = runComposeUiTest {
        var sent: ManualActivityEvent? = null
        setContent {
            AppPreview { ManualActivityUi(ManualActivitySamples.all.getValue(SampleKind.LOADED).copy(eventSink = { sent = it })) }
        }
        onNodeWithText("Saves to your log").assertExists()
        onNode(hasText("Save") and hasClickAction()).assertIsEnabled().performClick()
        assertEquals(ManualActivityEvent.Save, sent)
    }

    private fun sample(name: String) = ManualActivitySamples.variants.getValue(name)

    /** record/manual-entry, A climb: its strips under Sport, each with its line. */
    @Test
    fun aClimbShowsItsCragRoutesAndVenue() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(sample("climb")) } }
        onNodeWithText("Left Flank · your pick").assertExists()
        onNodeWithText("3 routes · hardest 5.11c").assertExists()
        onNodeWithTag(ActivityFormTags.VENUE).assertExists()
        onNodeWithTag(ActivityFormTags.DIVE_SITE).assertDoesNotExist()
    }

    /** The keyboard goes down the sport's card, across Photos and on through the last one, and back. */
    @Test
    fun tabGoesThroughBothCardsInOrder() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(sample("climb")) } }
        val stops =
            listOf(
                ActivityFormTags.SPORT,
                ActivityFormTags.CRAG,
                ActivityFormTicksTags.STRIP,
                ActivityFormTags.VENUE,
                ActivityFormTags.ADD_PHOTOS,
                ActivityFormTags.TITLE,
                ActivityFormTags.GEAR,
                ActivityFormTags.VISIBILITY,
            )
        onNodeWithTag(stops.first()).requestFocus()
        stops.zipWithNext { from, to ->
            onNodeWithTag(from).assertIsFocused().performKeyInput { pressKey(Key.Tab) }
            onNodeWithTag(to).assertIsFocused()
        }
    }

    /** sites/crags, Your crags: opened and picked from the keyboard alone. */
    @Test
    fun aCragIsPickedByKeyboard() = runComposeUiTest {
        val events = mutableListOf<CragEvent>()
        val yours = ManualActivitySamples.yourCrags.copy(eventSink = { events += it })
        setContent { AppPreview { ManualActivityUi(sample("climb").copy(crag = yours)) } }
        onNodeWithTag(ActivityFormTags.CRAG).requestFocus().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onNodeWithText("Your crags").assertExists()
        onNodeWithText("12 visits").assertExists()
        onNodeWithTag(ActivityFormTags.CRAG).performKeyInput { pressKey(Key.Tab) }
        onNode(isFocused()).assertTextContains("Left Flank").performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(listOf<CragEvent>(CragEvent.Pick(yours.yours.first().uri)), events)
    }

    /** climbing/route-ticks: a tick opens the shared tick sheet over the form. */
    @Test
    fun aRouteOpensTheTickSheet() = runComposeUiTest {
        val events = mutableListOf<TicksEvent>()
        var state by mutableStateOf(sample("climb"))
        state = state.copy(ticks = state.ticks?.copy(eventSink = { events += it }))
        setContent { AppPreview { ManualActivityUi(state) } }
        onNodeWithTag(ActivityFormTicksTags.STRIP).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("Return of Chris Snyder").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<TicksEvent>(TicksEvent.OpenTick(2)), events)
        state = state.copy(ticks = state.ticks?.copy(sheet = EditActivitySamples.tickSheetNew))
        waitForIdle()
        onNodeWithText("Clipped the chains at last").assertExists()
    }

    /** sites/venues: opening the strip asks for no location; only Use my location does. */
    @Test
    fun theLocationIsAskedForOnlyOnTheTap() = runComposeUiTest {
        val events = mutableListOf<VenueEvent>()
        val state = sample("poolSwim")
        setContent { AppPreview { ManualActivityUi(state.copy(venue = state.venue?.copy(eventSink = { events += it }))) } }
        onNodeWithTag(ActivityFormTags.VENUE).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("Pool · 14 sessions").assertExists()
        onNodeWithText("Your track starts here").assertDoesNotExist()
        assertEquals(0, events.count { it == VenueEvent.UseLocation })
        onNodeWithTag(ActivityFormTags.VENUE_USE_LOCATION).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(1, events.count { it == VenueEvent.UseLocation })
    }

    /** A dive's site is a strip under Sport, on Add and on an imported dive alike, and out of Title and description. */
    @Test
    fun aDivesSiteIsAStripOfItsOwn() = runComposeUiTest {
        var imported by mutableStateOf(false)
        setContent {
            AppPreview {
                if (imported) ImportActivityUi(ImportActivitySamples.variants.getValue("diveZone")) else ManualActivityUi(sample("dive"))
            }
        }
        for (site in listOf("Ginnie Springs", "Blue Hole")) {
            imported = site == "Blue Hole"
            waitForIdle()
            onNodeWithTag(ActivityFormTags.DIVE_SITE).performScrollTo().assertTextContains(site)
            onNodeWithTag(ActivityFormTags.TITLE).performSemanticsAction(SemanticsActions.OnClick)
            onNodeWithText("Description").assertExists()
            onAllNodesWithText("Dive site").assertCountEquals(1)
        }
    }
}
