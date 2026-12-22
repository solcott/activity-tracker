package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText

/**
 * The one card a shared page shows someone who isn't signed in (feed/signed-out-pages, profile/signed-out-profile,
 * segments/signed-out-segment-pages): its title and line for an author's activity or post, a profile, or a segment or trail, and its two
 * buttons.
 */
object SignedOutTexts {
    /** "See more from alice", on an activity, a post or a profile. */
    fun author(name: String): AppText = AppText.named("signed_out_card_title", LabelText.name(name))

    /** The line under [author] on an activity or a post. */
    val authorLine: AppText
        get() = AppText.named("signed_out_card_line")

    /** The line under [author] on [name]'s profile: signing in lets them follow. */
    fun profileLine(name: String): AppText = AppText.named("signed_out_card_profile_line", LabelText.name(name))

    /** "Find your place on Ann's", on a segment or a trail. */
    fun place(name: String): AppText = AppText.named("signed_out_card_place_title", LabelText.name(name))

    /** The line under [place]. */
    val placeLine: AppText
        get() = AppText.named("signed_out_card_place_line")

    val signIn: AppText
        get() = AppText.named("login_sign_in")

    val createAccount: AppText
        get() = AppText.named("login_create_account")
}
