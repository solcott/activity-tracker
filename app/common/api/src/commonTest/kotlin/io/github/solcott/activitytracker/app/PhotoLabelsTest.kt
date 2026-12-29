package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.text.AppText
import kotlin.test.Test
import kotlin.test.assertEquals

/** feed/photo-descriptions: what a photo is read out as, by its description or else its place and subject. */
class PhotoLabelsTest {
    @Test
    fun aDescriptionIsReadAsWritten() {
        assertEquals(AppText.written("Gravel climb"), PhotoLabels.of(" Gravel climb ", 1, 4, "Morning ride"))
    }

    @Test
    fun withNoneOrABlankOneThePlaceAndSubjectAreRead() {
        assertEquals(
            AppText.named("photo_label_numbered_of", AppText.whole(2), AppText.whole(4), AppText.written("Morning ride")),
            PhotoLabels.of("  ", 1, 4, "Morning ride"),
        )
        assertEquals(AppText.named("photo_label_numbered", AppText.whole(2), AppText.whole(3)), PhotoLabels.of(null, 1, 3, " "))
        assertEquals(AppText.named("photo_label_of", AppText.written("Trail bike")), PhotoLabels.of(null, subject = "Trail bike"))
        assertEquals(AppText.named("details_photo"), PhotoLabels.of(null))
    }

    @Test
    fun removeIsNumberedOnlyAmongSeveral() {
        assertEquals(AppText.named("details_remove_photo"), PhotoLabels.remove(0, 1))
        assertEquals(AppText.named("details_remove_photo_numbered", AppText.written("2")), PhotoLabels.remove(1, 3))
    }
}
