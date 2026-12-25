package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.CLUB_FORM_ABOUT
import io.github.solcott.activitytracker.app.club.ClubForm
import io.github.solcott.activitytracker.app.club.ClubMentionSamples
import io.github.solcott.activitytracker.app.club.ClubThreadForm
import io.github.solcott.activitytracker.app.club.ClubThreadUi
import io.github.solcott.activitytracker.app.club.ClubUi
import io.github.solcott.activitytracker.app.inbox.InboxSamples
import io.github.solcott.activitytracker.app.inbox.InboxUi
import io.github.solcott.activitytracker.app.ui.adaptive.sheetGround

/** A phone window as tall as what of a club's page or form is under its header, in light and dark theme and at 1.5x font scale. */
@Preview(name = "phone", widthDp = 400, heightDp = 1060, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 1060, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "large-text", widthDp = 400, heightDp = 1500, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
private annotation class PreviewWholePage

/** New thread with the list over its foot: two of the club's members, and someone outside it who can't be picked (feed/mentions). */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun NewThreadMentionList() {
    ScreenPreview { Surface(color = sheetGround) { ClubThreadForm(ClubMentionSamples.composing) } }
}

/** A thread that names Dana and Wiggly Woods, as links (clubs/club-discussions). */
@PreviewTest
@PreviewPhoneSize
@PreviewScreenVariants
@Composable
private fun ClubThreadMentions() {
    ScreenPreview { ClubThreadUi(ClubMentionSamples.page) }
}

/** Replying on it: who started it and who replied. */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun ClubThreadMentionList() {
    ScreenPreview { ClubThreadUi(ClubMentionSamples.replying) }
}

/** Colour alone in the list of threads, where a row opens its thread. */
@PreviewTest
@PreviewWholePage
@Composable
private fun ClubThreadsMentions() {
    ScreenPreview { ClubUi(ClubMentionSamples.threads) }
}

/** Links in a club's description (clubs/club-page). */
@PreviewTest
@PreviewWholePage
@Composable
private fun ClubAboutMentions() {
    ScreenPreview { ClubUi(ClubMentionSamples.about) }
}

/** The line under a description that names someone, and Edit profile with the list over its foot. */
@PreviewTest
@PreviewWholePage
@Composable
private fun CreateClubNames() {
    ScreenPreview { ClubForm(ClubMentionSamples.describing, opened = CLUB_FORM_ABOUT) }
}

@PreviewTest
@Preview(name = "phone", widthDp = 400, heightDp = 1060, device = SCREENSHOT_DEVICE)
@Composable
private fun EditClubMentionList() {
    ScreenPreview { ClubForm(ClubMentionSamples.editing, opened = CLUB_FORM_ABOUT) }
}

/** A club's words in the Inbox: its square picture, and a line whose thread is cut before its club, or wraps (graph/inbox-updates). */
@PreviewTest
@Preview(name = "narrow", widthDp = 320, heightDp = 640, device = SCREENSHOT_DEVICE)
@Preview(name = "large-text", widthDp = 400, heightDp = 1100, fontScale = 2f, device = SCREENSHOT_DEVICE)
@Composable
private fun InboxClubTexts() {
    ScreenPreview { InboxUi(InboxSamples.variants.getValue("clubs")) }
}
