package io.github.solcott.activitytracker.app.feed

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.goals.GoalFixtures
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The athlete's goal tiles at the head of their Following feed, and none without goals in progress (goals/goals-page). */
@OptIn(ExperimentalTestApi::class)
class FeedGoalTilesUiTest {
    private val withGoals = FeedSamples.variants.getValue("goals")

    @Test
    fun ownGoalsHeadTheFeedAndOpen() = runComposeUiTest {
        val events = mutableListOf<FeedEvent>()
        setContent { AppPreview { FeedUi(withGoals.copy(eventSink = { events += it })) } }
        onNodeWithText("Your goals").assertExists()
        // Without the feed filter's sub-screen (composeApp's), the bar overlaps the list's first row here, so a pointer click would land on
        // the bar: send the button's own click.
        onNodeWithText("All goals").performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithContentDescription("Run 40 km a week", substring = true).performClick()
        assertEquals(listOf(FeedEvent.OpenGoals, FeedEvent.OpenGoal(GoalFixtures.runDistance.uri.value)), events)
    }

    @Test
    fun theFirstDayStandsClearOfTheGoals() = runComposeUiTest {
        setContent { AppPreview { FeedUi(withGoals) } }
        val tile = onNodeWithContentDescription("Run 40 km a week", substring = true, useUnmergedTree = true).getBoundsInRoot()
        val day =
            onAllNodes(isHeading().and(!hasText("Your goals")))
                .fetchSemanticsNodes()
                .map { it.boundsInRoot.top }
                .filter {
                    it > with(density) { tile.bottom.toPx() }
                }
        assertTrue(
            day.min() - with(density) { tile.bottom.toPx() } >= with(density) { 16.dp.toPx() },
            "the day's heading touches the goals",
        )
    }

    @Test
    fun aMarksTileReadsAsItsBestAndTarget() = runComposeUiTest {
        setContent { AppPreview { FeedUi(FeedSamples.variants.getValue("goalMarks")) } }
        onNodeWithContentDescription("248 of 260 W", substring = true).assertExists()
    }

    @Test
    fun aClubGoalsTileReadsAsTheClubAndItsTotal() = runComposeUiTest {
        setContent { AppPreview { FeedUi(FeedSamples.variants.getValue("goalClub")) } }
        onNodeWithContentDescription("Lone Peak Riders · 10,000 km in December · 3,920 of 10,000 km", substring = true).assertExists()
    }

    @Test
    fun noGoalsNoTiles() = runComposeUiTest {
        setContent { AppPreview { FeedUi(FeedSamples.loaded) } }
        onNodeWithText("Your goals").assertDoesNotExist()
    }
}
