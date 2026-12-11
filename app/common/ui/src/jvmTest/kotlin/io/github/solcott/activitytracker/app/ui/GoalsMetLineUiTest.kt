package io.github.solcott.activitytracker.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.GoalMet
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

/** An activity card's goals-met line (goals/goal-met-marks, feed/feed-cards). */
@OptIn(ExperimentalTestApi::class)
class GoalsMetLineUiTest {
    private val weekly = GoalMet(kind = "volume", measure = "distance", every = "week")

    @Test
    fun aMetGoalIsSaidInInkNeverTheKudosColour() = runComposeUiTest {
        var kudos = Color.Unspecified
        setContent {
            AppPreview {
                kudos = MaterialTheme.colorScheme.tertiary
                ActivityCard(
                    fakeActivity().copy(goalsMet = listOf(weekly)),
                    onClick = {},
                    onAuthorClick = null,
                    onLike = null,
                    onOpenMedia = {},
                )
            }
        }
        onNodeWithText("Weekly distance goal met", useUnmergedTree = true).assertExists()
        val pixels = onNodeWithTag(TestTags.CARD_GOALS_MET, useUnmergedTree = true).captureToImage().toPixelMap()
        val near = { c: Color -> abs(c.red - kudos.red) + abs(c.green - kudos.green) + abs(c.blue - kudos.blue) < 0.12f }
        val kudosPixels = (0 until pixels.width).sumOf { x -> (0 until pixels.height).count { y -> near(pixels[x, y]) } }
        assertTrue(kudosPixels == 0, "$kudosPixels pixels in the kudos colour")
    }

    @Test
    fun noMarkNoLine() = runComposeUiTest {
        setContent { AppPreview { ActivityCard(fakeActivity(), onClick = {}, onAuthorClick = null, onLike = null, onOpenMedia = {}) } }
        onNodeWithTag(TestTags.CARD_GOALS_MET, useUnmergedTree = true).assertDoesNotExist()
    }
}
