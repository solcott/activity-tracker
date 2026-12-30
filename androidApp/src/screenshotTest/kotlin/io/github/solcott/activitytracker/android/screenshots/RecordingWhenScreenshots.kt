package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.EntrySamples
import io.github.solcott.activitytracker.app.ui.EntryWhenStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup

/** A recording's When strip (feed/time-correction): as recorded, moved, by an amount, wrong, and a zone's question. */
@PreviewTest @PreviewEntry @Composable private fun RecordingWhenRecorded() = Moved(EntrySamples.recording)

@PreviewTest @PreviewEntry @Composable private fun RecordingWhenMoved() = Moved(EntrySamples.moved)

@PreviewTest @PreviewEntry @Composable private fun RecordingWhenByAmount() = Moved(EntrySamples.movedByAmount)

@PreviewTest @PreviewEntry @Composable private fun RecordingWhenWrongAmount() = Moved(EntrySamples.wrongAmount)

@PreviewTest @PreviewEntry @Composable private fun RecordingWhenFromReset() = Moved(EntrySamples.movedFromReset)

@PreviewTest @PreviewEntry @Composable private fun RecordingWhenZoneQuestion() = Moved(EntrySamples.zoneQuestion)

@PreviewTest @PreviewEntry @Composable private fun RecordingWhenTooLate() = Moved(EntrySamples.movedTooLate)

@Composable
private fun Moved(fields: EntryFields) = ComponentPreview {
    AppGroup(top = 0.dp, inset = 0.dp) { EntryWhenStrip(fields, isOpen = true, enabled = true, onToggle = {}) }
}
