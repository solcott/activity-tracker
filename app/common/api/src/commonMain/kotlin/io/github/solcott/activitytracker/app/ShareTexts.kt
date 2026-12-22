package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.app.text.AppText

/** Share in an activity's or post's bar (ui/share-link), worded alike on every platform. */
object ShareTexts {
    /** The share sheet's button (Android, iOS). */
    val share: AppText = AppText.named("share_link")

    /** The clipboard's button (desktop, web). */
    val copyLink: AppText = AppText.named("share_copy_link")

    /** Said for a moment once the link is on the clipboard. */
    val copied: AppText = AppText.named("share_link_copied")

    /** The button's label when it opens a menu of ways to share (feed/bluesky-cross-post): "Share options". */
    val menuLabel: AppText = AppText.named("share_menu")

    /** The button's label: [copyLink] where Share copies, else [share]. */
    fun label(copies: Boolean): AppText = if (copies) copyLink else share
}
