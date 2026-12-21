package io.github.solcott.activitytracker.app.onboarding

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Onboarding (profile/onboarding): Welcome started from Bluesky, then People you know only when anyone's in it. */
@OptIn(ExperimentalTestApi::class)
class OnboardingUiTest {
    @Test
    fun welcomeSaysItStartedFromBlueskyAndCountsTheSteps() = runComposeUiTest {
        val events = mutableListOf<OnboardingEvent>()
        setContent { AppPreview { OnboardingUi(OnboardingSamples.welcome.copy(eventSink = { events += it })) } }
        onNodeWithText("Welcome").assertExists()
        onNodeWithText("1 of 2").assertExists()
        onNodeWithText("We started your profile from Bluesky").assertExists()
        onNode(hasText("Continue") and hasClickAction()).assertIsEnabled().performClick()
        onNode(hasText("Skip") and hasClickAction()).performClick()
        assertEquals(listOf(OnboardingEvent.Continue, OnboardingEvent.Skip), events)
    }

    @Test
    fun withNoOneToFollowThereIsNoStepCount() = runComposeUiTest {
        setContent { AppPreview { OnboardingUi(OnboardingSamples.variants.getValue("welcomeAlone")) } }
        onNodeWithText("1 of 2").assertDoesNotExist()
        onNodeWithText("1 of 1").assertDoesNotExist()
    }

    @Test
    fun aBioOverTheLimitHoldsContinueBack() = runComposeUiTest {
        setContent { AppPreview { OnboardingUi(OnboardingSamples.variants.getValue("bioTooLong")) } }
        onNode(hasText("Continue") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun peopleYouKnowListsTheSuggestionsAndEndsWithDone() = runComposeUiTest {
        val events = mutableListOf<OnboardingEvent>()
        setContent { AppPreview { OnboardingUi(OnboardingSamples.people.copy(eventSink = { events += it })) } }
        onNodeWithText("People you know").assertExists()
        onNodeWithText("2 of 2").assertExists()
        onNodeWithText("Fay").assertExists()
        onNode(hasText("Done") and hasClickAction()).performClick()
        assertEquals(listOf<OnboardingEvent>(OnboardingEvent.Done), events)
    }
}
