package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.theme.AppTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/** A page's views (DESIGN.md "A page's views"): pills that scroll on a phone, the segmented control once they fit. */
@OptIn(ExperimentalTestApi::class)
class AppViewRowTest {
    private val labels = persistentListOf("Feed", "Events", "Discussions", "Stats", "About")

    @Test
    fun aNarrowRowScrollsTheChosenViewIntoSightAndTakesTaps() = runComposeUiTest {
        var chosen = 4
        setContent { AppTheme { Box { AppViewRow(labels, chosen, { chosen = it }, Modifier.width(320.dp)) } } }
        onNodeWithTag(TestTags.VIEW_ROW, useUnmergedTree = true).assertIsDisplayed()
        // About sits past a 320dp row's edge until the row snaps to it.
        onNodeWithText("About").assertIsDisplayed()
        onNodeWithText("About").performClick()
        assertEquals(4, chosen)
    }

    @Test
    fun aWideRowIsTheSegmentedControl() = runComposeUiTest {
        var chosen = 0
        setContent { AppTheme { Box { AppViewRow(labels, chosen, { chosen = it }, Modifier.width(700.dp)) } } }
        onNodeWithTag(TestTags.VIEW_ROW, useUnmergedTree = true).assertDoesNotExist()
        onNodeWithText("Stats").performClick()
        assertEquals(3, chosen)
    }
}
