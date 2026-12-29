@file:Suppress("TooManyFunctions") // A preview per state of the strip, the sheet and the list.

package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.record.ExercisePicker
import io.github.solcott.activitytracker.app.record.SetSheet
import io.github.solcott.activitytracker.app.record.SetsField
import io.github.solcott.activitytracker.app.record.SetsSamples
import io.github.solcott.activitytracker.app.ui.ActivityFormSetsStrip
import io.github.solcott.activitytracker.app.ui.ExercisePickerContent
import io.github.solcott.activitytracker.app.ui.SetSheetContent
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup

/** The sheet at a phone's width: light, dark and the largest text. */
@Preview(name = "light", widthDp = 400, heightDp = 640, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 640, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "largeText", widthDp = 400, heightDp = 900, fontScale = 2f, device = SCREENSHOT_DEVICE)
private annotation class PreviewSetSheet

/** What a wide window's dialog holds. */
@Preview(name = "wide", widthDp = 560, heightDp = 600, device = SCREENSHOT_DEVICE) private annotation class PreviewWideSheet

@Composable
private fun Strip(field: SetsField) = ComponentPreview {
    AppGroup(top = 0.dp, inset = 0.dp) { ActivityFormSetsStrip(field, isOpen = true, enabled = true, onToggle = {}) }
}

@Composable private fun Sheet(sheet: SetSheet, wide: Boolean = false) = ComponentPreview { SetSheetContent(sheet, wide, {}) }

@Composable private fun Picker(picker: ExercisePicker, wide: Boolean = false) = ComponentPreview { ExercisePickerContent(picker, wide, {}) }

/** The Sets strip opened (feed/set-editor): a row per exercise, then Add exercise. */
@PreviewTest @PreviewComponentVariants @Composable private fun ActivityFormSetsStripOpen() = Strip(SetsSamples.three)

/** A circuit's rows, and names too long for a line. */
@PreviewTest @PreviewComponentVariants @Composable private fun ActivityFormSetsStripLongNames() = Strip(SetsSamples.longNames)

@PreviewTest @PreviewSetSheet @Composable private fun SetSheetExisting() = Sheet(SetsSamples.sheet)

@PreviewTest @PreviewSetSheet @Composable private fun SetSheetWrong() = Sheet(SetsSamples.sheetWrong)

@PreviewTest @PreviewSetSheet @Composable private fun SetSheetRecorded() = Sheet(SetsSamples.sheetRecorded)

@PreviewTest @PreviewSetSheet @Composable private fun SetSheetTimed() = Sheet(SetsSamples.sheetTimed)

@PreviewTest @PreviewWideSheet @Composable private fun SetSheetWideRecorded() = Sheet(SetsSamples.sheetRecorded, wide = true)

@PreviewTest @PreviewSetSheet @Composable private fun ExerciseList() = Picker(SetsSamples.picker)

@PreviewTest @PreviewSetSheet @Composable private fun ExerciseListNoResults() = Picker(SetsSamples.pickerNoResults)
