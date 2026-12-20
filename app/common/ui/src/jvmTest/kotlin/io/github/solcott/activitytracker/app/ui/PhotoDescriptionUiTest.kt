package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.edit.PhotoDescriptions
import io.github.solcott.activitytracker.app.edit.PhotoDescriptionsEvent
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/** feed/photo-descriptions: the ALT chip, the description sheet and the reminder note. */
@OptIn(ExperimentalTestApi::class)
class PhotoDescriptionUiTest {
    @Test
    fun theChipSaysWhetherThePhotoIsDescribedAndOpensIt() = runComposeUiTest {
        val sent = mutableListOf<Int>()
        setContent {
            AppPreview(width = null) {
                Box {
                    PhotoAltChip(described = false, index = 0, onClick = { sent += 0 })
                }
            }
        }
        onNodeWithContentDescription("Add description to photo 1").assertIsDisplayed().performClick()
        onNodeWithText("+ ALT", useUnmergedTree = true).assertIsDisplayed()
        assertEquals(listOf(0), sent)
    }

    @Test
    fun aDescribedPhotosChipOffersToEditIt() = runComposeUiTest {
        setContent { AppPreview(width = null) { PhotoAltChip(described = true, index = 2, onClick = {}) } }
        onNodeWithContentDescription("Edit description of photo 3").assertIsDisplayed()
        onNodeWithText("ALT ✓", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun theSheetHoldsDoneBackOverTheLimitAndSendsItsActions() = runComposeUiTest {
        val sent = mutableListOf<PhotoDescriptionsEvent>()
        var descriptions by
            mutableStateOf(
                PhotoDescriptions(
                    described = persistentListOf(false),
                    editing = 0,
                    field = textFieldStateOf("Trail sign"),
                    count = 10,
                    eventSink = { sent += it },
                ),
            )
        setContent { AppPreview(width = null) { PhotoDescriptionSheet(descriptions) {} } }
        onNodeWithTag(TestTags.PHOTO_DESCRIPTION_SHEET).assertIsDisplayed()
        onNodeWithText("Describe photo").assertIsDisplayed()
        onNodeWithText("10/300", substring = true).assertIsDisplayed()
        onNodeWithText("Done").assertIsEnabled().performClick()
        onNodeWithText("Cancel").performClick()
        assertEquals(listOf(PhotoDescriptionsEvent.Done, PhotoDescriptionsEvent.Cancel), sent.take(2))

        descriptions = descriptions.copy(count = 301)
        waitForIdle()
        onNodeWithText("Done").assertIsNotEnabled()
        onNodeWithText("301/300", substring = true).assertIsDisplayed()
    }

    @Test
    fun noSheetShowsWhileNoPhotoIsOpen() = runComposeUiTest {
        setContent { AppPreview(width = null) { PhotoDescriptionSheet(PhotoDescriptions(described = persistentListOf(false))) {} } }
        onNodeWithTag(TestTags.PHOTO_DESCRIPTION_SHEET).assertDoesNotExist()
    }

    @Test
    fun theNoteCountsThePhotosWithNoneAndOffersDescribeAndDontRemindMe() = runComposeUiTest {
        val sent = mutableListOf<PhotoDescriptionsEvent>()
        setContent {
            AppPreview(width = null) {
                PhotoReminderNote(
                    PhotoDescriptions(described = persistentListOf(true, false, false), remindOn = true, eventSink = { sent += it }),
                )
            }
        }
        onNodeWithText("2 photos have no description").assertIsDisplayed()
        onNodeWithText("Describe").performClick()
        onNodeWithText("Don't remind me").performClick()
        assertEquals(listOf(PhotoDescriptionsEvent.Open(1), PhotoDescriptionsEvent.DismissReminder), sent)
    }

    @Test
    fun theNoteHidesWhenTurnedOffOrEveryPhotoIsDescribed() = runComposeUiTest {
        setContent {
            AppPreview(width = null) {
                PhotoReminderNote(PhotoDescriptions(described = persistentListOf(false), remindOn = false))
                PhotoReminderNote(PhotoDescriptions(described = persistentListOf(true), remindOn = true))
            }
        }
        onNodeWithTag(TestTags.PHOTO_REMINDER).assertDoesNotExist()
        onNode(hasText("no description", substring = true)).assertDoesNotExist()
    }
}
