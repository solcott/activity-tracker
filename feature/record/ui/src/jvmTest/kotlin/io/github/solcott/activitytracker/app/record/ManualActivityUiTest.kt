package io.github.solcott.activitytracker.app.record

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.ActivityFormTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.data.units.formatWhole
import kotlin.test.Test
import kotlin.test.assertEquals

/** What manual entry says when the athlete can't choose who sees an activity (spaces/client-protocol), and its description field. */
@OptIn(ExperimentalTestApi::class)
class ManualActivityUiTest {
    @Test
    fun aPdsWithoutSpacesSaysTheServerCantNotToSignInAgain() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.all.getValue("spacesUnsupported")) } }
        onNodeWithTag(ActivityFormTags.VISIBILITY).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("Your server doesn't support private activities yet, so they're Public.").assertExists()
        onNodeWithText("Your server doesn't support private activities and details yet", substring = true).assertExists()
        onNodeWithText("Sign in again", substring = true).assertDoesNotExist()
    }

    @Test
    fun aSessionFromBeforeTheSpaceScopeIsAskedToSignInAgain() = runComposeUiTest {
        val state = ManualActivitySamples.all.getValue(SampleKind.LOADED).copy(visibility = VisibilityFields(canChoose = false))
        setContent { AppPreview { ManualActivityUi(state) } }
        onNodeWithTag(ActivityFormTags.VISIBILITY).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("Sign in again to choose who sees your activities", substring = true).assertExists()
    }

    @Test
    fun theDescriptionIsShownToEdit() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.variants.getValue("full")) } }
        onNodeWithText("Evening Ride · Easy spin along the river.").assertExists()
        onNodeWithTag(ActivityFormTags.TITLE).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("Description").assertExists()
        onNodeWithText("Easy spin along the river.").assertExists()
    }

    @Test
    fun aDescriptionPastItsLimitShowsItsCounterAndHoldsSaveBack() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.variants.getValue("tooLong")) } }
        onNodeWithTag(ActivityFormTags.TITLE).performSemanticsAction(SemanticsActions.OnClick)
        onNodeWithText("${formatWhole(1_005L)}/${formatWhole(1_000L)}").assertExists()
        onNode(hasText("Save") and hasClickAction()).assertIsNotEnabled()
    }

    /** ui/card-pages, Adding a ride by hand: the figures, Photos with Add, then the sport, title and description, gear and who sees it. */
    @Test
    fun theFormIsTheSharedActivityForm() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.variants.getValue("full")) } }
        onNodeWithTag(ActivityFormTags.FIGURES).assertExists()
        onNodeWithText("Minutes").assertExists()
        onNodeWithTag(ActivityFormTags.PHOTOS).assertExists()
        onNodeWithTag(ActivityFormTags.ADD_PHOTOS).assertExists()
        onNodeWithTag(ActivityFormTags.SPORT).assertExists()
        onNodeWithTag(ActivityFormTags.GEAR).assertExists()
        onNodeWithTag(ActivityFormTags.VISIBILITY).assertExists()
    }

    /** adopt-save-bar, A create form held: with no duration the bar says one is needed and Save is unavailable. */
    @Test
    fun withNoDurationTheBarSaysOneIsNeeded() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.all.getValue(SampleKind.INVALID)) } }
        onNodeWithText("Enter a duration to save").assertExists()
        onNode(hasText("Save") and hasClickAction()).assertIsNotEnabled()
    }

    @Test
    fun aFilledFormSavesFromTheBarSayingWhatItSaves() = runComposeUiTest {
        var sent: ManualActivityEvent? = null
        setContent {
            AppPreview { ManualActivityUi(ManualActivitySamples.all.getValue(SampleKind.LOADED).copy(eventSink = { sent = it })) }
        }
        onNodeWithText("Saves to your log").assertExists()
        onNode(hasText("Save") and hasClickAction()).assertIsEnabled().performClick()
        assertEquals(ManualActivityEvent.Save, sent)
    }
}
