package io.github.solcott.activitytracker.app.moderation

import io.github.solcott.activitytracker.app.text.AppText

/** What blocking someone asks first, wherever it is offered (a profile, a comment, a report, a trail report or photo). */
object BlockTexts {
    /** "Block Bob?", naming who is blocked. */
    fun confirmTitle(name: AppText): AppText = AppText.named("block_confirm_title", name)

    /** What the confirmation says: they won't be told, and Public activities stay visible outside the app. */
    val confirmMessage: AppText
        get() = AppText.named("block_confirm_message")

    /** The confirmation's action, Block. */
    val confirmAction: AppText
        get() = AppText.named("action_block")
}
