package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubSamples
import io.github.solcott.activitytracker.app.club.ClubUi
import io.github.solcott.activitytracker.app.club.ClubsHomeSamples
import io.github.solcott.activitytracker.app.club.ClubsHomeUi
import io.github.solcott.activitytracker.app.detail.ActivityDetailSamples
import io.github.solcott.activitytracker.app.detail.ActivityDetailUi
import io.github.solcott.activitytracker.app.edit.EditActivitySamples
import io.github.solcott.activitytracker.app.edit.EditActivityUi
import io.github.solcott.activitytracker.app.feed.FeedSamples
import io.github.solcott.activitytracker.app.feed.FeedUi
import io.github.solcott.activitytracker.app.feed.ImportBatchSamples
import io.github.solcott.activitytracker.app.feed.ImportBatchUi
import io.github.solcott.activitytracker.app.gear.EditGearSamples
import io.github.solcott.activitytracker.app.gear.EditGearUi
import io.github.solcott.activitytracker.app.preview.SessionPreviewSubUis
import io.github.solcott.activitytracker.app.profile.EditProfileSamples
import io.github.solcott.activitytracker.app.profile.EditProfileUi
import io.github.solcott.activitytracker.app.ui.adaptive.ContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalContentAlignment
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeMargin
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform

/** A wide web window, inside the shell's bar: 1,280dp, the size the finish review checks (ui/web-shell). */
@Preview(name = "web", widthDp = 1_280, heightDp = 900, device = SCREENSHOT_DEVICE) private annotation class PreviewWebSize

/**
 * A page as the web shell frames it, under its bar (which the preview leaves out): the sky's heading, content starting under it
 * (`LocalContentAlignment`) and the site footer, as `AppShell` provides them.
 */
@Composable
private fun WebShellPreview(compact: Boolean = false, content: @Composable () -> Unit) {
    AppPreview(
        platform = UiPlatform.Web,
        subUis = SessionPreviewSubUis,
        width = null,
        darkTheme = isSystemInDarkTheme(),
        isNavRoot = true,
        autoFocus = false,
    ) {
        CompositionLocalProvider(
            LocalWebChrome provides WebChrome(),
            LocalContentAlignment provides ContentAlignment.Start(webChromeMargin(compact)),
            content = content,
        )
    }
}

/** The web feed: its cards under the heading and the side column beside them (feed/feed-cards). */
@PreviewTest
@PreviewWebSize
@Composable
private fun WebFeed() {
    WebShellPreview { FeedUi(FeedSamples.all.loaded()) }
}

/** A list page, its column under the heading. */
@PreviewTest
@PreviewWebSize
@Composable
private fun WebClubsHome() {
    WebShellPreview { ClubsHomeUi(ClubsHomeSamples.all.loaded()) }
}

/** A form, its readable column under the heading. */
@PreviewTest
@PreviewWebSize
@Composable
private fun WebEditProfile() {
    WebShellPreview { EditProfileUi(EditProfileSamples.all.loaded()) }
}

/** A list with a side pane: the cards under the heading, the month grid ending where the shell's row does. */
@PreviewTest
@PreviewWebSize
@Composable
private fun WebImportBatch() {
    WebShellPreview { ImportBatchUi(ImportBatchSamples.all.loaded()) }
}

/** The activity page: its title in the sky, not on the panel, and both panes inside the shell's row. */
@PreviewTest
@PreviewWebSize
@Composable
private fun WebActivity() {
    WebShellPreview { ActivityDetailUi(ActivityDetailSamples.all.loaded()) }
}

/** An edit form with a side pane: its cards under the heading, Save beside them where the shell's row ends. */
@PreviewTest
@PreviewWebSize
@Composable
private fun WebEditActivity() {
    WebShellPreview { EditActivityUi(EditActivitySamples.all.loaded()) }
}

/** An edit form whose pane is Save alone. */
@PreviewTest
@PreviewWebSize
@Composable
private fun WebEditGear() {
    WebShellPreview { EditGearUi(EditGearSamples.all.loaded()) }
}

/** A club on a phone-width web page: the Member menu under the header's words, so the name keeps the width (clubs/club-page). */
@PreviewTest
@Preview(name = "web-phone", widthDp = 390, heightDp = 800, device = SCREENSHOT_DEVICE)
@Composable
private fun WebPhoneClub() {
    WebShellPreview(compact = true) { ClubUi(ClubSamples.header.getValue("sage")) }
}
