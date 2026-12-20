package io.github.solcott.activitytracker.app.edit

import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.persistentListOf

/** Photo descriptions (feed/photo-descriptions) for previews and snapshots: two of three photos undescribed, and the sheet open. */
object PhotoDescriptionSamples {
    /** Three photos, the first described, with the reminder on. */
    val reminder: PhotoDescriptions = PhotoDescriptions(described = persistentListOf(true, false, false), remindOn = true)

    /** The second photo's sheet open over a description being written. */
    val editing: PhotoDescriptions =
        PhotoDescriptions(
            described = persistentListOf(true, false, false),
            editing = 1,
            field = textFieldStateOf("Bikes stacked at the trailhead"),
            count = 30,
            remindOn = true,
        )

    /** The sheet open over a description past the limit, Done held back. */
    val tooLong: PhotoDescriptions =
        PhotoDescriptions(
            described = persistentListOf(false),
            editing = 0,
            field = textFieldStateOf("A".repeat(PhotoDescriptions.MAX + 1)),
            count = PhotoDescriptions.MAX + 1,
            remindOn = true,
        )
}
