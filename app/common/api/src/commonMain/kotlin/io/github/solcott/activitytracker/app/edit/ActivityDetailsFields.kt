package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.activitylist.CardPreviewOption
import io.github.solcott.activitytracker.app.media.MediaItem
import io.github.solcott.activitytracker.app.mentions.MentionPickerState
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.io.bytestring.ByteString

/**
 * The details an athlete writes about an activity, on the import and edit screens alike: its description, a dive's site, and its photos.
 * The title stays with each screen, which fills it its own way.
 */
@Immutable
data class ActivityDetailsFields(
    val description: TextFieldState,
    /** Null unless the activity is a dive. */
    val diveSite: TextFieldState?,
    val media: ImmutableList<EditMedia>,
    /** How many media the activity can hold. */
    val maxMedia: Int,
    val eventSink: (DetailsEvent) -> Unit,
    /** What its feed card shows (feed/feed-cards); null where the form doesn't offer the choice. */
    val cardPreview: CardPreviewField? = null,
    /** The photos' descriptions, their sheet and the reminder (feed/photo-descriptions). */
    val descriptions: PhotoDescriptions = PhotoDescriptions(),
    /** The [description]'s mentions (feed/mentions). */
    val mentions: MentionPickerState = MentionPickerState(),
) {
    val canAddMedia: Boolean
        get() = media.size < maxMedia

    /** How many more photos the activity can hold, which one pick may add at most. */
    val photosLeft: Int
        get() = maxMedia - media.size

    /** [description] for Swift, whose export leaves out a member named `description` (dev/ios-swift-interop). */
    val about: TextFieldState
        get() = description
}

/**
 * The feed card choice (feed/feed-cards): automatic, then each preview the activity has something for, the media one appearing once it has
 * a route or a photo. [chosen] is a [io.github.solcott.activitytracker.lexicon.app.CardPreview] token, or null for automatic.
 */
@Immutable
data class CardPreviewField(val options: ImmutableList<CardPreviewOption>, val chosen: String?) {
    /** The option shown as chosen: [chosen], or automatic when the activity no longer has anything for it. */
    val chosenIndex: Int
        get() = options.indexOfFirst { it.choice == chosen }.coerceAtLeast(0)

    /** The event choosing the option at [index]. */
    fun choose(index: Int): DetailsEvent = DetailsEvent.ChooseCardPreview(options.getOrNull(index)?.choice)
}

/**
 * A photo picked and compressed on the device, how big it came out, and the athlete's description of it ([alt], none while blank;
 * feed/photo-descriptions).
 */
@Immutable data class PickedPhoto(val bytes: ByteString, val mimeType: String, val width: Int, val height: Int, val alt: String? = null)

/** One of the media on the form, in order. */
@Immutable
sealed interface EditMedia {
    /** Its description (feed/photo-descriptions), or null when it has none. */
    val alt: String?

    /** This media described by [alt] (feed/photo-descriptions); none when null. */
    fun described(alt: String?): EditMedia

    /** Already on the activity: [cid] names its blob. */
    @Immutable
    data class Existing(val cid: String, val item: MediaItem) : EditMedia {
        override val alt: String?
            get() = (item as? MediaItem.Photo)?.alt

        override fun described(alt: String?): EditMedia =
            when (item) {
                is MediaItem.Photo -> copy(item = item.copy(alt = alt))
            }
    }

    /** Picked on this form, not yet uploaded. */
    @Immutable
    data class Picked(val photo: PickedPhoto) : EditMedia {
        override val alt: String?
            get() = photo.alt

        override fun described(alt: String?): EditMedia = copy(photo = photo.copy(alt = alt))
    }
}

sealed interface DetailsEvent {
    /** Photos the athlete picked, compressed; any past [ActivityDetailsFields.maxMedia] are left out. */
    data class PhotosPicked(val photos: ImmutableList<PickedPhoto>) : DetailsEvent {
        /** For Swift, whose export gives no initialiser to a class that takes an immutable collection (dev/ios-swift-interop). */
        constructor(photos: List<PickedPhoto>) : this(photos.toImmutableList())
    }

    /** Removes one of [ActivityDetailsFields.media], by index. */
    data class RemoveMedia(val index: Int) : DetailsEvent

    /** What the feed card shows: a [io.github.solcott.activitytracker.lexicon.app.CardPreview] token, or null for automatic. */
    data class ChooseCardPreview(val choice: String?) : DetailsEvent
}

/** What the details form says that follows a rule (dev/shared-display-text), chosen here for the shared and the native form. */
object DetailsFormTexts {
    /** How many photos the activity holds of how many it can: "2 of 4 photos". */
    fun photosCount(fields: ActivityDetailsFields): AppText =
        AppText.Plural(
            "details_photos_count",
            fields.maxMedia,
            persistentListOf(
                AppText.whole(fields.media.size.toLong()),
                AppText.whole(fields.maxMedia.toLong()),
            ),
        )
}
