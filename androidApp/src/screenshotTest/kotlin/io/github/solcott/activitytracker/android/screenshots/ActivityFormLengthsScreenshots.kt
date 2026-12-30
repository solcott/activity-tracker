@file:Suppress("TooManyFunctions") // A preview per state of the strip and the sheet.

package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.record.LengthsField
import io.github.solcott.activitytracker.app.record.LengthsSamples
import io.github.solcott.activitytracker.app.record.LengthsSheet
import io.github.solcott.activitytracker.app.ui.ActivityFormLengthsStrip
import io.github.solcott.activitytracker.app.ui.LengthsSheetContent
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup

/** The open strip: light, dark, the largest text, and a wide window. */
@Preview(name = "light", widthDp = 400, heightDp = 640, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 640, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "large-text", widthDp = 400, heightDp = 1_250, fontScale = 2f, device = SCREENSHOT_DEVICE)
@Preview(name = "wide", widthDp = 720, heightDp = 600, device = SCREENSHOT_DEVICE)
private annotation class PreviewLengths

/** The sheet at a phone's width: light, dark and the largest text. */
@Preview(name = "light", widthDp = 400, heightDp = 720, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 720, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "large-text", widthDp = 400, heightDp = 1_100, fontScale = 2f, device = SCREENSHOT_DEVICE)
private annotation class PreviewLengthsSheet

/** What a wide window's dialog holds. */
@Preview(name = "wide", widthDp = 560, heightDp = 660, device = SCREENSHOT_DEVICE) private annotation class PreviewWideLengths

@Composable
private fun Strip(field: LengthsField, isOpen: Boolean = true) = ComponentPreview {
    AppGroup(top = 0.dp, inset = 0.dp) { ActivityFormLengthsStrip(field, isOpen, enabled = true, onToggle = {}) }
}

@Composable private fun Sheet(sheet: LengthsSheet, wide: Boolean = false) = ComponentPreview { LengthsSheetContent(sheet, wide, {}) }

/** The Lengths strip (feed/length-editor): closed, then open with likely miscounts, none, corrected, and with a pool that can't be. */
@PreviewTest @PreviewComponentVariants @Composable private fun LengthsStripClosed() = Strip(LengthsSamples.toCheck, isOpen = false)

@PreviewTest @PreviewLengths @Composable private fun LengthsStripToCheck() = Strip(LengthsSamples.toCheck)

@PreviewTest @PreviewComponentVariants @Composable private fun LengthsStripGood() = Strip(LengthsSamples.good)

@PreviewTest @PreviewLengths @Composable private fun LengthsStripMany() = Strip(LengthsSamples.many)

@PreviewTest @PreviewLengths @Composable private fun LengthsStripCorrected() = Strip(LengthsSamples.corrected)

@PreviewTest @PreviewLengths @Composable private fun LengthsStripWrongPool() = Strip(LengthsSamples.wrongPool)

@PreviewTest @PreviewComponentVariants @Composable private fun LengthsStripUnreadable() = Strip(LengthsSamples.unreadable)

@PreviewTest @PreviewLengthsSheet @Composable private fun LengthsSheetOpened() = Sheet(LengthsSamples.sheetOpened)

@PreviewTest @PreviewLengthsSheet @Composable private fun LengthsSheetSelecting() = Sheet(LengthsSamples.sheetSelecting)

@PreviewTest @PreviewWideLengths @Composable private fun LengthsSheetWide() = Sheet(LengthsSamples.sheetOpened, wide = true)
