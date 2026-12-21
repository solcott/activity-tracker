package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import kotlinx.io.bytestring.ByteString

/** A profile picture for a profile form (edit profile, onboarding) to show. */
@Immutable
sealed interface AvatarImage {
    /** The saved picture, by URL. */
    data class Saved(val url: String) : AvatarImage

    /** A picture picked on this screen and not yet saved. */
    data class Picked(val jpeg: ByteString) : AvatarImage
}

/** The profile forms' limits, for each UI's fields and for the avatar's compression. */
object EditProfileLimits {
    /**
     * The lexicon's `maxGraphemes`. Counting UTF-16 chars instead is stricter (an emoji can be two chars) but needs no grapheme
     * segmentation, and keeps well within the byte `maxLength`.
     */
    const val DISPLAY_NAME_MAX_LENGTH = 64
    const val DESCRIPTION_MAX_LENGTH = 256

    /** Locality, region and a self-described gender. */
    const val DETAIL_MAX_LENGTH = 64

    val displayName: Int
        get() = DISPLAY_NAME_MAX_LENGTH

    val description: Int
        get() = DESCRIPTION_MAX_LENGTH

    /** City, state or province, and a self-described gender. */
    val detail: Int
        get() = DETAIL_MAX_LENGTH

    /** Avatars are shown small, so 512 px JPEGs stay well under the lexicon's 1 MB limit. */
    val avatarPixels: Int
        get() = AVATAR_PIXELS

    val avatarQuality: Int
        get() = AVATAR_QUALITY
}

/** A profile form's field texts: the length counter under a name or bio. */
object ProfileFieldTexts {
    /** "12/64": the length of [text] against [max]. */
    fun counter(text: String, max: Int): AppText = AppText.named("edit_profile_length", AppText.whole(text.length), AppText.whole(max))

    /**
     * Whether a field's length counter shows: once [text] is within a tenth of [max] or past it, so a counter appears only where the limit
     * is near. Past it, the counter is in the error colour and Save waits.
     */
    fun counterShown(text: String, max: Int): Boolean = text.length * COUNTER_NEAR_DENOMINATOR >= max * COUNTER_NEAR_NUMERATOR

    /** The photo button's label: "Edit profile photo". */
    val photoEdit: AppText
        get() = AppText.named("edit_profile_photo_edit")
}

private const val AVATAR_PIXELS = 512
private const val AVATAR_QUALITY = 85
private const val COUNTER_NEAR_NUMERATOR = 9
private const val COUNTER_NEAR_DENOMINATOR = 10
