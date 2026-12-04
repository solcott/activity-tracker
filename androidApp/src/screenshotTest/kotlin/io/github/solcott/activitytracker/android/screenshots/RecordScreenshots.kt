package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.record.RecordLayout
import io.github.solcott.activitytracker.app.record.RecordSamples
import io.github.solcott.activitytracker.app.record.RecordState
import io.github.solcott.activitytracker.app.record.RecordUi
import io.github.solcott.activitytracker.app.ui.MapSheetDetent

/** A phone held upright, tall enough for the map over the sheet at its middle height. */
@Preview(name = "phone", widthDp = 400, heightDp = 820, device = SCREENSHOT_DEVICE) annotation class PreviewRecordPhone

/** The recording screen dark and at large text. */
@Preview(name = "dark", widthDp = 400, heightDp = 820, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "large-text", widthDp = 400, heightDp = 820, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
annotation class PreviewRecordVariants

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun RecordLoaded() {
    ScreenPreview { RecordUi(RecordSamples.all.loaded()) }
}

/** Each phase and GPS state at the sheet's middle height. */
@PreviewTest
@PreviewRecordPhone
@Composable
private fun RecordStates(@PreviewParameter(RecordStates::class) state: RecordState) {
    ScreenPreview { RecordUi(state) }
}

/** Recording, dark and at large text. */
@PreviewTest
@PreviewRecordVariants
@Composable
private fun RecordRecordingVariants() {
    ScreenPreview { RecordUi(RecordSamples.all.getValue("recording")) }
}

/** Pulled down: the time, distance and Pause over the map. */
@PreviewTest
@PreviewRecordPhone
@PreviewRecordVariants
@Composable
private fun RecordSheetDown() {
    ScreenPreview { RecordLayout(RecordSamples.all.getValue("recording"), sheet = MapSheetDetent.Peek) }
}

/** Pulled up: the figure tiles, laps and Lap. */
@PreviewTest
@PreviewRecordPhone
@PreviewRecordVariants
@Composable
private fun RecordSheetUp() {
    ScreenPreview { RecordLayout(RecordSamples.all.getValue("laps"), sheet = MapSheetDetent.Full) }
}

/** On a segment, dark and at large text: its card in the figures' place and its line amber on the map. */
@PreviewTest
@PreviewRecordVariants
@Composable
private fun RecordOnSegmentVariants() {
    ScreenPreview { RecordUi(RecordSamples.all.getValue("onSegment")) }
}

/** A segment just finished, dark and at large text. */
@PreviewTest
@PreviewRecordVariants
@Composable
private fun RecordSegmentDoneVariants() {
    ScreenPreview { RecordUi(RecordSamples.all.getValue("segmentDone")) }
}

/** Pulled up on a segment: the Segments group with the live card and those done. */
@PreviewTest
@PreviewRecordPhone
@PreviewRecordVariants
@Composable
private fun RecordSegmentsUp() {
    ScreenPreview { RecordLayout(RecordSamples.all.getValue("segments"), sheet = MapSheetDetent.Full) }
}

/** Pulled up with a strap (record/sensors): the Heart rate tile and the zones card, and the card without zones. */
@PreviewTest
@PreviewRecordPhone
@PreviewRecordVariants
@Composable
private fun RecordHeartUp() {
    ScreenPreview { RecordLayout(RecordSamples.all.getValue("heartRate"), sheet = MapSheetDetent.Full) }
}

@PreviewTest
@PreviewRecordPhone
@Composable
private fun RecordHeartNoZonesUp() {
    ScreenPreview { RecordLayout(RecordSamples.all.getValue("heartNoZones"), sheet = MapSheetDetent.Full) }
}

class RecordStates : OtherSamples<RecordState>(RecordSamples.all + RecordSamples.variants)
