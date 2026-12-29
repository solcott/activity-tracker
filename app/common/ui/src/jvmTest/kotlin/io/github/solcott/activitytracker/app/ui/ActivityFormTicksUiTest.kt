package io.github.solcott.activitytracker.app.ui

import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.edit.EditActivitySamples
import io.github.solcott.activitytracker.app.fixtures.fakeTickedRoute
import io.github.solcott.activitytracker.app.record.TickSheet
import io.github.solcott.activitytracker.app.record.TicksEvent
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.TickResult
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Routes strip's Add route list and the tick sheet (climbing/route-ticks), from the edit samples. */
@OptIn(ExperimentalTestApi::class)
class ActivityFormTicksUiTest {
    @Test
    fun addRouteListsTheCragsRoutesByGradeAndOffersAMissingOne() = runComposeUiTest {
        val events = mutableListOf<TicksEvent>()
        val field = EditActivitySamples.ticksAdding.copy(eventSink = { events += it })
        setContent {
            AppPreview {
                AppGroup(top = 0.dp, inset = 0.dp) { ActivityFormTicksStrip(field, isOpen = true, enabled = true, onToggle = {}) }
            }
        }
        onNodeWithText("Routes at Left Flank").assertExists()
        onNodeWithText("5.10").assertExists()
        onNodeWithText("5.12").assertExists()
        // A route this activity already ticks shows its result; Kaleidoscope isn't ticked.
        onNodeWithText("Redpoint").assertExists()
        onNodeWithText("Kaleidoscope").performClick()
        onNodeWithTag(ActivityFormTicksTags.ADD_MISSING).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(
            listOf(TicksEvent.PickRoute(field.add!!.cragRoutes.last().uri.value), TicksEvent.AddMissing),
            events,
        )
    }

    @Test
    fun aNewTicksSheetAddsWithAResultAndStepsFeltLike() = runComposeUiTest {
        val events = mutableListOf<TicksEvent>()
        setContent { AppPreview { TickSheetContent(EditActivitySamples.tickSheetNew, { events += it }) } }
        onNodeWithText("Return of Chris Snyder").assertExists()
        onNodeWithText("5.11c · Sport · 25 m · Left Flank").assertExists()
        onNodeWithText("Given 5.11c").assertExists()
        onNodeWithTag(ActivityFormTicksTags.REMOVE).assertDoesNotExist()
        onNodeWithText("More…").performClick()
        onNodeWithTag(ActivityFormTicksTags.FELT_EASIER).performClick()
        onNodeWithText("Add").performClick()
        assertEquals(listOf(TicksEvent.ChooseResult(""), TicksEvent.StepFelt(-1), TicksEvent.Confirm), events)
    }

    @Test
    fun anExistingTicksSheetOffersRemoveAndTheRarerResults() = runComposeUiTest {
        val events = mutableListOf<TicksEvent>()
        setContent { AppPreview { TickSheetContent(EditActivitySamples.tickSheetExisting, { events += it }) } }
        onNodeWithText("Done").assertExists()
        onNodeWithText("Pinkpoint").assertExists()
        onNodeWithText("Follow").assertExists()
        onNodeWithTag(ActivityFormTicksTags.REMOVE).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<TicksEvent>(TicksEvent.Remove), events)
    }

    @Test
    fun aBoulderProblemOffersSendAndNoMore() = runComposeUiTest {
        setContent { AppPreview { TickSheetContent(EditActivitySamples.tickSheetBoulder, {}) } }
        onNodeWithText("Send").assertExists()
        onNodeWithText("More…").assertDoesNotExist()
        onNodeWithText("Add").assertIsNotEnabled()
        onNodeWithTag(ActivityFormTicksTags.FELT)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun anUngradedRouteHasNoFeltLike() = runComposeUiTest {
        val sheet = TickSheet(fakeTickedRoute("The Project", null), existing = false, result = TickResult.ATTEMPT)
        setContent { AppPreview { TickSheetContent(sheet, {}) } }
        onNodeWithText("Felt like").assertDoesNotExist()
        onNodeWithTag(ActivityFormTicksTags.FELT).assertDoesNotExist()
    }
}
