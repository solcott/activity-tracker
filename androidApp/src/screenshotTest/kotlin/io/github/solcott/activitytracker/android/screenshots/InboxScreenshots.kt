package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.inbox.InboxSamples
import io.github.solcott.activitytracker.app.inbox.InboxState
import io.github.solcott.activitytracker.app.inbox.InboxUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun InboxLoaded() {
    ScreenPreview { InboxUi(InboxSamples.all.loaded()) }
}

/** The whole page, down to Latest under the decisions (graph/inbox-updates). */
@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun InboxWhole() {
    ScreenPreview { InboxUi(InboxSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun InboxStates(@PreviewParameter(InboxStates::class) state: InboxState) {
    ScreenPreview { InboxUi(state) }
}

/** Invites only, nothing waiting, a failed section, signing in again and an answer in flight (graph/people-inbox). */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun InboxVariants(@PreviewParameter(InboxVariantStates::class) state: InboxState) {
    ScreenPreview { InboxUi(state) }
}

/** Comments alone in large text, where a row's sentence wraps and its dot stays by the first line. */
@PreviewTest
@Preview(name = "large-text", widthDp = 400, heightDp = 960, fontScale = 2f, device = SCREENSHOT_DEVICE)
@Composable
private fun InboxCommentsLarge() {
    ScreenPreview { InboxUi(InboxSamples.variants.getValue("onlyNew")) }
}

/**
 * What others did (graph/inbox-reactions), a row of each kind, light and dark, and in large text with a long sentence wrapped beside its
 * dot.
 */
@PreviewTest
@Preview(name = "light", widthDp = 400, heightDp = 960, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 960, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun InboxPeople() {
    ScreenPreview { InboxUi(InboxSamples.variants.getValue("people")) }
}

@PreviewTest
@Preview(name = "large-text", widthDp = 400, heightDp = 960, fontScale = 2f, device = SCREENSHOT_DEVICE)
@Composable
private fun InboxPeopleLarge() {
    ScreenPreview { InboxUi(InboxSamples.variants.getValue("people")) }
}

/** What the athlete's clubs tell them (clubs/club-updates): an approved request and events that changed, light, dark and in large text. */
@PreviewTest
@Preview(name = "light", widthDp = 400, heightDp = 960, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 960, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun InboxYourClubs() {
    ScreenPreview { InboxUi(InboxSamples.variants.getValue("yourClubs")) }
}

@PreviewTest
@Preview(name = "large-text", widthDp = 400, heightDp = 1_300, fontScale = 2f, device = SCREENSHOT_DEVICE)
@Composable
private fun InboxYourClubsLarge() {
    ScreenPreview { InboxUi(InboxSamples.variants.getValue("yourClubsFolded")) }
}

class InboxStates : OtherSamples<InboxState>(InboxSamples.all)

class InboxVariantStates : OtherSamples<InboxState>(InboxSamples.variants)
