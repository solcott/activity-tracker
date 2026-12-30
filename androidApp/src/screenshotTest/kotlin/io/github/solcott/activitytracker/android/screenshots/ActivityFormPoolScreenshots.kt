package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.record.EntrySamples
import io.github.solcott.activitytracker.app.record.PoolField
import io.github.solcott.activitytracker.app.record.PoolSamples
import io.github.solcott.activitytracker.app.ui.ActivityFormPoolStrip
import io.github.solcott.activitytracker.app.ui.EntryFigures
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup

/** The open strip: light, dark, the largest text, and a wide window. */
@Preview(name = "light", widthDp = 400, heightDp = 460, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 460, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "large-text", widthDp = 400, heightDp = 900, fontScale = 2f, device = SCREENSHOT_DEVICE)
@Preview(name = "wide", widthDp = 720, heightDp = 460, device = SCREENSHOT_DEVICE)
private annotation class PreviewPool

@Composable
private fun Strip(field: PoolField, isOpen: Boolean = true) = ComponentPreview {
    AppGroup(top = 0.dp, inset = 0.dp) { ActivityFormPoolStrip(field, isOpen, enabled = true, onToggle = {}) }
}

/** The Pool strip (record/manual-entry): closed, then open with its lengths in yards, meters and another pool, and what holds it back. */
@PreviewTest @PreviewComponentVariants @Composable private fun PoolStripClosed() = Strip(PoolSamples.yards, isOpen = false)

@PreviewTest @PreviewPool @Composable private fun PoolStripYards() = Strip(PoolSamples.yards)

@PreviewTest @PreviewComponentVariants @Composable private fun PoolStripImperial() = Strip(PoolSamples.imperial)

@PreviewTest @PreviewComponentVariants @Composable private fun PoolStripMeters() = Strip(PoolSamples.meters)

@PreviewTest @PreviewComponentVariants @Composable private fun PoolStripAlone() = Strip(PoolSamples.alone)

@PreviewTest @PreviewPool @Composable private fun PoolStripOther() = Strip(PoolSamples.other)

@PreviewTest @PreviewComponentVariants @Composable private fun PoolStripSuggested() = Strip(PoolSamples.suggested)

@PreviewTest @PreviewComponentVariants @Composable private fun PoolStripNoPool() = Strip(PoolSamples.noPool)

@PreviewTest @PreviewPool @Composable private fun PoolStripWrong() = Strip(PoolSamples.wrong)

/** Add activity's figures card on a swim whose lengths give its distance. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun EntryFiguresSwim() = ComponentPreview { EntryFigures(EntrySamples.swim(), enabled = true) }
