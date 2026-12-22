package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.data.clubs.RsvpAnswer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The club's Events tab, an event's page and the New event form (clubs/club-events). */
@OptIn(ExperimentalTestApi::class)
class ClubEventUiTest {
    private fun show(content: @Composable () -> Unit, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppPreview { content() } }
        checks()
    }

    @Test
    fun anOrganiserMakesAnEventAndASeriesOpensItsDatesWhileItsCardOpensTheEvent() {
        val sent = mutableListOf<ClubEvent>()
        show({ ClubUi(ClubEventSamples.variants.getValue("withPast").copy(eventSink = { sent += it })) }) {
            onAllNodesWithText("New event").filter(hasClickAction()).onFirst().performClick()
            // "7 more dates" is a link inside the repeat line's text.
            onNodeWithText("Every Tuesday", substring = true).performFirstLinkClick()
            onNodeWithText("Tuesday night ride").performClick()
        }
        assertEquals(
            listOf(ClubEvent.NewEvent, ClubEvent.OpenSeries("tue"), ClubEvent.OpenEvent(ClubEventSamples.tuesday.uri.value)),
            sent.filter { it is ClubEvent.NewEvent || it is ClubEvent.OpenSeries || it is ClubEvent.OpenEvent },
        )
    }

    @Test
    fun aMemberIsToldEventsAreOffAndAnOwnerMayTurnThemOn() {
        show({ ClubUi(ClubEventSamples.variants.getValue("off")) }) {
            onNodeWithText("This club hasn't turned on events").assertExists()
            onNodeWithText("Turn on events").assertDoesNotExist()
            onNodeWithText("New event").assertDoesNotExist()
        }
        val sent = mutableListOf<ClubEvent>()
        show({ ClubUi(ClubEventSamples.variants.getValue("turnOn").copy(eventSink = { sent += it })) }) {
            onNodeWithText("Turn on events").performClick()
        }
        assertTrue(ClubEvent.TurnOnEvents in sent)
    }

    @Test
    fun theDateBlockReadsAsOnePhrase() {
        show({ ClubUi(ClubEventSamples.events.getValue(SampleKind.LOADED)) }) {
            // The Tuesday ride starts at 6:30 PM on June 2 in Denver, which is June 3 in UTC.
            onNodeWithContentDescription("Tuesday, June 2").assertExists()
        }
    }

    @Test
    fun aMemberAnswersFromTheBarAndAGroupIsAskedForFirstOnAnEventWithGroups() {
        val sent = mutableListOf<ClubEventEvent>()
        show({ ClubEventUi(ClubEventSamples.event.getValue(SampleKind.LOADED).copy(eventSink = { sent += it })) }) {
            onAllNodesWithText("Maybe").filter(hasClickAction()).onFirst().performClick()
        }
        assertEquals(ClubEventEvent.Answer(RsvpAnswer.MAYBE), sent.last())

        show({ ClubEventUi(ClubEventSamples.eventVariants.getValue("chooseGroup").copy(eventSink = { sent += it })) }) {
            onAllNodesWithText("Fast").filter(hasClickAction()).onFirst().performClick()
        }
        assertEquals(ClubEventEvent.GroupChosen("fast"), sent.last())
    }

    @Test
    fun theBarIsOnlyForMembersOfAnEventStillOn() {
        show({ ClubEventUi(ClubEventSamples.eventVariants.getValue("nonMember")) }) {
            onNodeWithText("Not going").assertDoesNotExist()
            onNodeWithText("Tuesday night ride").assertExists()
        }
        show({ ClubEventUi(ClubEventSamples.eventVariants.getValue("cancelled")) }) {
            onNodeWithText("Not going").assertDoesNotExist()
            onNodeWithText("This event was cancelled").assertExists()
        }
    }

    @Test
    fun anAddressAnotherAppSetShowsUnderTheMeetingPointOrAlone() {
        show({ ClubEventUi(ClubEventSamples.eventVariants.getValue("otherAppPlace")) }) {
            onNodeWithText("Corner Canyon trailhead").assertExists()
            onNodeWithText("12300 S Rambling Rd, Draper, UT").assertExists()
        }
        show({ ClubEventUi(ClubEventSamples.eventVariants.getValue("placeOnly")) }) {
            onNodeWithText("Draper City Park pavilion").assertExists()
        }
    }

    @Test
    fun aRefusedAnswerOffersSignInAgain() {
        val sent = mutableListOf<ClubEventEvent>()
        show({ ClubEventUi(ClubEventSamples.eventVariants.getValue("refused").copy(eventSink = { sent += it })) }) {
            onNodeWithText("Sign in again").performClick()
        }
        assertEquals(ClubEventEvent.SignInAgain, sent.last())
    }

    @Test
    fun deleteAsksFirst() {
        val sent = mutableListOf<ClubEventEvent>()
        show({ ClubEventUi(ClubEventSamples.eventVariants.getValue("confirmDelete").copy(eventSink = { sent += it })) }) {
            onAllNodesWithText("Delete").filter(hasClickAction()).onFirst().performClick()
        }
        assertEquals(ClubEventEvent.Confirmed(true), sent.last())
    }

    @Test
    fun saveWaitsForATitleAndAMeetingPointAndASeriesDateAsksWhichDates() {
        show({ ClubEventEditUi(ClubEventSamples.edit.getValue("empty")) }) {
            // The bar says what's missing first (adopt-save-bar, A create form held).
            onNodeWithText("Add a title to post").assertExists()
            onAllNodesWithText("Save").filter(hasClickAction()).onFirst().assertIsNotEnabled()
        }
        val sent = mutableListOf<ClubEventEditEvent>()
        show({ ClubEventEditUi(ClubEventSamples.edit.getValue(SampleKind.LOADED).copy(eventSink = { sent += it })) }) {
            // The shared publish bar (adopt-save-bar): what it posts over its parts, then Save.
            onNodeWithText("Posts the event").assertExists()
            onAllNodesWithText("Save").filter(hasClickAction()).onFirst().assertIsEnabled().performClick()
        }
        assertEquals(ClubEventEditEvent.Save, sent.last())
        show({ ClubEventEditUi(ClubEventSamples.edit.getValue("editingScope").copy(eventSink = { sent += it })) }) {
            onNodeWithText("This and following").performClick()
        }
        assertEquals(ClubEventEditEvent.ScopeChosen(true), sent.last())
    }
}
