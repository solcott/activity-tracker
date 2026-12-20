package io.github.solcott.activitytracker.app.media

import io.github.solcott.activitytracker.app.moderation.ModerationTexts
import io.github.solcott.activitytracker.app.text.AppText

/**
 * What the media gallery says and offers (moderation/labels, moderation/reports, dev/shared-display-text): Close, the counter, the photo
 * menu's Report, a photo's spoken name, a labelled photo's cover and a taken-down one's placeholder. The Compose gallery and the native one
 * ask these.
 */
object MediaGalleryTexts {
    val close: AppText = AppText.named("media_close")
    val more: AppText = AppText.named("detail_more")
    val reportPhoto: AppText = AppText.named("report_photo")
    val zoomHint: AppText = AppText.named("media_zoom_hint")
    val previous: AppText = AppText.named("media_previous")
    val next: AppText = AppText.named("media_next")
    val takenDown: AppText = AppText.named("label_taken_down_photo")
    val show: AppText = AppText.named("label_show")

    /** "2 / 5", over more than one item; null for one. */
    fun counter(state: MediaGalleryState): AppText? =
        state.items.size
            .takeIf { it > 1 }
            ?.let { AppText.named("media_counter", AppText.written("${state.page + 1}"), AppText.written("$it")) }

    /** Whether the photo menu, with Report, is offered: someone else's photos, while reporting is. */
    fun offersReport(state: MediaGalleryState): Boolean = state.canReport && state.reporting.available

    /**
     * The photo at [index]'s spoken name: its description, else its place among the photos and the activity's title
     * (feed/photo-descriptions).
     */
    fun photoLabel(state: MediaGalleryState, index: Int): AppText =
        PhotoLabels.of((state.items.getOrNull(index) as? MediaItem.Photo)?.alt, index, state.items.size, state.title)

    /** The badge over a described photo, and what it says to a screen reader as it opens or closes the description. */
    val altBadge: AppText = AppText.named("media_alt_badge")

    fun altToggle(state: MediaGalleryState): AppText = AppText.named(if (state.altShown) "media_alt_hide" else "media_alt_show")

    /** The open description: the showing photo's, as written; null while closed or when it has none. */
    fun alt(state: MediaGalleryState): AppText? = state.shownAlt?.takeIf { state.altShown }?.let(AppText::written)

    /** What covers each photo until the viewer reveals them: the label's name; null when nothing does. */
    fun cover(state: MediaGalleryState): AppText? = state.blur?.takeUnless { state.revealed.keys.isNotEmpty() }?.let(ModerationTexts::blur)

    /** Photos can be swiped between: none is zoomed. */
    fun swipes(state: MediaGalleryState): Boolean = !state.zoomed
}
