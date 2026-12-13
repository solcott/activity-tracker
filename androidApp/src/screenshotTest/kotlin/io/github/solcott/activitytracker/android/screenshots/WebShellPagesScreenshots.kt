package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubsHomeSamples
import io.github.solcott.activitytracker.app.club.ClubsHomeUi
import io.github.solcott.activitytracker.app.feed.FeedSamples
import io.github.solcott.activitytracker.app.feed.FeedUi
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
private fun WebShellPreview(content: @Composable () -> Unit) {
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
            LocalContentAlignment provides ContentAlignment.Start(webChromeMargin(compact = false)),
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
