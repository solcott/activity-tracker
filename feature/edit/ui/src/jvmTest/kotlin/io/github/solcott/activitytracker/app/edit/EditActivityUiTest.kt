package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.record.CragEvent
import io.github.solcott.activitytracker.app.record.EntryFigure
import io.github.solcott.activitytracker.app.record.TicksEvent
import io.github.solcott.activitytracker.app.record.VenueEvent
import io.github.solcott.activitytracker.app.record.VenueNearby
import io.github.solcott.activitytracker.app.ui.ActivityFormTags
import io.github.solcott.activitytracker.app.ui.ActivityFormTicksTags
import io.github.solcott.activitytracker.app.ui.EntryTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBarTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** Edit activity (feed/activity-visibility, ui/card-pages) from its samples: the cards, the save bar and the recording's rows. */
@OptIn(ExperimentalTestApi::class)
class EditActivityUiTest {
    @Test
    fun theSportStripOpensThePicker() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("full")) } }
        val before = onAllNodesWithText("Sport").fetchSemanticsNodes().size
        onNodeWithTag(ActivityFormTags.SPORT).performClick()
        waitForIdle()
        assertTrue(onAllNodesWithText("Sport").fetchSemanticsNodes().size > before, "the picker's field shows under the strip")
    }

    @Test
    fun theSaveBarNamesTwoChangesAndSaves() = runComposeUiTest {
        val events = mutableListOf<EditActivityEvent>()
        val state = EditActivitySamples.variants.getValue("twoChanges")
        setContent { AppPreview { EditActivityUi(state.copy(eventSink = { events += it })) } }
        onNodeWithText("2 changes").assertExists()
        onNodeWithText("Title, Who sees it").assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsEnabled().performClick()
        assertEquals(listOf<EditActivityEvent>(EditActivityEvent.Save), events)
    }

    /** record/manual-entry: one strip is open at a time, and the save bar names both; a recording has neither. */
    @Test
    fun aManualEntrysStripsOpenOneAtATime() = runComposeUiTest {
        var state by mutableStateOf(EditActivitySamples.variants.getValue("figuresChanged"))
        setContent { AppPreview { EditActivityUi(state) } }
        onNodeWithText("When, Figures").assertExists()
        onNodeWithTag(EntryTags.WHEN).performScrollTo().performClick()
        waitForIdle()
        onNodeWithTag(EntryTags.DATE).assertExists()
        onNodeWithTag(EntryTags.FIGURES).performScrollTo().performClick()
        waitForIdle()
        onNodeWithTag(EntryTags.figure(EntryFigure.Calories)).assertExists()
        onNodeWithTag(EntryTags.DATE).assertDoesNotExist()
        state = EditActivitySamples.variants.getValue("figuresWrong")
        onNodeWithText("Can’t save yet").assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsNotEnabled()
        state = EditActivitySamples.variants.getValue("full")
        onNodeWithTag(EntryTags.WHEN).assertDoesNotExist()
    }

    /** feed/bluesky-cross-post: only a posted activity's narrowing question offers to delete the post too. */
    @Test
    fun narrowingAPostedActivityOffersToDeleteThePost() = runComposeUiTest {
        val events = mutableListOf<EditActivityEvent>()
        val asking = EditActivitySamples.variants.getValue("confirmNarrowing").copy(eventSink = { events += it })
        var state by mutableStateOf(asking)
        setContent { AppPreview { EditActivityUi(state) } }
        onNodeWithText("Change and delete post").assertDoesNotExist()
        state = asking.copy(narrowingPost = true)
        onNodeWithText("Change and delete post").performClick()
        assertEquals(listOf<EditActivityEvent>(EditActivityEvent.ConfirmNarrowingDeletingPost), events)
        state = asking.copy(narrowingPost = true, canDeletePost = false)
        onNodeWithText("Change and delete post").assertDoesNotExist()
        onNodeWithText("sign in again first", substring = true).assertExists()
    }

    /** sites/crags: a climb's Crag strip reads its pick, and opened lists the track's crags, then None, then the search. */
    @Test
    fun aClimbsCragStripListsItsCragsAndPicks() = runComposeUiTest {
        val picks = mutableListOf<CragEvent>()
        val state = EditActivitySamples.variants.getValue("cragPicker")
        setContent { AppPreview { EditActivityUi(state.copy(crag = state.crag?.copy(eventSink = { picks += it }))) } }
        onNodeWithText("Drive-By Crag · your pick").assertExists()
        onNodeWithTag(ActivityFormTags.CRAG).performClick()
        waitForIdle()
        onNodeWithText("Left Flank").assertExists()
        onNodeWithText("None").performClick()
        onNodeWithText("Search crags").assertExists()
        assertEquals(listOf<CragEvent>(CragEvent.Pick(null)), picks)
    }

    /** sites/venues: a pool swim's Venue strip reads its pick, and opened lists the track's venue first, then theirs, Nearby, None. */
    @Test
    fun aPoolSwimsVenueStripListsItsVenuesAndAsks() = runComposeUiTest {
        val events = mutableListOf<VenueEvent>()
        val state = EditActivitySamples.variants.getValue("venuePicker")
        setContent { AppPreview { EditActivityUi(state.copy(venue = state.venue?.copy(eventSink = { events += it }))) } }
        onNodeWithText("Northwest Aquatics · your pick").assertExists()
        // Map's audience on the row, as every detail row shows its category's.
        onNodeWithTag(ActivityFormTags.VENUE_AUDIENCE, useUnmergedTree = true).assertContentDescriptionEquals("Visible to: Followers")
        onNodeWithTag(ActivityFormTags.VENUE).performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Your track starts here").assertExists()
        onNodeWithText("Pool · 3 sessions").assertExists()
        onNodeWithText("Find pools near you").assertExists()
        onNodeWithTag(ActivityFormTags.VENUE_USE_LOCATION).performScrollTo().performClick()
        onNodeWithText("Search venues").assertExists()
        assertTrue(VenueEvent.UseLocation in events)
    }

    /** Where there's no location (the web), the strip has no Nearby row; a ride has no Venue strip at all. */
    @Test
    fun noLocationNoNearbyRowAndARideHasNoStrip() = runComposeUiTest {
        var shown by mutableStateOf(EditActivitySamples.variants.getValue("venuePicker"))
        shown = shown.copy(venue = shown.venue?.copy(nearby = VenueNearby.Unavailable))
        setContent { AppPreview { EditActivityUi(shown) } }
        onNodeWithTag(ActivityFormTags.VENUE).performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Your track starts here").assertExists()
        onNodeWithTag(ActivityFormTags.VENUE_NEARBY).assertDoesNotExist()
        shown = EditActivitySamples.variants.getValue("full")
        waitForIdle()
        onNodeWithTag(ActivityFormTags.VENUE).assertDoesNotExist()
    }

    /** climbing/route-ticks: a climb's Routes strip reads its ticks, the Save bar names Routes, and a tick opens its sheet. */
    @Test
    fun aClimbsRoutesStripListsItsTicks() = runComposeUiTest {
        val events = mutableListOf<TicksEvent>()
        val state = EditActivitySamples.variants.getValue("ticked")
        setContent { AppPreview { EditActivityUi(state.copy(ticks = state.ticks?.copy(eventSink = { events += it }))) } }
        onNodeWithText("3 routes · hardest 5.11c").assertExists()
        onAllNodesWithText("Routes").fetchSemanticsNodes().isNotEmpty().let(::assertTrue)
        onNodeWithTag(ActivityFormTicksTags.STRIP).performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Redpoint · felt 5.11b").assertExists()
        onNodeWithText("Return of Chris Snyder").performClick()
        onNodeWithTag(ActivityFormTicksTags.ADD).performScrollTo().performClick()
        assertEquals(listOf(TicksEvent.OpenTick(2), TicksEvent.OpenAdd), events)
    }

    /** climbing/route-ticks: an indoor climb takes no ticks, so it has the Crag strip but no Routes strip. */
    @Test
    fun anIndoorClimbHasNoRoutesStrip() = runComposeUiTest {
        val ticked = EditActivitySamples.variants.getValue("ticked")
        setContent { AppPreview { EditActivityUi(ticked.copy(ticks = null, changes = persistentListOf())) } }
        onNodeWithTag(ActivityFormTags.CRAG).assertExists()
        onNodeWithTag(ActivityFormTicksTags.STRIP).assertDoesNotExist()
    }

    /** A run visits no crag: no strip. */
    @Test
    fun aRunHasNoCragStrip() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("full")) } }
        onNodeWithTag(ActivityFormTags.CRAG).assertDoesNotExist()
    }

    @Test
    fun nothingChangedLeavesSaveUnavailable() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("full")) } }
        onNodeWithText("No changes").assertExists()
        onNodeWithText("Nothing to save yet").assertExists()
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsNotEnabled()
    }

    @Test
    fun aChangeLocksTheRecordingsRows() = runComposeUiTest {
        val events = mutableListOf<EditActivityEvent>()
        val state = EditActivitySamples.variants.getValue("twoChanges")
        setContent { AppPreview { EditActivityUi(state.copy(eventSink = { events += it })) } }
        onNodeWithTag(EditActivityTags.SAVE_FIRST).performScrollTo().assertExists()
        onNodeWithText("Save your changes first").assertExists()
        onNodeWithTag(EditActivityTags.TRIM).assertIsNotEnabled()
        onNodeWithTag(EditActivityTags.COMBINE).assertIsNotEnabled()
        assertTrue(events.isEmpty())
    }

    @Test
    fun aVisibilityChangeWaitingToUploadSaysSoUnderWhoSeesIt() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("visibilityWaiting")) } }
        onNodeWithTag(EditActivityTags.VISIBILITY_WAITING).performScrollTo().assertExists()
    }

    @Test
    fun noVisibilityChangeWaitingShowsNoNote() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("full")) } }
        onNodeWithTag(EditActivityTags.VISIBILITY_WAITING).assertDoesNotExist()
    }

    @Test
    fun anUnlockedRowOpensItsScreen() = runComposeUiTest {
        val events = mutableListOf<EditActivityEvent>()
        val state = EditActivitySamples.variants.getValue("full")
        setContent { AppPreview { EditActivityUi(state.copy(eventSink = { events += it })) } }
        onNodeWithTag(EditActivityTags.COMBINE).performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<EditActivityEvent>(EditActivityEvent.OpenCombine), events)
    }

    @Test
    fun aDescriptionPastItsLimitKeepsItsStripOpenAndHoldsSaveBack() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("pastLimit")) } }
        onNodeWithTag(AppSaveBarTags.SAVE).assertIsNotEnabled()
        onNodeWithText("Description").assertExists()
        onNodeWithTag(ActivityFormTags.TITLE).performClick()
        waitForIdle()
        onNodeWithText("Description").assertExists()
    }

    /** feed/formy-adoption: a workout brought in from another app says under Who sees it that the app keeps its copy public. */
    @Test
    fun whoSeesItNamesTheAppThatKeepsItPublic() = runComposeUiTest {
        setContent { AppPreview { EditActivityUi(EditActivitySamples.variants.getValue("keptPublic")) } }
        onNodeWithText("Kimbia keeps this workout public, whatever you choose here.").performScrollTo().assertExists()
    }
}
