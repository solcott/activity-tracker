package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityClubEvent
import kotlin.test.Test
import kotlin.test.assertEquals

/** The activity page's club event (clubs/club-events): the club and the event named under the author, each opening its page. */
@OptIn(ExperimentalTestApi::class)
class ClubEventLineUiTest {
    private val linked =
        ActivityClubEvent(
            AtUri.of(Did("did:plc:lonepeak"), Nsid.CALENDAR_EVENT, "3kevent1"),
            name = "Saturday dawn patrol",
            club = Did("did:plc:lonepeak"),
            clubName = "Lone Peak Riders",
        )

    private fun page(event: ActivityClubEvent?, events: MutableList<ActivityDetailEvent>) =
        ActivityDetailSamples.page.let { page -> page.copy(activity = page.activity.copy(clubEvent = event), eventSink = { events += it }) }

    @Test
    fun theClubAndTheEventEachOpenTheirPage() = runComposeUiTest {
        val events = mutableListOf<ActivityDetailEvent>()
        setContent { AppPreview { ActivityDetailUi(ActivityDetailState(ContentStates.loaded(page(linked, events)), eventSink = {})) } }
        onNodeWithText("Lone Peak Riders").performClick()
        onNodeWithText("Saturday dawn patrol").performClick()
        assertEquals(listOf(ActivityDetailEvent.OpenClubOfEvent, ActivityDetailEvent.OpenClubEvent), events)
    }

    @Test
    fun anActivityAtNoEventNamesNone() = runComposeUiTest {
        setContent {
            AppPreview { ActivityDetailUi(ActivityDetailState(ContentStates.loaded(page(null, mutableListOf())), eventSink = {})) }
        }
        onNodeWithText("Saturday dawn patrol").assertDoesNotExist()
    }
}
