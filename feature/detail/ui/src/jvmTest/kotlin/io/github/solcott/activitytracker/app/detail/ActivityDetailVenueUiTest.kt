package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The activity page's Venue card and the story's venue line (sites/venues, feed/activity-page-layout). */
@OptIn(ExperimentalTestApi::class)
class ActivityDetailVenueUiTest {
    private fun page(name: String) = ActivityDetailSamples.variants.getValue(name).content.data as ActivityDetailPage

    /** The owner's swim: the story names the venue first, and the card trails which of their sessions there it is. */
    @Test
    fun theOwnersVenueCardTrailsTheirSessionNumber() = runComposeUiTest {
        val events = mutableListOf<ActivityDetailEvent>()
        val page = page("venueOwn")
        assertEquals(LogbookStoryKind.Venue, LogbookTexts.story(page).first().kind)
        val state = ActivityDetailState(ContentStates.loaded(page.copy(eventSink = { events += it })), eventSink = {})
        setContent { AppPreview { ActivityDetailUi(state) } }
        onNode(hasScrollToKeyAction()).performScrollToKey(VENUE_KEY)
        onNodeWithTag(VENUE_KEY).assertExists()
        onNodeWithText("Pool · Ice rink").assertExists()
        onNodeWithText("14th").assertExists()
        onNodeWithText("your session").assertExists()
        assertTrue(onAllNodesWithText("Northwest Aquatics").fetchSemanticsNodes().size >= 2, "the story's line and the card's row")
        onNodeWithText("Pool · Ice rink").performClick()
        assertEquals(listOf<ActivityDetailEvent>(ActivityDetailEvent.OpenSite(VenueSamples.venueVisited.uri)), events)
    }

    /** Someone else's: the card, with no session number. */
    @Test
    fun someoneElsesVenueCardHasNoSessionNumber() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("venueOther")) } }
        onNode(hasScrollToKeyAction()).performScrollToKey(VENUE_KEY)
        onNodeWithTag(VENUE_KEY).assertExists()
        onNodeWithText("your session").assertDoesNotExist()
    }

    /** Map narrower than the viewer: no visit served, so neither the story's line nor the card. */
    @Test
    fun mapHiddenNoVenue() = runComposeUiTest {
        val page = page("venueHidden")
        assertTrue(LogbookTexts.story(page).none { it.kind == LogbookStoryKind.Venue })
        setContent { AppPreview { ActivityDetailUi(ActivityDetailSamples.variants.getValue("venueHidden")) } }
        onNodeWithTag(VENUE_KEY).assertDoesNotExist()
        onNodeWithText("Northwest Aquatics").assertDoesNotExist()
    }

    /** The card's texts exist, the ordinals read right, and a venue is neither a dive's site line nor a crag. */
    @Test
    fun theVenueRowsTexts() {
        val swim = VenueSamples.poolSwim.copy(site = VenueSamples.venueVisited, siteSession = 14)
        val row = assertNotNull(SitesReachedTexts.venue(swim))
        assertNull(SitesReachedTexts.venue(VenueSamples.poolSwim))
        assertNull(SitesReachedTexts.crag(swim))
        assertNull(SitesReachedTexts.spot(swim))
        assertNull(ActivityPageTexts.diveSite(swim))
        val ordinals = listOf(1, 2, 3, 4, 11, 12, 13, 21, 22, 23, 101, 111).map { SitesReachedTexts.sessionOrdinal(it) }
        assertEquals(
            listOf("st", "nd", "rd", "th", "th", "th", "th", "st", "nd", "rd", "st", "th"),
            ordinals.map { (it as AppText.Named).name.substringAfterLast('_') },
        )
        val texts = listOfNotNull(SitesReachedTexts.venueTitle, row.line, row.elevation?.value, row.elevation?.unit) + ordinals
        val missing = texts.flatMap(::names).filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
