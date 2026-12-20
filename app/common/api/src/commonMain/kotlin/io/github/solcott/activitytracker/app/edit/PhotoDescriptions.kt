package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.units.formatWhole
import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The descriptions of a form's photos (feed/photo-descriptions): which of its photos are [described], in order, the one whose sheet is open
 * ([editing]) with its text ([field], owned by the holder so the shared and the native sheet edit the same text) and how long it is
 * ([count], in graphemes as the lexicon counts them), and whether the form reminds the athlete of the photos still without one ([remind]).
 * Every photo strip places it (`PhotoDescriber`, `:app-common-presenter`), sending to [eventSink].
 */
@Immutable
data class PhotoDescriptions(
    val described: ImmutableList<Boolean> = persistentListOf(),
    val editing: Int? = null,
    val field: TextFieldState = textFieldStateOf(""),
    val count: Int = 0,
    val remindOn: Boolean = false,
    val eventSink: (PhotoDescriptionsEvent) -> Unit = {},
) {
    /** How many photos have no description. */
    val undescribed: Int
        get() = described.count { !it }

    /** The reminder shows: the athlete hasn't turned it off on this device and a photo has no description. */
    val remind: Boolean
        get() = remindOn && undescribed > 0

    /** The sheet's text fits the lexicon's limit, so Done may store it. */
    val canSave: Boolean
        get() = count <= MAX

    /** Whether the photo at [index] has a description: what its chip shows. */
    fun isDescribed(index: Int): Boolean = described.getOrNull(index) == true

    /** The first photo with no description, which the reminder's Describe opens; null when every one has one. */
    val firstUndescribed: Int?
        get() = described.indexOfFirst { !it }.takeIf { it >= 0 }

    /** The event opening the first photo with no description, or null when there is none. */
    val describeFirst: PhotoDescriptionsEvent?
        get() = firstUndescribed?.let(PhotoDescriptionsEvent::Open)

    companion object {
        /** The lexicon's limit on a photo's description, in graphemes. */
        const val MAX: Int = ActivityMedia.Image.MAX_ALT_GRAPHEMES
    }
}

sealed interface PhotoDescriptionsEvent {
    /** Opens the sheet for the photo at [index], its field filled with that photo's description. */
    data class Open(val index: Int) : PhotoDescriptionsEvent

    /** Stores the sheet's text as the photo's description (trimmed; none when blank) and closes it. */
    data object Done : PhotoDescriptionsEvent

    /** Closes the sheet, leaving the photo's description as it was. */
    data object Cancel : PhotoDescriptionsEvent

    /** Don't remind me: the reminder stops showing on this device, in every form. */
    data object DismissReminder : PhotoDescriptionsEvent
}

/** What the description chip, sheet and reminder say (feed/photo-descriptions), for the shared and the native UI alike. */
object PhotoDescriptionTexts {
    /** The chip on a tile: "+ ALT" or "ALT" (the UI adds its check). */
    fun chip(described: Boolean): AppText = AppText.named(if (described) "photo_alt_chip_described" else "photo_alt_chip_add")

    /** What the chip on the [index]th photo (from 0) says to a screen reader: "Add description to photo 2". */
    fun chipLabel(described: Boolean, index: Int): AppText =
        AppText.named(if (described) "photo_alt_edit_label" else "photo_alt_add_label", AppText.whole(index + 1))

    /** The sheet's title. */
    val sheetTitle: AppText = AppText.named("photo_alt_sheet_title")

    /** The field's label. */
    val fieldLabel: AppText = AppText.named("photo_alt_field_label")

    /** The hint shown in the field while it's blank, saying who a description is for. */
    val fieldHint: AppText = AppText.named("photo_alt_field_hint")

    /** "120/300" under the field. */
    fun count(descriptions: PhotoDescriptions): AppText =
        AppText.named("details_length", AppText.written(formatWhole(descriptions.count.toLong())), AppText.whole(PhotoDescriptions.MAX))

    /** The reminder: "2 photos have no description". */
    fun reminder(descriptions: PhotoDescriptions): AppText = AppText.count("photo_alt_reminder", descriptions.undescribed)

    /** The reminder's actions. */
    val describe: AppText = AppText.named("photo_alt_describe")
    val dontRemind: AppText = AppText.named("photo_alt_dont_remind")

    /** The Activity defaults toggle turning the reminder back on, and the note under it. */
    val setting: AppText = AppText.named("photo_alt_setting")
    val settingNote: AppText = AppText.named("photo_alt_setting_note")
}
