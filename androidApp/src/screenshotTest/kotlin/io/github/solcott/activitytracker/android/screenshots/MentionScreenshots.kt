package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.activitylist.ActivityCardSamples
import io.github.solcott.activitytracker.app.detail.ActivityDetailSamples
import io.github.solcott.activitytracker.app.detail.ActivityDetailUi
import io.github.solcott.activitytracker.app.edit.EditActivitySamples
import io.github.solcott.activitytracker.app.edit.EditActivityUi
import io.github.solcott.activitytracker.app.posts.PostCard
import io.github.solcott.activitytracker.app.posts.PostCardSamples
import io.github.solcott.activitytracker.app.posts.QuoteFields
import io.github.solcott.activitytracker.app.posts.QuoteSheet
import io.github.solcott.activitytracker.app.posts.QuoteSheetSamples
import io.github.solcott.activitytracker.app.profile.EditProfileSamples
import io.github.solcott.activitytracker.app.profile.EditProfileUi
import io.github.solcott.activitytracker.app.profile.ProfileSamples
import io.github.solcott.activitytracker.app.profile.ProfileUi
import io.github.solcott.activitytracker.app.segment.ConditionsCard
import io.github.solcott.activitytracker.app.segment.TrailReportSamples
import io.github.solcott.activitytracker.app.ui.ActivityCard
import io.github.solcott.activitytracker.app.ui.ActivityFormTitleStrip
import io.github.solcott.activitytracker.app.ui.ActivityFormVisibilityStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.sheetGround
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.lexicon.app.ActivityView

/** The list over a form's foot, in place of its save bar (feed/mentions, "The list in a form"): a phone, on its side, and wide. */
@PreviewTest
@PreviewScreenVariants
@Preview(name = "phone", widthDp = 400, heightDp = 640, device = SCREENSHOT_DEVICE)
@Preview(name = "on-its-side", widthDp = 800, heightDp = 260, device = SCREENSHOT_DEVICE)
@Preview(name = "wide", widthDp = 900, heightDp = 640, device = SCREENSHOT_DEVICE)
@Composable
private fun EditActivityMentionList() {
    ScreenPreview { EditActivityUi(EditActivitySamples.mentions.getValue("mentionList")) }
}

/**
 * With a pointer the list hangs from the field, its first row highlighted. Light only: the renderer draws a popup's window white, which
 * shows at the card's corners in the dark.
 */
@PreviewTest
@Preview(name = "desktop", widthDp = 900, heightDp = 720, device = SCREENSHOT_DEVICE)
@Composable
private fun EditActivityMentionListDesktop() {
    AppPreview(platform = UiPlatform.Desktop, darkTheme = false, width = null, autoFocus = false) {
        EditActivityUi(EditActivitySamples.mentions.getValue("mentionList"))
    }
}

/** Someone mentioned who can't see it: under the description, and under the choices of who sees it (feed/activity-visibility). */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityFormMentionLines() {
    val state = EditActivitySamples.mentions.getValue("mentionUnseen")
    ComponentPreview {
        AppGroup(top = 0.dp, inset = 0.dp) {
            ActivityFormTitleStrip(state.title, null, state.details, isOpen = true, enabled = true, onToggle = {})
        }
        AppGroup(top = 0.dp, inset = 0.dp) {
            state.visibility?.let { ActivityFormVisibilityStrip(it, isOpen = true, enabled = true, onToggle = {}) }
        }
    }
}

/** The quote sheet with the list over its foot, and with the line about Dana, who isn't among the mutuals it's for. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun QuoteSheetMentions(@PreviewParameter(QuoteMentionStates::class) fields: QuoteFields) {
    ScreenPreview {
        Surface(color = sheetGround) { QuoteSheet(fields, "Bob", "Everyone at the trailhead already calls it this.") }
    }
}

class QuoteMentionStates : OtherSamples<QuoteFields>(QuoteSheetSamples.variants.filterKeys { it in setOf("mentionList", "mentionUnseen") })

/** The list over Edit profile's foot while a bio names someone. */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun EditProfileMentionList() {
    ScreenPreview { EditProfileUi(EditProfileSamples.variants.getValue("mentionList")) }
}

/** Links in a post, colour alone in the one it quotes. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun PostCardMentions() {
    ComponentPreview { PostCard(PostCardSamples.mentions, PostCardSamples.viewer, canReport = true, onEvent = {}) }
}

/** Colour alone on the feed's card, where the whole text opens the activity, and plain where the cut runs through a mention. */
@PreviewTest
@PreviewCardVariants
@Composable
private fun ActivityCardMentions(@PreviewParameter(CardMentionStates::class) activity: ActivityView) {
    ComponentPreview {
        ActivityCard(activity, onClick = {}, onAuthorClick = {}, onLike = {}, onOpenMedia = {}, onOpenComments = {})
    }
}

class CardMentionStates : OtherSamples<ActivityView>(ActivityCardSamples.all.filterKeys { it in setOf("mentions", "mentionCut") })

/** Links in a description on the activity's page. */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 900, device = SCREENSHOT_DEVICE)
@Preview(name = "tallPhone-dark", widthDp = 400, heightDp = 900, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun ActivityDetailMentions() {
    ScreenPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("mentions")) }
}

/** Links in a bio. */
@PreviewTest
@PreviewPhoneSize
@PreviewScreenVariants
@Composable
private fun ProfileMentions() {
    ScreenPreview { ProfileUi(ProfileSamples.variants.getValue("mentions")) }
}

/** Colour alone in the note on a segment's Conditions card, which is one button. */
@PreviewTest
@Preview(name = "light", widthDp = 360, heightDp = 480, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 360, heightDp = 480, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "large-text", widthDp = 360, heightDp = 780, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Composable
private fun SegmentConditionsMentions() {
    ComponentPreview { ConditionsCard(checkNotNull(TrailReportSamples.conditionsMentions.reports.card), send = {}) }
}
