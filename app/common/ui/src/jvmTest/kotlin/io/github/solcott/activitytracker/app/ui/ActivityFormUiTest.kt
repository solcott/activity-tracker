package io.github.solcott.activitytracker.app.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.edit.ActivityDetailsFields
import io.github.solcott.activitytracker.app.record.GearField
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.visibility.CategoryVisibility
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlinx.collections.immutable.persistentListOf

/** ui/card-pages, One activity form: figures, Photos with Add, then the sport, title and description, gear and who sees it strips. */
@OptIn(ExperimentalTestApi::class)
class ActivityFormUiTest {
    private val details =
        ActivityDetailsFields(
            description = textFieldStateOf("Dusty climbs, then a tailwind home."),
            diveSite = null,
            media = persistentListOf(),
            maxMedia = 10,
            eventSink = {},
        )
    private val visibility =
        VisibilityFields(
            activity = Visibility.FOLLOWERS,
            categories = persistentListOf(CategoryVisibility(DetailCategory.HEART_RATE, Visibility.SELF)),
        )

    private fun form(sportOpened: () -> Unit = {}) =
        @androidx.compose.runtime.Composable {
            AppPreview {
                ActivityForm(
                    title = textFieldStateOf("Morning Ride"),
                    titlePlaceholder = null,
                    details = details,
                    sport = ActivityFormSport(AppText.written("Ride")) { Text("Sport picker").also { sportOpened() } },
                    figures = persistentListOf(LabeledText(AppText.written("Distance"), AppText.written("42.0 km"))),
                    gear = GearField(),
                    visibility = visibility,
                )
            }
        }

    @Test
    fun everyPartIsThereInOrder() = runComposeUiTest {
        setContent(form())
        onNodeWithTag(ActivityFormTags.FIGURES).assertExists()
        onNodeWithText("42.0 km").assertExists()
        onNodeWithTag(ActivityFormTags.PHOTOS).assertExists()
        onNodeWithTag(ActivityFormTags.ADD_PHOTOS).assertExists()
        onNodeWithText("0 of 10 photos").assertExists()
        onNodeWithTag(ActivityFormTags.SPORT).assertExists()
        onNodeWithTag(ActivityFormTags.TITLE).assertExists()
        onNodeWithTag(ActivityFormTags.GEAR).assertExists()
        onNodeWithTag(ActivityFormTags.VISIBILITY).assertExists()
    }

    @Test
    fun eachStripSummarisesItsValueOnOneLine() = runComposeUiTest {
        setContent(form())
        onNodeWithText("Ride").assertExists()
        onNodeWithText("Morning Ride · Dusty climbs, then a tailwind home.").assertExists()
        onNodeWithText("No gear").assertExists()
        onNodeWithText("Followers · 1 detail narrower").assertExists()
    }

    @Test
    fun aStripOpensInPlace() = runComposeUiTest {
        setContent(form())
        onNodeWithText("Sport picker").assertDoesNotExist()
        onNodeWithTag(ActivityFormTags.SPORT).performClick()
        onNodeWithText("Sport picker").assertIsDisplayed()
    }

    @Test
    fun withoutARouteOrFiguresThereIsNoFiguresCard() = runComposeUiTest {
        setContent { AppPreview { ActivityForm(textFieldStateOf(), null, details, sport = null) } }
        onNodeWithTag(ActivityFormTags.FIGURES).assertDoesNotExist()
        onNodeWithTag(ActivityFormTags.TITLE).assertExists()
        onNodeWithText("No title · Dusty climbs, then a tailwind home.").assertExists()
    }
}
