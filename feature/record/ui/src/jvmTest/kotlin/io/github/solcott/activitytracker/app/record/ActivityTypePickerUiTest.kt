package io.github.solcott.activitytracker.app.record

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

/** The type sheet opens folded to a row per category, the chosen type's open. */
@OptIn(ExperimentalTestApi::class)
class ActivityTypePickerUiTest {
    private val field = ActivityTypeField(ActivityType(Sport.RIDE), quickTypes = persistentListOf(ActivityType(Sport.WALK)))

    @Test
    fun theSheetOpensFoldedWithTheChosenTypesCategoryOpen() = runComposeUiTest {
        setContent { AppPreview { ActivityTypePicker(field) } }
        onNodeWithText("Sport").performClick()
        onNodeWithText("All types").assertExists()
        // Cycling, open: Handcycle, a sport of its own there (Ride's sub-sports stay folded under it).
        onNodeWithText("Handcycle").assertExists()
        onNodeWithText("Run").assertDoesNotExist()
        onNodeWithText("Running").performClick()
        onNodeWithText("Run").assertExists()
    }
}
