package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.settings.TrainingZonesSamples
import io.github.solcott.activitytracker.app.settings.TrainingZonesState
import io.github.solcott.activitytracker.app.settings.TrainingZonesUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun TrainingZonesLoaded() {
    ScreenPreview { TrainingZonesUi(TrainingZonesSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun TrainingZonesStates(@PreviewParameter(TrainingZonesStates::class) state: TrainingZonesState) {
    ScreenPreview { TrainingZonesUi(state) }
}

/** The zones' blocks with every kind a sport is trained by and seven zones ("Zone blocks"): on a narrow phone, dark and at large text. */
@PreviewTest
@Preview(name = "narrow", widthDp = 360, heightDp = 1200, device = SCREENSHOT_DEVICE)
@Preview(name = "tall", widthDp = 400, heightDp = 1200, device = SCREENSHOT_DEVICE)
@Preview(name = "tall-dark", widthDp = 400, heightDp = 1200, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "tall-largest-text", widthDp = 400, heightDp = 2400, fontScale = 2f, device = SCREENSHOT_DEVICE)
@Preview(name = "wide", widthDp = 610, heightDp = 1200, device = SCREENSHOT_DEVICE)
@Composable
private fun TrainingZonesSports() {
    ScreenPreview { TrainingZonesUi(TrainingZonesSamples.variants.getValue("runAndRide")) }
}

@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun TrainingZonesSlowPaces() {
    ScreenPreview { TrainingZonesUi(TrainingZonesSamples.variants.getValue("slowPaces")) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun TrainingZonesNoThresholds() {
    ScreenPreview { TrainingZonesUi(TrainingZonesSamples.variants.getValue("noZones")) }
}

class TrainingZonesStates : OtherSamples<TrainingZonesState>(TrainingZonesSamples.all)
