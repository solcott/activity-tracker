package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.nav.SettingsListDetailPreview
import io.github.solcott.activitytracker.app.preview.SessionPreviewSubUis
import io.github.solcott.activitytracker.app.settings.AccountSamples
import io.github.solcott.activitytracker.app.settings.AccountScreen
import io.github.solcott.activitytracker.app.settings.AccountUi
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsSamples
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsUi
import io.github.solcott.activitytracker.app.settings.PrivacyZonesSamples
import io.github.solcott.activitytracker.app.settings.PrivacyZonesUi
import io.github.solcott.activitytracker.app.settings.SettingsSamples
import io.github.solcott.activitytracker.app.settings.SettingsUi
import io.github.solcott.activitytracker.app.settings.TrainingZonesSamples
import io.github.solcott.activitytracker.app.settings.TrainingZonesScreen
import io.github.solcott.activitytracker.app.settings.TrainingZonesUi
import io.github.solcott.activitytracker.app.ui.adaptive.DesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.DesktopChromeTitle
import io.github.solcott.activitytracker.app.ui.adaptive.LocalDesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform

// Settings on a wide window (ui/settings-layout): the list beside a page it opened, and beside the page shown until a row is chosen.

@PreviewTest
@Preview(name = "desktop", widthDp = 1200, heightDp = 800, device = SCREENSHOT_DEVICE)
@Composable
private fun SettingsListDetailPageOpen() {
    ScreenPreview {
        SettingsListDetailPreview(
            list = { SettingsUi(SettingsSamples.default) },
            page = { PrivacyZonesUi(PrivacyZonesSamples.all.loaded()) },
        )
    }
}

@PreviewTest
@Preview(name = "desktop", widthDp = 1200, heightDp = 800, device = SCREENSHOT_DEVICE)
@Composable
private fun SettingsListDetailFirstPage() {
    ScreenPreview {
        SettingsListDetailPreview(
            list = { SettingsUi(SettingsSamples.default) },
            page = { ActivityDefaultsUi(ActivityDefaultsSamples.default) },
            pageOpen = false,
        )
    }
}

@PreviewTest
@Preview(name = "desktop", widthDp = 1200, heightDp = 800, device = SCREENSHOT_DEVICE)
@Composable
private fun SettingsListDetailAccount() {
    ScreenPreview {
        SettingsListDetailPreview(
            list = { SettingsUi(SettingsSamples.default) },
            page = { AccountUi(AccountSamples.default) },
            shownPage = AccountScreen,
        )
    }
}

/** Training zones beside the list: its blocks are as wide as their group in the pane, never to the pane's edges. */
@PreviewTest
@Preview(name = "desktop", widthDp = 1200, heightDp = 1000, device = SCREENSHOT_DEVICE)
@Preview(name = "expanded", widthDp = 900, heightDp = 1000, device = SCREENSHOT_DEVICE)
@Composable
private fun SettingsListDetailTrainingZones() {
    ScreenPreview {
        SettingsListDetailPreview(
            list = { SettingsUi(SettingsSamples.default) },
            page = { TrainingZonesUi(TrainingZonesSamples.variants.getValue("runAndRide")) },
            shownPage = TrainingZonesScreen,
        )
    }
}

/** The split as the web shell frames it: one sky over both panes, inside the header's width (ui/web-shell). */
@PreviewTest
@Preview(name = "web", widthDp = 1440, heightDp = 900, device = SCREENSHOT_DEVICE)
@Composable
private fun SettingsListDetailWeb() {
    AppPreview(
        platform = UiPlatform.Web,
        subUis = SessionPreviewSubUis,
        width = null,
        darkTheme = isSystemInDarkTheme(),
        autoFocus = false,
    ) {
        CompositionLocalProvider(LocalWebChrome provides remember { WebChrome() }) {
            SettingsListDetailPreview(
                list = { SettingsUi(SettingsSamples.default) },
                page = { PrivacyZonesUi(PrivacyZonesSamples.all.loaded()) },
            )
        }
    }
}

/** The split under desktop's toolbar, which reads "Settings" (ui/settings-layout); the toolbar stands in as its title alone. */
@PreviewTest
@Preview(name = "desktop shell", widthDp = 1200, heightDp = 800, device = SCREENSHOT_DEVICE)
@Composable
private fun SettingsListDetailDesktop() {
    AppPreview(
        platform = UiPlatform.Desktop,
        subUis = SessionPreviewSubUis,
        width = null,
        darkTheme = isSystemInDarkTheme(),
        autoFocus = false,
    ) {
        val chrome = remember { DesktopChrome() }
        CompositionLocalProvider(LocalDesktopChrome provides chrome) {
            Column {
                Row(Modifier.height(52.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    DesktopChromeTitle(chrome)
                }
                SettingsListDetailPreview(
                    list = { SettingsUi(SettingsSamples.default) },
                    page = { PrivacyZonesUi(PrivacyZonesSamples.all.loaded()) },
                )
            }
        }
    }
}
