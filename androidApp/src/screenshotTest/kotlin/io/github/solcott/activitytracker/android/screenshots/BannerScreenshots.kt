package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppGpsStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.GpsGlyph

/** Banners of both tones: with a trailing action, with a leading glyph, and of text alone (DESIGN.md "Banners"). */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun Banners() {
    ComponentPreview {
        AppBanner(AppBannerTone.Info, action = { AppTextButton(onClick = {}) { Text("Review") } }) { Text("3 duplicates need a look") }
        AppBanner(AppBannerTone.Error, leading = { AppGpsStatus(GpsGlyph.Lost) }) { Text("GPS lost. Recording time only.") }
        AppBanner(AppBannerTone.Error, action = { AppTextButton(onClick = {}) { Text("Dismiss") } }) {
            Text("Saving stopped after 12 of 20 activities.")
        }
        AppBanner(AppBannerTone.Info) { Text("This file's clock has no time zone. Choose the one it was recorded in.") }
    }
}
