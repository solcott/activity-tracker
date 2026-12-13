package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.login.LoginEvent
import io.github.solcott.activitytracker.app.login.LoginSamples
import io.github.solcott.activitytracker.app.login.LoginUi
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.data.auth.AuthStatus
import kotlin.test.Test
import kotlin.test.assertEquals

/** The web signed out (ui/web-shell): sign-in framed as the front page, the header's way in, and desktop's plain sign-in. */
@OptIn(ExperimentalTestApi::class)
class WebSignedOutShellTest {
    private val events = mutableListOf<LoginEvent>()

    private fun androidx.compose.ui.test.ComposeUiTest.frontPage(
        platform: UiPlatform,
        width: Dp,
        sample: String = "loaded",
        status: AuthStatus = AuthStatus.Idle,
    ) {
        val state = LoginSamples.all.getValue(sample).copy(status = status, eventSink = { events += it })
        setContent {
            AppPreview(platform = platform, width = null) {
                Box(Modifier.requiredSize(width, 720.dp)) { SignedOutFrame { LoginUi(state) } }
            }
        }
    }

    @Test
    fun aWideWindowHasTheHeaderSkyAndFooter() = runComposeUiTest {
        frontPage(UiPlatform.Web, 1024.dp)
        onNodeWithTag(WebHeaderTags.SIGN_IN).assertExists()
        onNodeWithTag(WebHeaderTags.CREATE_ACCOUNT).assertExists()
        onNodeWithText("Feed").assertDoesNotExist()
        onNodeWithText("Track every sport. Keep your data.").assertExists()
        onNodeWithText("Your activities live in your own ATProto account", substring = true).assertExists()
        onNodeWithText("Leave any time").assertExists()
        onNodeWithTag(TestTags.WEB_FOOTER).assertExists()
        onNode(hasText("Signed in as", substring = true)).assertDoesNotExist()
    }

    @Test
    fun theHeadersSignInFocusesTheField() = runComposeUiTest {
        frontPage(UiPlatform.Web, 1024.dp)
        onNodeWithTag(WebHeaderTags.SIGN_IN).performClick()
        waitForIdle()
        onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun theHeadersCreateAnAccountOpensSignInsOwn() = runComposeUiTest {
        frontPage(UiPlatform.Web, 1024.dp)
        onNodeWithTag(WebHeaderTags.CREATE_ACCOUNT).performClick()
        assertEquals(listOf<LoginEvent>(LoginEvent.CreateAccount), events)
    }

    @Test
    fun aPhoneHasTheMarkAndASignInPill() = runComposeUiTest {
        frontPage(UiPlatform.Web, 390.dp)
        onNodeWithTag(WebHeaderTags.SIGN_IN).assertExists()
        onNodeWithTag(WebHeaderTags.CREATE_ACCOUNT).assertDoesNotExist()
        // Create an account is on the page, under Sign in.
        onNodeWithText("Create an account").assertExists()
    }

    @Test
    fun aPhonesHeadlineGivesEachSentenceALine() = runComposeUiTest {
        frontPage(UiPlatform.Web, 390.dp)
        onNodeWithText("Track every sport.\nKeep your data.").assertExists()
    }

    @Test
    fun backFromTheServerItSaysItsSigningInRatherThanShowingTheFrontPage() = runComposeUiTest {
        frontPage(UiPlatform.Web, 1024.dp, status = AuthStatus.Completing)
        onNodeWithText("Signing you in…").assertExists()
        onNodeWithText("Leave any time").assertDoesNotExist()
        onNode(hasSetTextAction()).assertDoesNotExist()
        onNodeWithTag(WebHeaderTags.SIGN_IN).assertDoesNotExist()
        onNodeWithTag(WebHeaderTags.CREATE_ACCOUNT).assertDoesNotExist()
        onNodeWithTag(TestTags.WEB_FOOTER).assertExists()
    }

    @Test
    fun aSharedLinkNamesWhatsWaitingInTheSky() = runComposeUiTest {
        frontPage(UiPlatform.Web, 1024.dp, sample = "shared")
        onNodeWithText("Sign in to see this activity").assertExists()
        onNodeWithText("Someone shared an activity with you").assertExists()
    }

    @Test
    fun desktopShowsNoHeader() = runComposeUiTest {
        frontPage(UiPlatform.Desktop, 1024.dp)
        onNode(hasTestTag(WebHeaderTags.BAR)).assertDoesNotExist()
        onNodeWithTag(TestTags.WEB_FOOTER).assertDoesNotExist()
        onNodeWithText("Track every sport. Keep your data.").assertExists()
    }
}
