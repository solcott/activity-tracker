package io.github.solcott.activitytracker.app.record

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Bringing another app's shared workout in (feed/formy-adoption): its From card in place of picking files. */
@OptIn(ExperimentalTestApi::class)
class ImportSharedUiTest {
    @Test
    fun theFromCardNamesTheAppInPlaceOfPickingFiles() = runComposeUiTest {
        setContent { AppPreview { ImportActivityUi(sample("shared")) } }
        onNodeWithText("From Kimbia").assertExists()
        onNodeWithText("The other app keeps its copy", substring = true).assertExists()
        onNodeWithText("Choose", substring = true).assertDoesNotExist()
    }

    @Test
    fun aSummaryOnlyWorkoutSaysWhatItLacks() = runComposeUiTest {
        setContent { AppPreview { ImportActivityUi(sample("sharedSummaryOnly")) } }
        onNodeWithText("No file came with this workout", substring = true).assertExists()
        onNodeWithText("Kimbia").assertExists() // the From line names the app, never the record key
    }

    @Test
    fun aWorkoutThatCouldntBeReadOffersRetry() = runComposeUiTest {
        val events = mutableListOf<ImportActivityEvent>()
        val state = sample("sharedReadFailed")
        setContent { AppPreview { ImportActivityUi(state.copy(eventSink = { events += it })) } }
        onNodeWithText("From another app").assertExists()
        onNodeWithText("Retry").performClick()
        assertEquals(listOf<ImportActivityEvent>(ImportActivityEvent.RetryShared), events)
    }

    private fun sample(name: String) = ImportActivitySamples.variants.getValue(name)
}
