package io.github.solcott.activitytracker.app.profile

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The profile's Goals card: the athlete's own with this week's line, a follower's without it, and none without goals (goals/goals-page).
 */
@OptIn(ExperimentalTestApi::class)
class ProfileGoalsUiTest {
    @Test
    fun theOwnerSeesThisWeeksLine() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        val own = ProfileSamples.variants.getValue("ownGoals")
        setContent { AppPreview { ProfileUi(own.copy(eventSink = { events += it })) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("This week: 18 km and 1 run to go"))
        onNodeWithText("All goals").performClick()
        assertEquals(ProfileEvent.OpenGoals, events.last())
    }

    @Test
    fun aFollowerSeesTheGoalsWithoutTheWeek() = runComposeUiTest {
        setContent { AppPreview { ProfileUi(ProfileSamples.variants.getValue("goals")) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("All goals"))
        onNodeWithText("This week: 18 km and 1 run to go").assertDoesNotExist()
    }

    @Test
    fun noGoalsNoCard() = runComposeUiTest {
        setContent { AppPreview { ProfileUi(ProfileSamples.loaded) } }
        onNodeWithText("All goals").assertDoesNotExist()
    }
}
