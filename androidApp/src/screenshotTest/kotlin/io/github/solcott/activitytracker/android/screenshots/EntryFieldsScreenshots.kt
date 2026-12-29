package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.EntrySamples
import io.github.solcott.activitytracker.app.ui.EntryFigures
import io.github.solcott.activitytracker.app.ui.EntryFiguresStrip
import io.github.solcott.activitytracker.app.ui.EntryWhenStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup

/** The whole card: light, dark, the largest text, and four fields across in a wide window. */
@Preview(name = "light", widthDp = 400, heightDp = 860, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 860, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "large-text", widthDp = 400, heightDp = 2_050, fontScale = 2f, device = SCREENSHOT_DEVICE)
@Preview(name = "wide", widthDp = 720, heightDp = 600, device = SCREENSHOT_DEVICE)
private annotation class PreviewEntry

/** Add activity's figures card with More figures open (record/manual-entry). */
@PreviewTest @PreviewEntry @Composable private fun EntryFiguresMore() = ComponentPreview { EntryFigures(EntrySamples.more, enabled = true) }

@PreviewTest
@PreviewEntry
@Composable
private fun EntryFiguresWrong() = ComponentPreview { EntryFigures(EntrySamples.allWrong, enabled = true) }

@PreviewTest @PreviewEntry @Composable private fun EntryFiguresLong() = ComponentPreview { EntryFigures(EntrySamples.long, enabled = true) }

/** Edit activity's two strips, folded then open. */
@PreviewTest @PreviewEntry @Composable private fun EntryStripsFolded() = Strips(EntrySamples.more, isOpen = false)

@PreviewTest @PreviewEntry @Composable private fun EntryStripsOpen() = Strips(EntrySamples.more, isOpen = true)

@Composable
private fun Strips(fields: EntryFields, isOpen: Boolean) = ComponentPreview {
    AppGroup(top = 0.dp, inset = 0.dp) {
        EntryWhenStrip(fields, isOpen, enabled = true, onToggle = {})
        EntryFiguresStrip(fields, isOpen, enabled = true, onToggle = {})
    }
}
