package io.github.solcott.activitytracker.app.settings

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.profile.AiUse
import kotlin.test.Test
import kotlin.test.assertEquals

/** Settings → AI use (profile/ai-preference): three choices, Advanced's four uses, and another app's account-wide notice. */
@OptIn(ExperimentalTestApi::class)
class AiUseUiTest {
    @Test
    fun theChosenChoiceIsMarkedAndAnotherIsSent() = runComposeUiTest {
        val events = mutableListOf<AiUseEvent>()
        setContent { AppPreview { AiUseUi(AiUseSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })) } }
        onNodeWithText("Don't allow").assertIsSelected()
        onNodeWithText("No preference").assertIsNotSelected().performClick()
        assertEquals(AiUseEvent.Chosen(AiUseTexts.NONE), events.last())
    }

    @Test
    fun mixedMarksNoChoiceAndSaysWhy() = runComposeUiTest {
        setContent { AppPreview { AiUseUi(AiUseSamples.variants.getValue("mixed")) } }
        onNodeWithText("Allow").assertIsNotSelected()
        onNodeWithText("Don't allow").assertIsNotSelected()
        onNodeWithText("No preference").assertIsNotSelected()
        onNodeWithText("Advanced sets your uses differently", substring = true).assertExists()
    }

    @Test
    fun advancedOpensToEachUse() = runComposeUiTest {
        val events = mutableListOf<AiUseEvent>()
        setContent { AppPreview { AiUseUi(AiUseSamples.variants.getValue("mixed").copy(eventSink = { events += it })) } }
        onNodeWithText("Advanced").performScrollTo().performClick()
        onNodeWithText("Training").performScrollTo()
        onNodeWithText("Embeddings").performScrollTo()
        // The choice list's Allow comes first; the next is Training's segment.
        onAllNodesWithText("Allow")[1].performScrollTo().performClick()
        assertEquals(AiUseEvent.UseChanged(AiUse.TRAINING, true), events.last())
    }

    @Test
    fun anotherAppsAccountWidePreferenceShowsAsANotice() = runComposeUiTest {
        setContent { AppPreview { AiUseUi(AiUseSamples.variants.getValue("accountWide")) } }
        onNodeWithText("Set for your whole account by another app").assertExists()
        onNodeWithText("Training not allowed · Inference allowed").assertExists()
    }

    @Test
    fun withoutOneThereIsNoNotice() = runComposeUiTest {
        setContent { AppPreview { AiUseUi(AiUseSamples.all.getValue(SampleKind.LOADED)) } }
        onNodeWithText("Set for your whole account by another app").assertDoesNotExist()
        onAllNodesWithText("Don't allow").onFirst().assertExists()
    }
}
