package io.github.solcott.activitytracker.app.edit

import io.github.solcott.activitytracker.app.media.MediaItem
import io.github.solcott.activitytracker.data.activity.MediaEdit
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.io.bytestring.ByteString

/** feed/photo-descriptions: the details form's description sheet and reminder, and what it saves. */
class DetailsFormPhotoDescriptionsTest {
    private val kept = EditMedia.Existing("bafkoldx", MediaItem.Photo("https://appview/img/bafkold", 1.5f, "Old pier"))
    private val picked = PickedPhoto(ByteString(byteArrayOf(1, 2)), "image/webp", 4, 3)

    private fun form(): DetailsForm =
        DetailsForm().apply {
            seed(description = null, diveSite = null, media = listOf(kept))
            onEvent(DetailsEvent.PhotosPicked(persistentListOf(picked)))
        }

    private fun DetailsForm.descriptions(reminder: PhotoReminder = PhotoReminder.Off) = fields(isDive = false, reminder).descriptions

    @Test
    fun openFillsTheFieldAndDoneStoresTheTextTrimmed() {
        val form = form()
        assertEquals(listOf(true, false), form.descriptions().described)

        form.descriptions().eventSink(PhotoDescriptionsEvent.Open(0))
        assertEquals(0, form.descriptions().editing)
        assertEquals("Old pier", form.descriptions().field.text.toString())

        form.descriptions().eventSink(PhotoDescriptionsEvent.Open(1))
        assertEquals("", form.descriptions().field.text.toString(), "a photo with none opens blank")
        form.descriptions().field.setTextAndPlaceCursorAtEnd("  Gravel climb at dawn ")
        assertEquals("Gravel climb at dawn".length, form.descriptions().count)
        form.descriptions().eventSink(PhotoDescriptionsEvent.Done)

        assertNull(form.descriptions().editing)
        assertEquals(listOf(true, true), form.descriptions().described)
        assertTrue(form.photosChanged)
        assertEquals(
            listOf(MediaEdit.Keep("bafkoldx", "Old pier"), MediaEdit.Add(picked.copy(alt = "Gravel climb at dawn").toNewPhoto())),
            form.mediaEdits(),
        )
        assertEquals("Gravel climb at dawn", form.newPhotos().single().alt)
    }

    @Test
    fun aBlankDescriptionClearsItAndCancelKeepsTheOld() {
        val form = form()
        val before = form.mediaEdits()
        form.descriptions().eventSink(PhotoDescriptionsEvent.Open(0))
        form.descriptions().field.setTextAndPlaceCursorAtEnd("Something else")
        form.descriptions().eventSink(PhotoDescriptionsEvent.Cancel)
        assertNull(form.descriptions().editing)
        assertEquals(MediaEdit.Keep("bafkoldx", "Old pier"), form.mediaEdits().first())
        assertEquals(before, form.mediaEdits(), "Cancel changes nothing")

        form.descriptions().eventSink(PhotoDescriptionsEvent.Open(0))
        form.descriptions().field.setTextAndPlaceCursorAtEnd("   ")
        form.descriptions().eventSink(PhotoDescriptionsEvent.Done)
        assertEquals(MediaEdit.Keep("bafkoldx", null), form.mediaEdits().first())
    }

    @Test
    fun overTheLimitHoldsDoneBack() {
        val form = form()
        form.descriptions().eventSink(PhotoDescriptionsEvent.Open(1))
        form.descriptions().field.setTextAndPlaceCursorAtEnd("é".repeat(PhotoDescriptions.MAX + 1))
        assertFalse(form.descriptions().canSave)
        form.descriptions().eventSink(PhotoDescriptionsEvent.Done)
        assertEquals(1, form.descriptions().editing, "still open")
        assertNull(form.newPhotos().single().alt)

        form.descriptions().field.setTextAndPlaceCursorAtEnd("é".repeat(PhotoDescriptions.MAX))
        assertTrue(form.descriptions().canSave)
        form.descriptions().eventSink(PhotoDescriptionsEvent.Done)
        assertEquals(PhotoDescriptions.MAX, form.newPhotos().single().alt?.length)
    }

    @Test
    fun theReminderCountsPhotosWithNoneAndDismissesThroughTheSetting() {
        val form = form()
        var dismissed = 0
        val on = PhotoReminder(on = true) { dismissed++ }
        val shown = form.descriptions(on)
        assertTrue(shown.remind)
        assertEquals(1, shown.undescribed)
        assertEquals(PhotoDescriptionsEvent.Open(1), shown.describeFirst)
        assertFalse(form.descriptions().remind, "off on this device")

        shown.eventSink(PhotoDescriptionsEvent.DismissReminder)
        assertEquals(1, dismissed)

        form.describe(1, "Bridge")
        assertFalse(form.descriptions(on).remind, "nothing left to describe")
    }

    @Test
    fun removingAPhotoTakesItsDescriptionWithIt() {
        val form = form()
        form.describe(1, "Bridge")
        form.onEvent(DetailsEvent.RemoveMedia(0))
        assertEquals(listOf(true), form.descriptions().described)
        assertEquals("Bridge", form.newPhotos().single().alt)
    }
}
