package io.github.solcott.activitytracker.app.post

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.ui.SIGN_IN_CARD_TAG
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** A post's page shared with someone who isn't signed in (feed/signed-out-pages): titled by its author, with the card that asks. */
@OptIn(ExperimentalTestApi::class)
class SignedOutPostPageUiTest {
    @Test
    fun theAuthorTitlesThePageAndTheCardAsksForMore() = runComposeUiTest {
        val events = mutableListOf<PostPageEvent>()
        val state = PostPageSamples.signedOut.copy(eventSink = { events += it })
        val author = state.content.data!!.signedOut!!.authorName
        setContent { AppPreview { PostPageUi(state) } }
        onNodeWithText(author).assertExists()
        onNodeWithTag(SIGN_IN_CARD_TAG).performScrollTo()
        onNodeWithText("See more from $author").assertExists()
        onNodeWithText("Sign in").performClick()
        assertEquals(listOf<PostPageEvent>(PostPageEvent.AskSignIn(SignInReason.MoreFrom(author))), events)
    }
}
