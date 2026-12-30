@file:Suppress("TooManyFunctions") // A preview per state of the strip and the sheet.

package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.record.DiveField
import io.github.solcott.activitytracker.app.record.DiveSamples
import io.github.solcott.activitytracker.app.record.EntrySamples
import io.github.solcott.activitytracker.app.record.TankSheet
import io.github.solcott.activitytracker.app.ui.ActivityFormDiveStrip
import io.github.solcott.activitytracker.app.ui.EntryFigures
import io.github.solcott.activitytracker.app.ui.TankSheetContent
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup

/** The open strip: light, dark, the largest text, and four fields across in a wide window. */
@Preview(name = "light", widthDp = 400, heightDp = 860, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 860, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "large-text", widthDp = 400, heightDp = 2_050, fontScale = 2f, device = SCREENSHOT_DEVICE)
@Preview(name = "wide", widthDp = 720, heightDp = 640, device = SCREENSHOT_DEVICE)
private annotation class PreviewDive

/** The whole tank sheet: at a phone's width in light, dark and the largest text, and what a wide window's dialog holds. */
@Preview(name = "light", widthDp = 400, heightDp = 1_020, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 1_020, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "large-text", widthDp = 400, heightDp = 1_900, fontScale = 2f, device = SCREENSHOT_DEVICE)
@Preview(name = "wide", widthDp = 560, heightDp = 1_020, device = SCREENSHOT_DEVICE)
private annotation class PreviewTank

@Composable
private fun Strip(field: DiveField, isOpen: Boolean = true) = ComponentPreview {
    AppGroup(top = 0.dp, inset = 0.dp) { ActivityFormDiveStrip(field, isOpen, enabled = true, onToggle = {}) }
}

@Composable private fun Sheet(sheet: TankSheet) = ComponentPreview { TankSheetContent(sheet, {}) }

/** The Dive strip (feed/dive-editor): closed, then open on two tanks, with More dive figures, in imperial and with problems. */
@PreviewTest @PreviewComponentVariants @Composable private fun DiveStripClosed() = Strip(DiveSamples.twoTanks, isOpen = false)

@PreviewTest @PreviewDive @Composable private fun DiveStripTwoTanks() = Strip(DiveSamples.twoTanks)

@PreviewTest @PreviewDive @Composable private fun DiveStripMore() = Strip(DiveSamples.more)

@PreviewTest @PreviewDive @Composable private fun DiveStripImperial() = Strip(DiveSamples.imperial)

@PreviewTest @PreviewDive @Composable private fun DiveStripWrong() = Strip(DiveSamples.allWrong)

/** Freediving, with no tanks, and tanks that say little. */
@PreviewTest @PreviewComponentVariants @Composable private fun DiveStripFreediving() = Strip(DiveSamples.freediving)

@PreviewTest @PreviewDive @Composable private fun DiveStripSparseTanks() = Strip(DiveSamples.sparseTanks)

/** A recorded dive's (feed/dive-editor): nothing filled in, completed and corrected, and a gauge's in imperial with a problem. */
@PreviewTest @PreviewDive @Composable private fun DiveStripRecorded() = Strip(DiveSamples.recorded)

@PreviewTest @PreviewDive @Composable private fun DiveStripRecordedCorrected() = Strip(DiveSamples.recordedCorrected)

@PreviewTest @PreviewDive @Composable private fun DiveStripRecordedGaps() = Strip(DiveSamples.recordedGaps)

/** Add activity's figures card on a dive: no temperature, and no distance or climb. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun EntryFiguresDive() = ComponentPreview { EntryFigures(EntrySamples.dive(), enabled = true) }

@PreviewTest @PreviewTank @Composable private fun TankSheetExisting() = Sheet(DiveSamples.sheet)

@PreviewTest @PreviewTank @Composable private fun TankSheetNew() = Sheet(DiveSamples.sheetNew)

@PreviewTest @PreviewTank @Composable private fun TankSheetStoredSize() = Sheet(DiveSamples.sheetStoredSize)

@PreviewTest @PreviewTank @Composable private fun TankSheetOtherMix() = Sheet(DiveSamples.sheetOtherMix)

@PreviewTest @PreviewTank @Composable private fun TankSheetImperial() = Sheet(DiveSamples.sheetImperial)

@PreviewTest @PreviewTank @Composable private fun TankSheetWrong() = Sheet(DiveSamples.sheetWrong)

/** A transmitter's tank, its gas and size corrected, and one whose end pressure can be typed. */
@PreviewTest @PreviewTank @Composable private fun TankSheetRecorded() = Sheet(DiveSamples.sheetRecorded)

@PreviewTest @PreviewTank @Composable private fun TankSheetRecordedOther() = Sheet(DiveSamples.sheetRecordedOther)

@PreviewTest @PreviewTank @Composable private fun TankSheetRecordedStart() = Sheet(DiveSamples.sheetRecordedStart)
