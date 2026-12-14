package io.github.solcott.activitytracker.app.profile

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** The profile's Climbing card (climbing/route-ticks): its figures and line, opening the pyramid, and none without visible sends. */
@OptIn(ExperimentalTestApi::class)
class ProfileClimbingUiTest {
    @Test
    fun theCardShowsTheHardestAndTheSendsAndOpensThePyramid() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        val climbing = ProfileSamples.variants.getValue("climbing")
        setContent { AppPreview { ProfileUi(climbing.copy(eventSink = { events += it })) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("47 sends in 12 months"))
        onNodeWithText("Hardest route").assertExists()
        onNodeWithText("Hardest boulder").assertExists()
        onNodeWithText("47 sends in 12 months").performClick()
        assertEquals(ProfileEvent.OpenClimbing, events.last())
    }

    @Test
    fun noVisibleSendsNoCard() = runComposeUiTest {
        setContent { AppPreview { ProfileUi(ProfileSamples.loaded) } }
        onNodeWithTag(CLIMBING_CARD_TAG).assertDoesNotExist()
    }
}
