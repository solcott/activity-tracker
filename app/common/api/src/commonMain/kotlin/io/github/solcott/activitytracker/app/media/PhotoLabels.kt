package io.github.solcott.activitytracker.app.media

import io.github.solcott.activitytracker.app.text.AppText

/**
 * What a photo is read out as (feed/photo-descriptions), wherever it's drawn: its description, or with none (a blank one counts as none)
 * its place among its photos and what they belong to: "Photo 2 of 4 of Morning ride", "Photo of Trail bike", "Photo 2 of 3", "Photo".
 */
object PhotoLabels {
    /** The label of the photo at [index] (from 0) of [count], described by [alt], of [subject] (an activity's title, an item's name). */
    fun of(alt: String?, index: Int = 0, count: Int = 1, subject: String? = null): AppText {
        alt?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let {
                return AppText.written(it)
            }
        val named = subject?.trim()?.takeIf { it.isNotEmpty() }?.let(AppText::written)
        val position = AppText.whole(index + 1)
        val total = AppText.whole(count)
        return when {
            count > 1 && named != null -> AppText.named("photo_label_numbered_of", position, total, named)
            count > 1 -> AppText.named("photo_label_numbered", position, total)
            named != null -> AppText.named("photo_label_of", named)
            else -> AppText.named("details_photo")
        }
    }

    /** The Remove button's label for the photo at [index] (from 0) of [count]: numbered only among several, so they can be told apart. */
    fun remove(index: Int, count: Int): AppText =
        if (count > 1) AppText.named("details_remove_photo_numbered", AppText.written((index + 1).toString()))
        else AppText.named("details_remove_photo")

    /** [photo]'s label at [index] of [count] of [subject]. */
    fun of(photo: MediaItem.Photo, index: Int, count: Int, subject: String?): AppText = of(photo.alt, index, count, subject)
}
