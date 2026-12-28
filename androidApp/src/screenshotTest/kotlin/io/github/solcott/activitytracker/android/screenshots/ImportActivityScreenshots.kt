package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.record.ImportActivitySamples
import io.github.solcott.activitytracker.app.record.ImportActivityState
import io.github.solcott.activitytracker.app.record.ImportActivityUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ImportActivityLoaded() {
    ScreenPreview { ImportActivityUi(ImportActivitySamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ImportActivityStates(@PreviewParameter(ImportActivityStates::class) state: ImportActivityState) {
    ScreenPreview { ImportActivityUi(state) }
}

/** The form itself, tall enough to reach it: a ride's, and a dive's with its site under the sport (ui/card-pages). */
@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun ImportActivityForm(@PreviewParameter(ImportFormStates::class) state: ImportActivityState) {
    ScreenPreview { ImportActivityUi(state) }
}

class ImportFormStates :
    OtherSamples<ImportActivityState>(
        (ImportActivitySamples.all + ImportActivitySamples.variants).filterKeys { it == "previewForm" || it == "diveZone" },
    )

/** The batch on the calendar at every size (the grid in the side pane from 900 wide) and large text. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ImportActivityBatch() {
    ScreenPreview { ImportActivityUi(ImportActivitySamples.all.getValue("batch")) }
}

class ImportActivityStates : OtherSamples<ImportActivityState>(ImportActivitySamples.all)

/** Bringing a shared workout in (feed/formy-adoption): its From card in place of picking files, read from a file or only a summary. */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun ImportActivityShared(@PreviewParameter(ImportSharedStates::class) state: ImportActivityState) {
    ScreenPreview { ImportActivityUi(state) }
}

class ImportSharedStates : OtherSamples<ImportActivityState>(ImportActivitySamples.variants.filterKeys { it.startsWith("shared") })
