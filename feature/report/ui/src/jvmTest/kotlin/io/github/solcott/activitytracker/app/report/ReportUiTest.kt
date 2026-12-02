package io.github.solcott.activitytracker.app.report

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test

/** moderation/reports: each reason says what it covers, and the sent sheet says what happens next for its subject. */
@OptIn(ExperimentalTestApi::class)
class ReportUiTest {
    @Test
    fun eachReasonShowsItsDescription() = runComposeUiTest {
        setContent { AppPreview { ReportUi(ReportSamples.default) } }
        onNodeWithText("Harassment or rude behavior").assertExists()
        onNodeWithText("Bullying, insults or targeting someone").assertExists()
        onNodeWithText("The app's moderators review reports", substring = true).assertExists()
    }

    @Test
    fun aPublicSubjectsStepsSayOnlyWhereItWent() = runComposeUiTest {
        setContent { AppPreview { ReportUi(ReportSamples.variants.getValue("sent")) } }
        onNodeWithText("It went to the app's moderators", substring = true).assertExists()
        onNodeWithText("each time they do it's recorded", substring = true).assertDoesNotExist()
        onNodeWithText("Block Bob").assertExists()
    }

    @Test
    fun aNonPublicSubjectSaysEachLookIsRecorded() = runComposeUiTest {
        setContent { AppPreview { ReportUi(ReportSamples.variants.getValue("sentPrivate")) } }
        onNodeWithText("each time they do it's recorded", substring = true).assertExists()
    }

    @Test
    fun noBlockOfferWhenAlreadyBlocking() = runComposeUiTest {
        setContent { AppPreview { ReportUi(ReportSamples.variants.getValue("sentNoBlock")) } }
        onNodeWithText("Block Bob").assertDoesNotExist()
        onNodeWithText("Done").assertExists()
    }
}
