package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.foundation.rememberCircuitNavigator
import io.github.solcott.activitytracker.app.feed.FeedSamples
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.feed.FeedUi
import io.github.solcott.activitytracker.app.nav.AppShell

/**
 * Android's shell around the feed (ui/app-shell): the attached dusk bar with Add floating above it on a phone, and the 96dp dusk rail with
 * Add at its top on a tablet, light and dark.
 */
@PreviewTest
@Preview(name = "phone", widthDp = 400, heightDp = 891, device = SCREENSHOT_DEVICE)
@Preview(name = "phone-dark", widthDp = 400, heightDp = 891, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "tablet", widthDp = 800, heightDp = 1000, device = SCREENSHOT_DEVICE)
@Preview(name = "tablet-dark", widthDp = 800, heightDp = 1000, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun ShellAroundTheFeed() {
    ScreenPreview(isNavRoot = true) {
        val backStack = SaveableBackStack(FeedScreen)
        val navigator = rememberCircuitNavigator(backStack) {}
        AppShell(backStack, navigator, viewerDid = "did:plc:alice", avatarUrl = "https://example.com/avatar.jpg", canRecord = true) {
            FeedUi(FeedSamples.loaded, it)
        }
    }
}
