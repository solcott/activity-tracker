package io.github.solcott.activitytracker.app.feedfilter

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.sport.SportCategory
import kotlin.test.Test
import kotlin.test.assertEquals

/** The type sheet opens folded to a row per category, open only where a pick is (feed/feed-filter). */
@OptIn(ExperimentalTestApi::class)
class TypePickerUiTest {
    @Test
    fun aCategoryHoldingAPickStartsOpenAndSaysHowMuch() = runComposeUiTest {
        setContent { AppPreview { FeedFilterUi(FeedFilterSamples.picking) } }
        onNodeWithText("Running").assertExists()
        // Run's quick chip and its row, its trail and track runs folded under it.
        onAllNodesWithText("Run").assertCountEquals(2)
        onNodeWithText("1 of 3").assertExists()
    }

    @Test
    fun aFoldedCategoryHidesItsTypesUntilItsRowIsTapped() = runComposeUiTest {
        setContent { AppPreview { FeedFilterUi(FeedFilterSamples.picking) } }
        onNodeWithText("Swim").assertDoesNotExist()
        onNodeWithText("Swimming").performClick()
        onNodeWithText("Swim").assertExists()
        onNodeWithText("Swimming").performClick()
        onNodeWithText("Swim").assertDoesNotExist()
    }

    @Test
    fun aCategorysMarkSelectsItWithoutOpeningIt() = runComposeUiTest {
        val events = mutableListOf<FeedFilterEvent>()
        setContent { AppPreview { FeedFilterUi(FeedFilterSamples.picking.copy(eventSink = { events += it })) } }
        onNodeWithContentDescription("Swimming").performClick()
        assertEquals(listOf<FeedFilterEvent>(FeedFilterEvent.ToggleCategory(SportCategory.Swimming)), events)
        onNodeWithText("Swim").assertDoesNotExist()
    }
}
