package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.sensors.SensorsSamples
import io.github.solcott.activitytracker.app.sensors.SensorsSheetUi
import io.github.solcott.activitytracker.app.sensors.SensorsState
import io.github.solcott.activitytracker.app.sensors.SensorsUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun SensorsLoaded() {
    ScreenPreview { SensorsUi(SensorsSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun SensorsStates(@PreviewParameter(SensorsStates::class) state: SensorsState) {
    ScreenPreview { SensorsUi(state) }
}

/** Record's sheet: the same body under its title and Done. */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun SensorsSheet() {
    ScreenPreview { SensorsSheetUi(SensorsSamples.lost) }
}

class SensorsStates : OtherSamples<SensorsState>(SensorsSamples.all)
