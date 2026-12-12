package io.github.solcott.activitytracker.app.goals

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class NewClubGoalUiTest {
    @Test
    fun theFormNamesTheClubAndWhoWillSeeTheGoal() = runComposeUiTest {
        setContent { AppPreview { NewClubGoalUi(NewClubGoalSamples.loaded) } }
        onNodeWithText("New club goal").assertExists()
        onNodeWithText("Lone Peak Riders").assertExists()
        onNodeWithText("Add goal").assertExists()
    }

    @Test
    fun choosingASportSendsIt() = runComposeUiTest {
        val events = mutableListOf<NewClubGoalEvent>()
        setContent { AppPreview { NewClubGoalUi(NewClubGoalSamples.loaded.copy(eventSink = { events += it })) } }
        onNodeWithText("Every club sport").performClick()
        assertEquals(listOf<NewClubGoalEvent>(NewClubGoalEvent.SportChosen(null)), events)
    }

    @Test
    fun theFormSaysWhatTheClubDidInTheTwoSpansBefore() = runComposeUiTest {
        setContent { AppPreview { NewClubGoalUi(NewClubGoalSamples.variants.getValue("recentSpans")) } }
        onNodeWithText("In the last two 31-day spans the club did", substring = true).assertExists()
    }

    @Test
    fun anEndedGoalSaysItCannotBeChanged() = runComposeUiTest {
        setContent { AppPreview { NewClubGoalUi(NewClubGoalSamples.variants.getValue("ended")) } }
        onNodeWithText("This goal has ended, so it can't be changed.").assertExists()
    }
}
