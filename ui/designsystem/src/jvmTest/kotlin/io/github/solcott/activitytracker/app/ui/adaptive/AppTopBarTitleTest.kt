package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlinx.coroutines.runBlocking

/** A bar whose page's headline names it (ui/card-pages): no title until the headline is gone, named for screen readers all along. */
@OptIn(ExperimentalTestApi::class)
class AppTopBarTitleTest {
    @Test
    fun theTitleShowsOnlyOnceTheHeadlineHasGone() = runComposeUiTest {
        var headlineGone by mutableStateOf(false)
        setContent { AppTheme { AppTopBar(title = "Blue Hole", titleShown = headlineGone) } }
        onNodeWithText("Blue Hole").assertDoesNotExist()
        onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Blue Hole")).assertExists()
        headlineGone = true
        onNodeWithText("Blue Hole").assertIsDisplayed()
        headlineGone = false
        waitForIdle()
        onNodeWithText("Blue Hole").assertDoesNotExist()
    }

    @Test
    fun aListsHeadlineHandsTheTitleToTheBarOnceItScrollsAway() = runComposeUiTest {
        val list = LazyListState()
        setContent {
            AppTheme {
                Column {
                    val gone by rememberHeadlineGone(list)
                    AppTopBar(title = "Ridge Trail", titleShown = gone)
                    LazyColumn(Modifier.height(300.dp), state = list) {
                        item { Text("Headline", Modifier.height(80.dp)) }
                        items(20) { Text("Row $it", Modifier.height(60.dp)) }
                    }
                }
            }
        }
        onNodeWithText("Ridge Trail").assertDoesNotExist()
        // Partly scrolled under the top: still on screen, so the bar stays untitled.
        runOnIdle { runBlocking { list.scrollToItem(0, 40) } }
        waitForIdle()
        onNodeWithText("Ridge Trail").assertDoesNotExist()
        runOnIdle { runBlocking { list.scrollToItem(2) } }
        onNodeWithText("Ridge Trail").assertIsDisplayed()
        runOnIdle { runBlocking { list.scrollToItem(0) } }
        waitForIdle()
        onNodeWithText("Ridge Trail").assertDoesNotExist()
    }

    @Test
    fun aHeadlineHighInItsItemGoesOnceItsBottomPassesTheCoveredTop() = runComposeUiTest {
        val list = LazyListState()
        setContent {
            AppTheme {
                Column {
                    // The headline is the item's first 40 pixels; the bar over the list covers its first 20.
                    val gone by rememberHeadlineGone(list, headline = 0, headlineBottom = 40, coveredTop = 20)
                    AppTopBar(title = "Morning Ride", titleShown = gone)
                    LazyColumn(Modifier.height(300.dp), state = list) {
                        item { Text("Panel", Modifier.height(200.dp)) }
                        items(20) { Text("Row $it", Modifier.height(60.dp)) }
                    }
                }
            }
        }
        runOnIdle { runBlocking { list.scrollToItem(0, 10) } }
        waitForIdle()
        onNodeWithText("Morning Ride").assertDoesNotExist()
        // The headline's bottom is now 20 pixels down, under the covered top, though the item still shows.
        runOnIdle { runBlocking { list.scrollToItem(0, 20) } }
        onNodeWithText("Morning Ride").assertIsDisplayed()
    }
}
