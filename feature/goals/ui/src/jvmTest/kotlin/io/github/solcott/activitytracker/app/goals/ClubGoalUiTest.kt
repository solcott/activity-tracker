package io.github.solcott.activitytracker.app.goals

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ClubGoalUiTest {
    @Test
    fun aMemberWhoJoinedSeesTheTotalTheirShareAndTheirPlace() = runComposeUiTest {
        setContent { AppPreview { ClubGoalUi(ClubGoalSamples.loaded) } }
        onNodeWithText("10,000 km in December").assertExists()
        onNodeWithText("3,920 of 10,000 km").assertExists()
        onNodeWithText("You gave").assertExists()
        onNodeWithText("41").assertExists()
        onNodeWithText("38").assertExists()
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Your place"))
        onNodeWithText("Top riders").assertExists()
    }

    @Test
    fun aMemberWhoHasNotJoinedCanJoin() = runComposeUiTest {
        val events = mutableListOf<ClubGoalEvent>()
        val state = ClubGoalSamples.variants.getValue("notJoined")
        setContent { AppPreview { ClubGoalUi(state.copy(eventSink = { events += it })) } }
        onNodeWithText("Join").performClick()
        assertEquals(listOf<ClubGoalEvent>(ClubGoalEvent.Join), events)
    }

    @Test
    fun aNonMemberSeesNoFiguresOrRiders() = runComposeUiTest {
        setContent { AppPreview { ClubGoalUi(ClubGoalSamples.variants.getValue("nonMember")) } }
        onNodeWithText("3,920 of 10,000 km").assertExists()
        onNodeWithText("Riders counted").assertDoesNotExist()
        onNodeWithText("Top riders").assertDoesNotExist()
        onNodeWithContentDescription("More").assertDoesNotExist()
    }

    @Test
    fun anOwnerFindsEndAndDeleteInTheMenu() = runComposeUiTest {
        setContent { AppPreview { ClubGoalUi(ClubGoalSamples.variants.getValue("owner")) } }
        onNodeWithContentDescription("More").performClick()
        onNodeWithText("Leave goal").assertExists()
        onNodeWithText("End goal").assertExists()
        onNodeWithText("Delete goal").assertExists()
    }
}
