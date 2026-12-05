package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.record.DuplicateCompareSamples
import io.github.solcott.activitytracker.app.record.ImportActivityState
import io.github.solcott.activitytracker.app.record.ImportActivityUi

/** Compare over a single file's import (feed/duplicate-compare): a page at every size. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun DuplicateCompareLoaded() {
    ScreenPreview { ImportActivityUi(DuplicateCompareSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun DuplicateCompareStates(@PreviewParameter(DuplicateCompareStates::class) state: ImportActivityState) {
    ScreenPreview { ImportActivityUi(state) }
}

/** Compare on a batch row: a page on a phone, the side pane in the grid's place from 840 wide. */
@PreviewTest
@PreviewScreenSizes
@Composable
private fun DuplicateCompareBatch() {
    ScreenPreview { ImportActivityUi(DuplicateCompareSamples.all.getValue("twiceInBatch")) }
}

class DuplicateCompareStates : OtherSamples<ImportActivityState>(DuplicateCompareSamples.all)
