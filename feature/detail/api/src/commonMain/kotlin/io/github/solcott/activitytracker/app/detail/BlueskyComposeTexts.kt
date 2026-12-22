package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.BskyPostRecord

/** What the Bluesky composer says (feed/bluesky-cross-post), which the shared sheet and the native one both resolve. */
object BlueskyComposeTexts {
    /** The sheet's title, "Post to Bluesky". */
    val title: AppText
        get() = AppText.named("bluesky_post_title")

    /** The header's confirm, "Post". */
    val post: AppText
        get() = AppText.named("bluesky_post_action")

    /** The text field's label. */
    val textLabel: AppText
        get() = AppText.named("bluesky_post_text_label")

    /** The count under the text, "12 / 300". */
    fun count(state: BlueskyComposeState): AppText =
        AppText.named("bluesky_post_count", AppText.whole(state.graphemes), AppText.whole(BskyPostRecord.MAX_TEXT_GRAPHEMES))

    /** What the count says to a screen reader: graphemes left, or how many over. */
    fun countDescription(state: BlueskyComposeState): AppText =
        if (state.overLimit) AppText.count("bluesky_post_count_over", -state.remaining)
        else AppText.count("bluesky_post_count_left", state.remaining)

    /** The one line under the card: replies and likes stay on Bluesky. */
    val repliesNote: AppText
        get() = AppText.named("bluesky_post_replies_note")

    /** The Bluesky row in Share's menu: Post to Bluesky, Posting to Bluesky…, or Posted to Bluesky. */
    fun shareRow(row: BlueskyPostRow): AppText =
        when (row) {
            BlueskyPostRow.Offer -> title
            BlueskyPostRow.Pending -> AppText.named("bluesky_post_pending")
            is BlueskyPostRow.Posted -> AppText.named("bluesky_posted")
        }

    /**
     * The owner's notice on an activity that's no longer Public while its post is still up: its title, line and two buttons, Sign in again
     * in Delete post's place when the session can't.
     */
    val stillPostedTitle: AppText
        get() = AppText.named("bluesky_still_posted_title")

    /** Why the notice shows, and in a session that can't delete the post, that signing in again allows it. */
    fun stillPostedLine(manage: ActivityManage): AppText =
        AppText.named(if (manage.canDeletePost) "bluesky_still_posted_line" else "bluesky_still_posted_line_sign_in")

    val deletePost: AppText
        get() = AppText.named("bluesky_delete_post")

    val signInAgain: AppText
        get() = AppText.named("action_sign_in_again")

    val openPost: AppText
        get() = AppText.named("bluesky_open_post")

    /** The card's stand-in while the preview loads. */
    val cardLoading: AppText
        get() = AppText.named("bluesky_post_card_loading")
}
