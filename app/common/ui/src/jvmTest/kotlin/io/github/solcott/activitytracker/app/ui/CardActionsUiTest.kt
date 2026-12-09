package io.github.solcott.activitytracker.app.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.activitylist.CardCount
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The one action row (DESIGN.md "Action row"): its order, its labels, a page's split taps and its touch targets. */
@OptIn(ExperimentalTestApi::class)
class CardActionsUiTest {
    @Suppress("LongParameterList") // An action as each test varies it.
    private fun action(
        icon: AppIcon,
        name: String,
        count: Long,
        calls: MutableList<String>,
        given: Boolean = false,
        tap: CountTap? = null,
    ): @Composable () -> Unit = {
        CardAction(icon, CardCount.of(count, "like_count"), name, { calls += name }, given = given, countTap = tap)
    }

    @Test
    fun theRowKeepsItsOrderWhateverItIsGiven() = runComposeUiTest {
        val calls = mutableListOf<String>()
        setContent {
            AppPreview(width = null) {
                CardActionRow(
                    quote = action(AppIcon.Quote, "Quote", 0, calls),
                    like = action(AppIcon.Like, "Like", 3, calls),
                    repost = action(AppIcon.Repost, "Repost", 0, calls),
                    comment = action(AppIcon.Comment, "Comment", 0, calls),
                    menu = { Text("More") },
                )
            }
        }
        val lefts = listOf("Like, 3 likes", "Comment", "Repost", "Quote").map { onNodeWithContentDescription(it).getBoundsInRoot().left }
        assertEquals(lefts.sorted(), lefts)
        assertTrue(onNodeWithText("More").getBoundsInRoot().left > lefts.last())
    }

    @Test
    fun anActionReadsItsNameCountAndStateAndHidesZero() = runComposeUiTest {
        val calls = mutableListOf<String>()
        setContent {
            AppPreview(width = null) {
                CardActionRow(
                    like = action(AppIcon.Like, "Like", 3, calls, given = true),
                    comment = action(AppIcon.Comment, "Comment", 0, calls),
                )
            }
        }
        onNodeWithContentDescription("Like, 3 likes").assertIsSelected().assertHeightIsAtLeast(48.dp)
        // Nothing yet: the icon alone, read as the action's name.
        onNodeWithContentDescription("Comment").assertIsNotSelected()
        onAllNodesWithText("0").assertCountEquals(0)
    }

    @Test
    fun onAPageTheIconActsAndTheNumberOpensItsList() = runComposeUiTest {
        val calls = mutableListOf<String>()
        setContent {
            AppPreview(width = null) {
                CardActionRow(
                    like = action(AppIcon.Like, "Like", 3, calls, tap = CountTap("Show likes") { calls += "list" }),
                    comment = null,
                )
            }
        }
        onNodeWithContentDescription("Like, 3 likes").performClick()
        onNodeWithContentDescription("3 likes").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(listOf("Like", "list"), calls)
        onNodeWithContentDescription("Like, 3 likes").assertLeftPositionInRootIsEqualTo(4.dp)
    }
}
