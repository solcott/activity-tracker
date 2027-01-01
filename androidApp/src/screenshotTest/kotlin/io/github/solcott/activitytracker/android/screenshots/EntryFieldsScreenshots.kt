package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.EntrySamples
import io.github.solcott.activitytracker.app.ui.EntryFigures
import io.github.solcott.activitytracker.app.ui.EntryFiguresStrip
import io.github.solcott.activitytracker.app.ui.EntryWhenStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup

/** Add activity's figures card with More details open (record/manual-entry). */
@PreviewTest @PreviewEntry @Composable private fun EntryFiguresMore() = ComponentPreview { EntryFigures(EntrySamples.more, enabled = true) }

@PreviewTest
@PreviewEntry
@Composable
private fun EntryFiguresWrong() = ComponentPreview { EntryFigures(EntrySamples.allWrong, enabled = true) }

@PreviewTest @PreviewEntry @Composable private fun EntryFiguresLong() = ComponentPreview { EntryFigures(EntrySamples.long, enabled = true) }

/** Edit activity's two strips, folded then open. */
@PreviewTest @PreviewEntry @Composable private fun EntryStripsFolded() = Strips(EntrySamples.more, isOpen = false)

@PreviewTest @PreviewEntry @Composable private fun EntryStripsOpen() = Strips(EntrySamples.more, isOpen = true)

/** A recording's Figures strip (feed/figure-corrections): a corrected distance, gaps alone, and one that couldn't be read. */
@PreviewTest @PreviewEntry @Composable private fun RecordingFiguresCorrected() = Recording(EntrySamples.corrected)

@PreviewTest @PreviewEntry @Composable private fun RecordingFiguresGaps() = Recording(EntrySamples.gaps)

@PreviewTest @PreviewEntry @Composable private fun RecordingFiguresWrong() = Recording(EntrySamples.correctedWrong)

@PreviewTest @PreviewEntry @Composable private fun RecordingFiguresUnreadable() = Recording(EntrySamples.unreadableRecording)

@Composable
private fun Recording(fields: EntryFields) = ComponentPreview {
    AppGroup(top = 0.dp, inset = 0.dp) { EntryFiguresStrip(fields, isOpen = true, enabled = true, onToggle = {}) }
}

@Composable
private fun Strips(fields: EntryFields, isOpen: Boolean) = ComponentPreview {
    AppGroup(top = 0.dp, inset = 0.dp) {
        EntryWhenStrip(fields, isOpen, enabled = true, onToggle = {})
        EntryFiguresStrip(fields, isOpen, enabled = true, onToggle = {})
    }
}
