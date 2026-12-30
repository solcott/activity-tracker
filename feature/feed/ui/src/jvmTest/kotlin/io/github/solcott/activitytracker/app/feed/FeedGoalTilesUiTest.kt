package io.github.solcott.activitytracker.app.feed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import io.github.solcott.activitytracker.app.goals.goalGlanceMet
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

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
    fun aMarksTileReadsAsItsBestAndWhatsLeft() = runComposeUiTest {
        setContent { AppPreview { FeedUi(FeedSamples.variants.getValue("goalMarks")) } }
        onNodeWithContentDescription("FTP 260 W · Now 248 W · 12 W to go").assertExists()
    }

    @Test
    fun everyTileIsOneHeight() = runComposeUiTest {
        // A bar, a session's marks, a mark's line and a met mark's, side by side.
        val goals = goalGlanceMet().let { it.copy(goals = (it.goals + GoalFixtures.december).toImmutableList()) }
        setContent {
            AppPreview { Box(Modifier.requiredWidth(1_200.dp)) { FeedGoalTiles(goals, onAll = {}, onGoal = {}, onMetPlay = {}) } }
        }
        val heights =
            listOf("Run 40 km a week", "runs a week", "under 4:00", "FTP 260 W", "in December").map {
                onNodeWithContentDescription(it, substring = true).fetchSemanticsNode().size.height
            }
        assertEquals(1, heights.toSet().size, "the tiles are $heights high")
    }

    @Test
    fun aMetTileSaysSoAndPlaysOnce() = runComposeUiTest {
        val events = mutableListOf<FeedEvent>()
        var state by mutableStateOf(withGoals.copy(goals = goalGlanceMet(celebrating = true)))
        state =
            state.copy(
                eventSink = { event ->
                    events += event
                    // As the presenter answers: the goal is no longer to celebrate, while its moment still runs.
                    if (event is FeedEvent.GoalMetPlayed) {
                        state = state.copy(goals = state.goals.run { copy(celebrating = (celebrating - event.uri).toImmutableSet()) })
                    }
                },
            )
        setContent { AppPreview { FeedUi(state) } }
        waitForIdle()
        onNodeWithContentDescription("41 of 40 km · Met", substring = true).assertExists()
        assertEquals(1, events.count { it == FeedEvent.GoalMetPlayed(GoalFixtures.runDistanceMet.uri.value) })
        state = state.copy(viewerDid = state.viewerDid + "x")
        waitForIdle()
        assertEquals(1, events.count { it == FeedEvent.GoalMetPlayed(GoalFixtures.runDistanceMet.uri.value) })
    }

    @Test
    fun aMetTileOutOfViewWaits() = runComposeUiTest {
        val events = mutableListOf<FeedEvent>()
        val goals = goalGlanceMet(celebrating = true)
        setContent {
            AppPreview { Box(Modifier.requiredWidth(200.dp)) { FeedGoalTiles(goals, {}, {}, { events += FeedEvent.GoalMetPlayed(it) }) } }
        }
        waitForIdle()
        assertEquals(listOf<FeedEvent>(FeedEvent.GoalMetPlayed(goals.shown.first().uri.value)), events)
    }

    @Test
    fun aGoalAlreadyCelebratedIsStill() = runComposeUiTest {
        val events = mutableListOf<FeedEvent>()
        setContent { AppPreview { FeedUi(withGoals.copy(goals = goalGlanceMet(), eventSink = { events += it })) } }
        waitForIdle()
        assertTrue(events.none { it is FeedEvent.GoalMetPlayed })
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
