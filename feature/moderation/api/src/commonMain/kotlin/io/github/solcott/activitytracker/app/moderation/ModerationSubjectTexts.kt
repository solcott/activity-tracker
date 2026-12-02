package io.github.solcott.activitytracker.app.moderation

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.Visibility

/**
 * What the Moderation page says that follows a rule, and when it offers Open (moderation/private-subjects, dev/shared-display-text). The
 * shared `ModerationUi` and the native iOS page ask them.
 */
object ModerationSubjectTexts {
    /** "Visible to: Followers": who may see the subject, by its `Visibility` value; one the app doesn't know reads as Only me. */
    fun visibility(visibility: String): AppText = AppText.named("moderation_visibility", LabelText.visibility(visibility))

    /** The comment's author: their display name, else their `@handle`. */
    fun commentAuthor(comment: CommentView): AppText = LabelText.shownName(comment.author)

    /** The page's one line of help, and the rest of it behind More. */
    val help: AppText
        get() = AppText.named("moderation_help")

    val helpMore: AppText
        get() = AppText.named("moderation_help_more")

    /** The subject's badge: who may see it, Public included. */
    fun badge(visibility: String): AppText = LabelText.visibility(visibility)

    /** The notice under an opened subject, or in its place when it isn't under review: its title. */
    fun noticeTitle(subject: ModerationSubject): AppText =
        when (subject) {
            ModerationSubject.NotUnderReview -> AppText.named("moderation_not_under_review_title")
            is ModerationSubject.Activity -> visibility(subject.visibility)
            is ModerationSubject.Comment -> visibility(subject.visibility)
        }

    /**
     * The notice's line: for a subject that isn't public, that it's open because it's under review and this look was recorded
     * (moderation/private-subjects' audit rule); for a public one, that anyone can see it, and nothing about recording.
     */
    fun noticeLine(subject: ModerationSubject): AppText =
        when (subject) {
            ModerationSubject.NotUnderReview -> AppText.named("moderation_not_under_review")
            is ModerationSubject.Activity -> visibilityLine(subject.visibility)
            is ModerationSubject.Comment -> visibilityLine(subject.visibility)
        }

    private fun visibilityLine(visibility: String): AppText =
        AppText.named(if (visibility == Visibility.PUBLIC) "moderation_public_line" else "moderation_recorded_line")

    /** Open is held while a subject opens. */
    fun canOpen(state: ModerationState): Boolean = !state.loading
}
