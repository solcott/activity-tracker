package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** The open page's groups (ui/card-pages "Card and heading rhythm"). */
@OptIn(ExperimentalTestApi::class)
class AppGroupTest {
    @Test
    fun aNamedGroupSitsUnderItsHeadingOnTheGutter() = runComposeUiTest {
        setContent {
            AppTheme {
                Column(Modifier.width(360.dp)) {
                    AppGroup(title = "Sets", detail = "9 sets") { Box(Modifier.testTag("body").fillMaxWidth().height(20.dp)) }
                }
            }
        }
        val heading = onNodeWithText("Sets").assert(isHeading())
        heading.assertTopPositionInRootIsEqualTo(40.dp).assertLeftPositionInRootIsEqualTo(16.dp)
        val gap = onNodeWithTag("body").getUnclippedBoundsInRoot().top - heading.getUnclippedBoundsInRoot().bottom
        assertEquals(10f, gap.value, 1f)
        onNodeWithTag("body").assertLeftPositionInRootIsEqualTo(16.dp)
    }

    @Test
    fun aGroupWithNoHeadingSitsCloser() = runComposeUiTest {
        setContent { AppTheme { AppGroup(Modifier.width(360.dp)) { Box(Modifier.testTag("body").height(20.dp).fillMaxWidth()) } } }
        onNodeWithTag("body").assertTopPositionInRootIsEqualTo(24.dp)
    }

    @Test
    fun rowsAreSplitByHairlinesOnlyBetweenThem() = runComposeUiTest {
        setContent {
            AppTheme {
                Column {
                    AppRowGroup(listOf("a", "b", "c"), Modifier.testTag("group").width(360.dp), top = 0.dp) { _, item ->
                        Box(Modifier.testTag(item).height(20.dp).fillMaxWidth())
                    }
                }
            }
        }
        onNodeWithTag("a").assertTopPositionInRootIsEqualTo(0.dp)
        onNodeWithTag("b").assertTopPositionInRootIsEqualTo(21.dp)
        onNodeWithTag("group").assertHeightIsEqualTo(62.dp)
    }

    @Test
    fun aCardsFillRowTakesThePagesHighlight() = runComposeUiTest {
        setContent {
            AppTheme {
                AppGroup(Modifier.width(360.dp), top = 0.dp) {
                    Box(Modifier.fillMaxWidth().highlight(placement = HighlightPlacement.Fill).testTag("row")) {
                        Text("Heart rate", Modifier.highlightInset(placement = HighlightPlacement.Fill))
                    }
                }
            }
        }
        // 12dp past the text rather than the card's 16dp, the text still on the gutter.
        assertEquals(4f, onNodeWithTag("row", useUnmergedTree = true).getUnclippedBoundsInRoot().left.value, 0.5f)
    }
}
