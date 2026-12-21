package io.github.solcott.activitytracker.app.profile

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.ui.SIGN_IN_CARD_TAG
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

/**
 * A profile shared with someone who isn't signed in (profile/signed-out-profile): Share (Copy link on desktop), Follow and the card, no
 * More menu.
 */
@OptIn(ExperimentalTestApi::class)
class SignedOutProfileUiTest {
    @Test
    fun theCardAsksForMoreAndFollowAsksToFollow() = runComposeUiTest {
        val events = mutableListOf<ProfileEvent>()
        val state = ProfileSamples.signedOut.copy(eventSink = { events += it })
        val name = state.signedOut!!.authorName
        setContent { AppPreview { SharedProfileUi(state) } }
        onNodeWithContentDescription("More for this athlete").assertDoesNotExist()
        onNodeWithContentDescription("Copy link").assertExists()
        onNodeWithText("Follow").performScrollTo().performClick()
        onNodeWithTag(SIGN_IN_CARD_TAG).performScrollTo()
        onNodeWithText("See more from $name").assertExists()
        onNodeWithText("Sign in").performClick()
        assertEquals(listOf(ProfileEvent.ToggleFollow, ProfileEvent.AskSignIn(SignInReason.MoreFrom(name))), events)
    }

    @Test
    fun noPublicActivitiesShowsTheStrangersEmptyState() = runComposeUiTest {
        setContent { AppPreview { SharedProfileUi(ProfileSamples.signedOut.copy(activities = ContentStates.loaded(persistentListOf()))) } }
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("No activities yet."))
        onNodeWithText("No activities yet.").assertExists()
        onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasTestTag(SIGN_IN_CARD_TAG))
        onNodeWithTag(SIGN_IN_CARD_TAG).assertExists()
    }

    @Test
    fun aSignedInProfileHasShareAndTheMenuButNoCard() = runComposeUiTest {
        setContent { AppPreview { ProfileUi(ProfileSamples.loaded.copy(shareLink = "https://activitytracker.app/profile/alice.test")) } }
        onNodeWithContentDescription("Copy link").assertExists()
        onNodeWithContentDescription("More for this athlete").assertExists()
        onNodeWithTag(SIGN_IN_CARD_TAG).assertDoesNotExist()
    }
}
