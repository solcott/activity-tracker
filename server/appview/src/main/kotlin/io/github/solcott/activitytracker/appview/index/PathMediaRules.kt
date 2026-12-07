package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.ProfileDetailRules
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.MIME_TYPE
import io.github.solcott.activitytracker.lexicon.app.OfficialPhoto
import io.github.solcott.activitytracker.lexicon.app.OfficialText
import io.github.solcott.activitytracker.lexicon.app.clampText

// A path's official description and photo as indexed (segments/path-media): each cleaned, or dropped alone, never the path.

/**
 * [text] as indexed (segments/path-media): trimmed and clamped to [OfficialText.MAX_TEXT_GRAPHEMES], with a valid credit and licence; null
 * when blank or uncredited, so a bad description drops alone and never the path.
 */
internal fun validDescription(text: OfficialText): OfficialText? {
    val body =
        ActivityRecord.clampText(text.text.trim(), OfficialText.MAX_TEXT_GRAPHEMES).take(OfficialText.MAX_TEXT_LENGTH).ifBlank { null }
    val attribution = runCatching { validAttribution(text.attribution) }.getOrNull()
    val license = text.license.trim().take(MAX_TOKEN_LENGTH).ifEmpty { null }
    return if (body == null || attribution == null || license == null) null
    else OfficialText(body, attribution = attribution, license = license)
}

/**
 * [photo] as indexed (segments/path-media): a JPEG blob within [OfficialPhoto.MAX_IMAGE_SIZE] with a real CID, a positive aspect ratio or
 * none, and a valid credit; null otherwise, so a bad photo drops alone and never the path.
 */
internal fun validPhoto(photo: OfficialPhoto): OfficialPhoto? {
    val image = photo.image
    val attribution = runCatching { validAttribution(photo.attribution) }.getOrNull()
    val license = photo.license.trim().take(MAX_TOKEN_LENGTH).ifEmpty { null }
    val ok =
        image.mimeType == OfficialPhoto.MIME_TYPE &&
            image.size in 1..OfficialPhoto.MAX_IMAGE_SIZE &&
            ProfileDetailRules.isCid(image.ref.link)
    if (!ok || attribution == null || license == null) return null
    val ratio = photo.aspectRatio?.takeIf { it.width > 0 && it.height > 0 }
    return photo.copy(
        alt = ActivityRecord.clampText(photo.alt.trim(), OfficialPhoto.MAX_ALT_GRAPHEMES).take(MAX_NAME_LENGTH),
        attribution = attribution,
        license = license,
        aspectRatio = ratio,
    )
}
