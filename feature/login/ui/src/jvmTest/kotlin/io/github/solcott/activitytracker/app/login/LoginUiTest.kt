package io.github.solcott.activitytracker.app.login

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import kotlin.test.Test
import kotlin.test.assertEquals

/** Sign-in (auth/oauth-session, auth/leaving, auth/create-account): the promises, one notice in their place, and the controls. */
@OptIn(ExperimentalTestApi::class)
class LoginUiTest {
    @Test
    fun firstOpenShowsThePromisesAndCreateAnAccount() = runComposeUiTest {
        setContent { AppPreview { LoginUi(LoginSamples.all.getValue("loaded")) } }
        onNodeWithText("Your activities live in your account").assertExists()
        onNodeWithText("You choose who sees each part").assertExists()
        onNodeWithText("Leave any time").assertExists()
        onNodeWithText("Create an account").assertExists()
    }

    @Test
    fun aPhoneGivesEachSentenceOfTheHeadlineALine() = runComposeUiTest {
        setContent { AppPreview { LoginUi(LoginSamples.all.getValue("loaded")) } }
        onNodeWithText("Track every sport.\nKeep your data.").assertExists()
    }

    @Test
    fun aWiderWindowKeepsTheHeadlineOnOneLine() = runComposeUiTest {
        setContent { AppPreview(width = WindowWidth.Medium) { LoginUi(LoginSamples.all.getValue("loaded")) } }
        onNodeWithText("Track every sport. Keep your data.").assertExists()
    }

    @Test
    fun afterLeavingItSaysTheAccountIsUnchanged() = runComposeUiTest {
        setContent { AppPreview { LoginUi(LoginSamples.all.getValue("left")) } }
        onNodeWithText("You've left Activity Tracker").assertExists()
        onNodeWithText("alice.test and its other apps are unchanged", substring = true).assertExists()
        onNodeWithText("Leave any time").assertDoesNotExist()
    }

    @Test
    fun signingInAgainSaysWhyAndNothingElse() = runComposeUiTest {
        setContent { AppPreview { LoginUi(LoginSamples.all.getValue("signInAgain")) } }
        onNodeWithText("Sign in again to give Activity Tracker", substring = true).assertExists()
        onNodeWithText("You've left Activity Tracker").assertDoesNotExist()
        onNodeWithText("Your session expired").assertDoesNotExist()
    }

    @Test
    fun aSharedLinkIsNamedInThePromisesPlace() = runComposeUiTest {
        setContent { AppPreview { LoginUi(LoginSamples.all.getValue("shared")) } }
        onNodeWithText("Someone shared an activity with you").assertExists()
        onNodeWithText("It opens once you've signed in", substring = true).assertExists()
        onNodeWithText("Leave any time").assertDoesNotExist()
    }

    @Test
    fun aFailureShowsUnderTheFieldAndTheNoticeStays() = runComposeUiTest {
        setContent { AppPreview { LoginUi(LoginSamples.all.getValue("expiredFailed")) } }
        onNodeWithText("Your recording is still running", substring = true).assertExists()
        onNodeWithText("Couldn't start sign-in", substring = true).assertExists()
    }

    @Test
    fun aNoticeDoesNotMoveTheField() {
        fun fieldTop(sample: String): Float {
            var top = 0f
            runComposeUiTest {
                setContent { AppPreview { LoginUi(LoginSamples.all.getValue(sample)) } }
                top = onNodeWithText("Handle (e.g. you.bsky.social)").getBoundsInRoot().top.value
            }
            return top
        }
        val plain = fieldTop("expired")
        assertEquals(plain, fieldTop("signInAgain"))
        assertEquals(plain, fieldTop("left"))
        assertEquals(plain, fieldTop("shared"))
    }

    @Test
    fun createAnAccountIsWithdrawnWhileWaitingForTheBrowser() = runComposeUiTest {
        setContent { AppPreview { LoginUi(LoginSamples.all.getValue("waiting")) } }
        onNodeWithText("Continue in your browser…").assertExists()
        onNodeWithText("Create an account").assertDoesNotExist()
    }

    @Test
    fun theCreateAccountPageSaysWhatEachHostKeeps() = runComposeUiTest {
        setContent { AppPreview { CreateAccountContent(CreateAccountSamples.all.getValue("anotherHost")) } }
        onNodeWithText("Public only").assertExists()
        onNodeWithText("Keeps private data").assertExists()
    }

    @Test
    fun anUnreachableHostStaysUsable() = runComposeUiTest {
        setContent { AppPreview { CreateAccountContent(CreateAccountSamples.all.getValue("unreachable")) } }
        onNodeWithText("Couldn't check this host").assertExists()
        onNodeWithText("Sign up").assertExists()
    }

    @Test
    fun aBadAddressIsRefused() = runComposeUiTest {
        setContent { AppPreview { CreateAccountContent(CreateAccountSamples.all.getValue("refused")) } }
        onNodeWithText("That isn't a host's address").assertExists()
    }
}
