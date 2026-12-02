package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.fixtures.SampleKind
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which panel the import screen shows, and when its one activity's Save is offered, which the Compose and native screens both follow. */
class ImportPanelTest {
    private val samples = ImportActivitySamples.all

    @Test
    fun eachSampleShowsItsPanel() {
        assertEquals(ImportPanel.Pick, samples.getValue(SampleKind.LOADED).panel)
        assertEquals(ImportPanel.Preview, samples.getValue("preview").panel)
        assertEquals(ImportPanel.Batch, samples.getValue("batch").panel)
        assertEquals(ImportPanel.Saved, samples.getValue("batchSaved").panel)
        assertEquals(ImportPanel.AfterImport, samples.getValue("afterImport").panel, "the after-import panel replaces the preview")
    }

    @Test
    fun saveIsOfferedOnlyBesideThePreview() {
        assertEquals(
            setOf("preview", "previewForm", "newDevices", "duplicateCheckFailed"),
            samples.filterValues { it.showsSave }.keys,
        )
    }
}
