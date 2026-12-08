package io.github.solcott.activitytracker.app.invites

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.ui.ActivityFormTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBarTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Accepting an invite and adding people (feed/activity-invites). */
@OptIn(ExperimentalTestApi::class)
class InvitesUiTest {
    private fun show(content: @androidx.compose.runtime.Composable () -> Unit, checks: ComposeUiTest.() -> Unit) = runComposeUiTest {
        setContent { AppPreview { content() } }
        checks()
    }

    @Test
    fun joiningShowsTheInviterTheNarrowedFormAndExplainsUnderMore() =
        show({ AcceptInviteUi(AcceptInviteSamples.overlapping) }) {
            onNodeWithText("Added you to this activity").assertExists()
            onNodeWithText("Joining adds your own copy", substring = true).assertExists()
            onNodeWithText("none of their heart rate", substring = true).assertDoesNotExist()
            onNodeWithText("More").performClick()
            onNodeWithText("none of their heart rate", substring = true).assertExists()
            onNodeWithText("You may already have this activity", substring = true).assertExists()
            onNodeWithText("Gravel loop").assertExists()
            onNodeWithTag(ActivityFormTags.TITLE).assertExists()
            onNodeWithTag(ActivityFormTags.VISIBILITY).assertExists()
            onNodeWithTag(ActivityFormTags.PHOTOS).assertDoesNotExist()
            onNodeWithTag(ActivityFormTags.SPORT).assertDoesNotExist()
            onNodeWithTag(ActivityFormTags.GEAR).assertDoesNotExist()
            onNodeWithText("Join").assertExists()
            onNodeWithText("Decline").assertExists()
        }

    @Test
    fun joinIsTheBarsActionSayingWhatItAddsAndDeclineSitsByTheInviter() {
        var sent: AcceptInviteEvent? = null
        show({ AcceptInviteUi(AcceptInviteSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { sent = it })) }) {
            onNodeWithTag(AppSaveBarTags.BAR, useUnmergedTree = true).assert(hasAnyDescendant(hasText("Adds your copy")))
            onNodeWithText("Gravel loop · Public").assertExists()
            onNode(hasText("Join") and hasAnyAncestor(hasTestTag(AppSaveBarTags.BAR))).performSemanticsAction(SemanticsActions.OnClick)
            assertEquals(AcceptInviteEvent.Accept, sent)
            onNode(hasText("Decline") and hasAnyAncestor(hasTestTag(AppSaveBarTags.BAR))).assertDoesNotExist()
            onNodeWithText("Decline").performSemanticsAction(SemanticsActions.OnClick)
            assertEquals(AcceptInviteEvent.Decline, sent)
        }
    }

    @Test
    fun withoutDeclineTheInviterRowHasNoAction() =
        show({ AcceptInviteUi(AcceptInviteSamples.signInAgain) }) {
            onNodeWithText("Decline").assertDoesNotExist()
            onNodeWithText("Join").assertExists()
        }

    @Test
    fun aGoneInviteSaysSo() =
        show({ AcceptInviteUi(AcceptInviteSamples.all.getValue(SampleKind.EMPTY)) }) {
            onNodeWithText("no longer available", substring = true).assertExists()
        }

    @Test
    fun addingPeopleShowsTheNoticeWhoJoinedAndFollowersToAdd() {
        val events = mutableListOf<AddPeopleEvent>()
        val state = AddPeopleSamples.all.getValue(SampleKind.LOADED).copy(eventSink = { events += it })
        show({ AddPeopleUi(state) }) {
            onNodeWithText("can see this activity's start time, route and speed", substring = true).assertExists()
            onNodeWithText("Joined").assertExists()
            onNodeWithText("Remove").assertExists()
            onNodeWithText("Add").performClick()
        }
        assertEquals(AddPeopleEvent.Add(state.content.data.followers[0].did), events.last())
    }

    @Test
    fun typingSearchesTheFollowers() {
        val state = AddPeopleSamples.all.getValue(SampleKind.LOADED)
        show({ AddPeopleUi(state) }) {
            onNodeWithText("Search your followers").performTextInput("car")
            waitForIdle()
        }
        assertEquals("car", state.query.text.toString())
    }

    @Test
    fun aSearchShowsOnlyWhoItFinds() =
        show({ AddPeopleUi(AddPeopleSamples.variants.getValue("search")) }) {
            onNodeWithText("On this activity").assertExists()
            onNodeWithText("Dave", substring = true).assertDoesNotExist()
        }

    @Test
    fun aSearchThatFindsNoOneOffersToClearIt() {
        val state = AddPeopleSamples.variants.getValue("noMatch")
        show({ AddPeopleUi(state) }) {
            onNodeWithText("No followers match “zed”").assertExists()
            onNodeWithText("Clear search").performClick()
            waitForIdle()
        }
        assertEquals("", state.query.text.toString())
    }

    @Test
    fun anOldSessionCantAddAndIsAskedToSignInAgain() =
        show({ AddPeopleUi(AddPeopleSamples.all.getValue(SampleKind.LOADED).copy(canInvite = false)) }) {
            onNodeWithText("Add").assertIsNotEnabled()
            // The error says why, and the button below it signs out.
            onNodeWithText("Sign in again").assertExists()
        }
}
