package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.comments.CommentsSamples
import io.github.solcott.activitytracker.app.comments.CommentsScreenState
import io.github.solcott.activitytracker.app.comments.CommentsUi
import io.github.solcott.activitytracker.app.interactions.CommentsPreview
import io.github.solcott.activitytracker.app.interactions.CommentsPreviewBlock
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun CommentsLoaded() {
    ScreenPreview { CommentsUi(CommentsSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun CommentsStates(@PreviewParameter(CommentsStates::class) state: CommentsScreenState) {
    ScreenPreview { CommentsUi(state) }
}

/** Mentions in dark and large text (feed/mentions); [CommentsStates] has each at phone size. */
@PreviewTest
@PreviewScreenVariants
@Composable
private fun CommentsMentions(@PreviewParameter(MentionStates::class) state: CommentsScreenState) {
    ScreenPreview { CommentsUi(state) }
}

/** The list over a wide window's composer, in the readable width, with a pointer: its first row highlighted. */
@PreviewTest
@Preview(name = "desktop", widthDp = 900, heightDp = 600, device = SCREENSHOT_DEVICE)
@Preview(name = "desktop-dark", widthDp = 900, heightDp = 600, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun CommentsMentionsDesktop() {
    AppPreview(platform = UiPlatform.Desktop, darkTheme = isSystemInDarkTheme(), width = null, autoFocus = false) {
        CommentsUi(CommentsSamples.mentions.getValue("mentionSearch"))
    }
}

/** The comments in brief on a page, where a mention is coloured and not a link. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun CommentsPreviewMentions() {
    ComponentPreview {
        val comments = CommentsSamples.mentions.getValue("mentioned").page!!.comments
        CommentsPreviewBlock(
            CommentsPreview.of(comments.count, comments.paging.items, comments.sent, comments.viewerDid),
        )
    }
}

/** The mention samples worth seeing in every variant: the list, someone who can't be mentioned, the line, and a comment's links. */
class MentionStates : OtherSamples<CommentsScreenState>(CommentsSamples.mentions - setOf("mentionList", "mentionUnseenTwo"))

class CommentsStates : OtherSamples<CommentsScreenState>(CommentsSamples.all + CommentsSamples.variants)
