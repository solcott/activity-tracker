package io.github.solcott.activitytracker.app.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.lexicon.app.Visibility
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

    @Test
    fun welcomeAsksWhoSeesNewActivitiesWithPublicChosen() = runComposeUiTest {
        val events = mutableListOf<VisibilityEvent>()
        val audience = VisibilityFields(eventSink = { events += it })
        setContent { AppPreview { OnboardingUi(OnboardingSamples.welcome.copy(audience = audience)) } }
        onNodeWithText("Public").performScrollTo().assertIsSelected()
        onNodeWithText("Followers").performScrollTo().performClick()
        assertEquals(listOf<VisibilityEvent>(VisibilityEvent.ActivityChanged(Visibility.FOLLOWERS)), events)
    }

    @Test
    fun onlyTheSecondPageHasABackButtonWhichReturnsToTheFirst() = runComposeUiTest {
        val events = mutableListOf<OnboardingEvent>()
        var state by mutableStateOf(OnboardingSamples.welcome.copy(eventSink = { events += it }))
        setContent { AppPreview { OnboardingUi(state) } }
        onNodeWithTag(TestTags.BACK, useUnmergedTree = true).assertDoesNotExist()
        state = OnboardingSamples.people.copy(eventSink = { events += it })
        onNodeWithTag(TestTags.BACK, useUnmergedTree = true).performClick()
        assertEquals(listOf<OnboardingEvent>(OnboardingEvent.Back), events)
    }
}
