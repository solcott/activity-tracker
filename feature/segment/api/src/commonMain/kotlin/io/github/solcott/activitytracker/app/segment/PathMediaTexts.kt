package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.OfficialPhotoView
import io.github.solcott.activitytracker.lexicon.app.OfficialTextView
import io.github.solcott.activitytracker.lexicon.app.PathView

/**
 * A credit line for a trail's official photo or description (segments/path-media): [line] ("Photo and text: Draper City GIS Division · CC
 * BY 4.0"), whose last [license] (the licence's name) links to [url], its deed, when it has one.
 */
@Immutable data class MediaCredit(val line: AppText, val license: String, val url: String? = null)

/**
 * What the Trail page says about its official photo and description (segments/path-media), for both UIs: the credit lines, credited once
 * when both come from the same source, and the More control's words.
 */
object PathMediaTexts {
    /**
     * The line under the photo, crediting the description too when it comes from the same source, so a photo never shows apart from whose
     * it is; null without a photo.
     */
    fun photoCredit(path: PathView?): MediaCredit? = photoCredit(path?.photo, path?.description)

    /** The line after the description; null without one, or when the photo's line credits both. */
    fun descriptionCredit(path: PathView?): MediaCredit? = descriptionCredit(path?.description, path?.photo)

    /** The line under [photo] (a trail's or a section's), crediting [text] too when it shares the source; null without a photo. */
    fun photoCredit(photo: OfficialPhotoView?, text: OfficialTextView?): MediaCredit? = photo?.let {
        credit(if (sameSource(it, text)) "path_media_credit" else "path_photo_credit", it.attribution, it.license)
    }

    /** The line after [text] (a trail's or a section's); null without one, or when [photo]'s line credits both. */
    fun descriptionCredit(text: OfficialTextView?, photo: OfficialPhotoView?): MediaCredit? =
        text?.takeUnless { photo?.let { p -> sameSource(p, it) } == true }?.let { credit("path_text_credit", it.attribution, it.license) }

    /** The official photo's credit in the trail's photo viewer, where a rider's names its author: "Official photo from Draper City". */
    fun officialPhotoCredit(photo: OfficialPhotoView): MediaCredit = credit("trail_photo_official", photo.attribution, photo.license)

    /** The description's paragraphs, in order. */
    fun paragraphs(text: OfficialTextView): List<String> = text.text.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }

    /** The More or Less control's word for a description that is [expanded]. */
    fun toggle(expanded: Boolean): AppText = AppText.named(if (expanded) "path_description_less" else "path_description_more")

    /** What the control reads as to assistive technology. */
    fun toggleLabel(expanded: Boolean): AppText =
        AppText.named(if (expanded) "path_description_less_label" else "path_description_more_label")

    /**
     * What an official [photo]'s button reads as to assistive technology, by its alt text or else the trail's or section's [name]: "Photo
     * of Limelight. Opens the trail's photos."
     */
    fun photoLabel(photo: OfficialPhotoView, name: String): AppText =
        AppText.named("path_photo_label", AppText.written(photo.image.alt ?: name))

    private fun sameSource(photo: OfficialPhotoView, text: OfficialTextView?): Boolean =
        text != null && text.attribution == photo.attribution && text.license == photo.license

    private fun credit(name: String, attribution: String, license: String): MediaCredit {
        val shown = SegmentCreditTexts.nameOf(license) ?: license
        return MediaCredit(
            AppText.named(name, AppText.written(attribution), AppText.written(shown)),
            shown,
            SegmentCreditTexts.deedOf(license),
        )
    }
}
