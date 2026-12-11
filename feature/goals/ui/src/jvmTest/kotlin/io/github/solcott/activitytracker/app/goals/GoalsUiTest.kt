package io.github.solcott.activitytracker.app.goals

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Goals page, a goal's page, the form and Pause goals (goals/goals-page, goals/goal-pauses). */
@OptIn(ExperimentalTestApi::class)
class GoalsUiTest {
    @Test
    fun thePageShowsThisWeekAndTheLongerGoals() = runComposeUiTest {
        setContent { AppPreview { GoalsUi(GoalsSamples.loaded) } }
        onAllNodesWithText("Run 40 km a week")[0].assertExists()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Ride 600 km in December"))
        onNodeWithText("Ride 600 km in December").assertExists()
    }

    @Test
    fun onlyTheAthletesOwnPageShowsTheWeekStrip() = runComposeUiTest {
        var own by mutableStateOf(true)
        setContent { AppPreview { GoalsUi(if (own) GoalsSamples.loaded else GoalsSamples.variants.getValue("others")) } }
        onNode(hasContentDescription("Activities counted on 2 days this week")).assertExists()
        own = false
        onNode(hasContentDescription("Activities counted on 2 days this week")).assertDoesNotExist()
        onAllNodesWithText("Run 40 km a week")[0].assertExists()
    }

    @Test
    fun aSkippedWeekOffersUndo() = runComposeUiTest {
        val events = mutableListOf<GoalsEvent>()
        val skipped = GoalsSamples.variants.getValue("skipped")
        setContent { AppPreview { GoalsUi(skipped.copy(eventSink = { events += it })) } }
        onNodeWithText("Undo").performClick()
        assertEquals(GoalsEvent.Skip(GoalFixtures.runDistance.uri.value, undo = true), events.single())
    }

    @Test
    fun aGoalOpensItsPage() = runComposeUiTest {
        val events = mutableListOf<GoalsEvent>()
        setContent { AppPreview { GoalsUi(GoalsSamples.loaded.copy(eventSink = { events += it })) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Ride 600 km in December"))
        onNodeWithText("Ride 600 km in December").performClick()
        assertEquals(GoalsEvent.Open(GoalFixtures.december.uri.value), events.single())
    }

    @Test
    fun theOwnersGoalPageEndsWithEndThisGoal() = runComposeUiTest {
        val events = mutableListOf<GoalDetailEvent>()
        setContent { AppPreview { GoalDetailUi(GoalDetailSamples.loaded.copy(eventSink = { events += it })) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("End this goal"))
        onNodeWithText("End this goal").performClick()
        assertEquals(GoalDetailEvent.End, events.single())
    }

    @Test
    fun theFormNamesWhoSeesIt() = runComposeUiTest {
        setContent { AppPreview { NewGoalUi(NewGoalSamples.loaded) } }
        onNodeWithText("Who sees it").performScrollTo().assertExists()
    }

    @Test
    fun pausingTicksEveryGoal() = runComposeUiTest {
        setContent { AppPreview { GoalPausesUi(GoalPausesSamples.loaded) } }
        onAllNodesWithText("Run 40 km a week")[0].assertExists()
    }

    @Test
    fun choosingPauseSendsItAndItsDateCanBeCleared() = runComposeUiTest {
        val events = mutableListOf<GoalDetailEvent>()
        val choosing = GoalDetailSamples.variants.getValue("choosingPause")
        setContent { AppPreview { GoalDetailUi(choosing.copy(eventSink = { events += it })) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Jan 4, 2027"))
        onNodeWithText("Clear").performClick()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Pause"))
        onNodeWithText("Pause").performClick()
        assertEquals(listOf(GoalDetailEvent.PauseUntilChanged(null), GoalDetailEvent.PauseChosen(GoalPauseChoice.Pause)), events)
    }

    @Test
    fun addGoalSavesTheForm() = runComposeUiTest {
        val events = mutableListOf<NewGoalEvent>()
        setContent { AppPreview { NewGoalUi(NewGoalSamples.loaded.copy(eventSink = { events += it })) } }
        onNodeWithText("Add goal").performClick()
        assertEquals(NewGoalEvent.Save, events.single())
    }
}
