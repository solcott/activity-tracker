package io.github.solcott.activitytracker.app.record

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.ActivityFormTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.data.units.formatWhole
import kotlin.test.Test

/** What manual entry says when the athlete can't choose who sees an activity (spaces/client-protocol), and its description field. */
@OptIn(ExperimentalTestApi::class)
class ManualActivityUiTest {
    @Test
    fun aPdsWithoutSpacesSaysTheServerCantNotToSignInAgain() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.all.getValue("spacesUnsupported")) } }
        onNodeWithTag(ActivityFormTags.VISIBILITY).performClick()
        onNodeWithText("Your server doesn't support private activities yet, so they're Public.").assertExists()
        onNodeWithText("Your server doesn't support private activities and details yet", substring = true).assertExists()
        onNodeWithText("Sign in again", substring = true).assertDoesNotExist()
    }

    @Test
    fun aSessionFromBeforeTheSpaceScopeIsAskedToSignInAgain() = runComposeUiTest {
        val state = ManualActivitySamples.all.getValue(SampleKind.LOADED).copy(visibility = VisibilityFields(canChoose = false))
        setContent { AppPreview { ManualActivityUi(state) } }
        onNodeWithTag(ActivityFormTags.VISIBILITY).performClick()
        onNodeWithText("Sign in again to choose who sees your activities", substring = true).assertExists()
    }

    @Test
    fun theDescriptionIsShownToEdit() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.variants.getValue("full")) } }
        onNodeWithText("Evening Ride · Easy spin along the river.").assertExists()
        onNodeWithTag(ActivityFormTags.TITLE).performClick()
        onNodeWithText("Description").assertExists()
        onNodeWithText("Easy spin along the river.").assertExists()
    }

    @Test
    fun aDescriptionPastItsLimitShowsItsCounterAndHoldsSaveBack() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.variants.getValue("tooLong")) } }
        onNodeWithTag(ActivityFormTags.TITLE).performClick()
        onNodeWithText("${formatWhole(1_005L)}/${formatWhole(1_000L)}").assertExists()
        onNodeWithText("Save").assertIsNotEnabled()
    }

    /** ui/card-pages, Adding a ride by hand: the figures, Photos with Add, then the sport, title and description, gear and who sees it. */
    @Test
    fun theFormIsTheSharedActivityForm() = runComposeUiTest {
        setContent { AppPreview { ManualActivityUi(ManualActivitySamples.variants.getValue("full")) } }
        onNodeWithTag(ActivityFormTags.FIGURES).assertExists()
        onNodeWithText("Duration (minutes)", substring = true).assertExists()
        onNodeWithTag(ActivityFormTags.PHOTOS).assertExists()
        onNodeWithTag(ActivityFormTags.ADD_PHOTOS).assertExists()
        onNodeWithTag(ActivityFormTags.SPORT).assertExists()
        onNodeWithTag(ActivityFormTags.GEAR).assertExists()
        onNodeWithTag(ActivityFormTags.VISIBILITY).assertExists()
    }
}
