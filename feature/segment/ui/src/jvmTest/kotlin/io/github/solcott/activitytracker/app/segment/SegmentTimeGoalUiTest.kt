package io.github.solcott.activitytracker.app.segment

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** The athlete's time goal ending the segment page's efforts (goals/goal-marks). */
@OptIn(ExperimentalTestApi::class)
class SegmentTimeGoalUiTest {
    @Test
    fun theTimeGoalEndsTheEffortsAndOpensTheGoal() = runComposeUiTest {
        val sent = mutableListOf<SegmentEvent>()
        val state = SegmentSamples.variants.getValue(SegmentSamples.TIME_GOAL).copy(eventSink = { sent += it })
        setContent { AppPreview { SegmentUi(state) } }
        onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Your goal: under 4:00", substring = true))
        onNode(hasText("Your goal: under 4:00", substring = true) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf<SegmentEvent>(SegmentEvent.TimeGoal), sent.filterIsInstance<SegmentEvent.TimeGoal>())
    }

    @Test
    fun aPageWithNoTimeGoalReadsNoGoalRow() = runComposeUiTest {
        setContent { AppPreview { SegmentUi(SegmentSamples.loaded) } }
        onNodeWithText("Your goal", substring = true).assertDoesNotExist()
        onNodeWithText("Set a time goal").assertDoesNotExist()
    }
}
