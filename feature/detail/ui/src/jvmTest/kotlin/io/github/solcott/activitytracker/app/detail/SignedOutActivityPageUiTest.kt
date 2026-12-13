package io.github.solcott.activitytracker.app.detail

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.ui.SIGN_IN_CARD_TAG
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** An activity's page shared with someone who isn't signed in (feed/signed-out-pages): the card that asks them to sign in. */
@OptIn(ExperimentalTestApi::class)
class SignedOutActivityPageUiTest {
    private val events = mutableListOf<ActivityDetailEvent>()
    private val page = ActivityDetailSamples.signedOutPage.copy(eventSink = { events += it })
    private val author = page.signedOut!!.authorName

    @Test
    fun onAPhoneTheCardAsksForMoreFromTheAuthorWithCreateAccountALink() = runComposeUiTest {
        setContent { AppPreview { ActivityDetailUi(ActivityDetailState(ContentStates.loaded(page), eventSink = {})) } }
        onNodeWithTag(SIGN_IN_CARD_TAG).performScrollTo()
        onNodeWithText("See more from $author").assertExists()
        onNodeWithText("Sign in").performClick()
        onNodeWithText("Create an account").performClick()
        assertEquals(
            listOf<ActivityDetailEvent>(
                ActivityDetailEvent.AskSignIn(SignInReason.MoreFrom(author)),
                ActivityDetailEvent.AskSignIn(SignInReason.MoreFrom(author), createAccount = true),
            ),
            events,
        )
    }

    @Test
    fun wideTheCardSitsInTheSidePane() = runComposeUiTest {
        setContent {
            AppPreview(width = WindowWidth.Expanded) { ActivityDetailUi(ActivityDetailState(ContentStates.loaded(page), eventSink = {})) }
        }
        onNodeWithTag(SIGN_IN_CARD_TAG).performScrollTo()
        onNodeWithText("See more from $author").assertExists()
    }

    @Test
    fun aSignedInPageHasNoCard() = runComposeUiTest {
        setContent {
            AppPreview { ActivityDetailUi(ActivityDetailState(ContentStates.loaded(ActivityDetailSamples.page), eventSink = {})) }
        }
        onNodeWithTag(SIGN_IN_CARD_TAG).assertDoesNotExist()
    }
}
