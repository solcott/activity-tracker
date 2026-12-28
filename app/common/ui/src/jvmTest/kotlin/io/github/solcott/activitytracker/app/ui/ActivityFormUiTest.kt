package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.edit.ActivityDetailsFields
import io.github.solcott.activitytracker.app.record.CragField
import io.github.solcott.activitytracker.app.record.GearField
import io.github.solcott.activitytracker.app.record.SetsSamples
import io.github.solcott.activitytracker.app.record.TicksField
import io.github.solcott.activitytracker.app.record.VenueField
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.visibility.CategoryVisibility
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/**
 * ui/card-pages, One activity form: figures, the sport with its strips, Photos with Add, then title and description, gear and who sees it.
 */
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

    /** Every strip a sport can bring, in the form's order: figures, the sport's card, Photos, then the rest. */
    private val everyStrip =
        listOf(
            ActivityFormTags.FIGURES,
            ActivityFormTags.SPORT,
            ActivityFormTags.CRAG,
            ActivityFormTicksTags.STRIP,
            ActivityFormTags.VENUE,
            ActivityFormTags.DIVE_SITE,
            ActivityFormSetsTags.STRIP,
            ActivityFormTags.PHOTOS,
            ActivityFormTags.TITLE,
            ActivityFormTags.GEAR,
            ActivityFormTags.VISIBILITY,
        )

    @androidx.compose.runtime.Composable
    private fun EveryStrip() = AppPreview {
        ActivityForm(
            title = textFieldStateOf("Morning Ride"),
            titlePlaceholder = null,
            details = details.copy(diveSite = textFieldStateOf("Ginnie Springs")),
            sport = ActivityFormSport(AppText.written("Climb")) { Text("Sport picker") },
            modifier = Modifier.verticalScroll(rememberScrollState()),
            figures = persistentListOf(LabeledText(AppText.written("Distance"), AppText.written("42.0 km"))),
            gear = GearField(),
            visibility = visibility,
            crag = CragField(),
            ticks = TicksField(),
            venue = VenueField(),
            sets = SetsSamples.three,
        )
    }

    /** ui/card-pages: the sport's card sits under the figures, with what the sport brings in it, before Photos. */
    @Test
    fun theSportsStripsSitUnderIt() = runComposeUiTest {
        setContent { EveryStrip() }
        val tops = everyStrip.map { onNodeWithTag(it).getUnclippedBoundsInRoot().top }
        assertEquals(tops.sorted(), tops)
        assertEquals(tops.distinct(), tops)
    }

    /** One strip is open at a time, across both cards. */
    @Test
    fun openingAStripInOneCardClosesTheOthers() = runComposeUiTest {
        setContent { EveryStrip() }
        onNodeWithTag(ActivityFormTags.SPORT).performClick()
        onNodeWithText("Sport picker").assertExists()
        onNodeWithTag(ActivityFormTags.TITLE).performScrollTo().performClick()
        onNodeWithText("Sport picker").assertDoesNotExist()
        onNodeWithTag(ActivityFormTags.CRAG).performScrollTo().performClick()
        onNodeWithText("Search crags").assertExists()
        onNodeWithText("Description").assertDoesNotExist()
    }
}
