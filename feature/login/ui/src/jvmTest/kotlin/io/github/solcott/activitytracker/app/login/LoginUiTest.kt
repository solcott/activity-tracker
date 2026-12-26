package io.github.solcott.activitytracker.app.login

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.preview.AppPreview
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
    fun desktopsWiderWindowKeepsTheHeadlineOnOneLine() = runComposeUiTest {
        setContent {
            AppPreview(platform = UiPlatform.Desktop, width = WindowWidth.Medium) { LoginUi(LoginSamples.all.getValue("loaded")) }
        }
        onNodeWithText("Track every sport. Keep your data.").assertExists()
    }

    @Test
    fun inAndroidsSkyTheHeadlineTakesTwoLinesAtAnyWidth() = runComposeUiTest {
        setContent { AppPreview(width = WindowWidth.Medium) { LoginUi(LoginSamples.all.getValue("loaded")) } }
        onNodeWithText("Track every sport.\nKeep your data.").assertExists()
    }

    @Test
    fun inAndroidsSkyAShortWindowGivesTheHeadlinesRoomToTheNotice() = runComposeUiTest {
        setContent {
            AppPreview(width = WindowWidth.Compact) {
                Box(Modifier.size(400.dp, 500.dp)) { LoginUi(LoginSamples.all.getValue("expiredFailed")) }
            }
        }
        onNodeWithText("Track every sport.\nKeep your data.").assertDoesNotExist()
        onNodeWithText("Your recording is still running", substring = true).assertIsDisplayed()
    }

    @Test
    fun inAndroidsSkyTheShortestWindowWithTheHeadlineShowsANoticeWhole() = runComposeUiTest {
        setContent {
            AppPreview(width = WindowWidth.Compact) {
                Box(Modifier.size(400.dp, 640.dp)) { LoginUi(LoginSamples.all.getValue("expiredFailed")) }
            }
        }
        onNodeWithText("Track every sport.\nKeep your data.").assertIsDisplayed()
        val notice = onNodeWithText("Your recording is still running", substring = true).getBoundsInRoot()
        val field = onNode(hasSetTextAction()).getBoundsInRoot()
        assertTrue(notice.bottom + 16.dp <= field.top, "notice ends at ${notice.bottom}, field starts at ${field.top}")
        assertTrue(notice.bottom - notice.top > 30.dp, "cut to ${notice.bottom - notice.top}")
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

    @Test
    fun aPhoneShowsThisDevicesAccountsInThePromisesPlace() = runComposeUiTest {
        setContent { AppPreview { LoginUi(LoginSamples.all.getValue("suggestionsDevice")) } }
        onNodeWithText("On this device").assertExists()
        onNodeWithText("Alice Rivera").assertExists()
        onNodeWithText("bob.test").assertExists()
        onNodeWithContentDescription("Forget alice.test on this device").assertExists()
        onNodeWithText("Leave any time").assertDoesNotExist()
    }

    @Test
    fun tappingASuggestionPicksItAndTheCrossForgetsIt() = runComposeUiTest {
        val sent = mutableListOf<HandleSuggestionsEvent>()
        val state = LoginSamples.all.getValue("suggestionsDevice")
        setContent { AppPreview { LoginUi(state.copy(suggestions = state.suggestions.copy(eventSink = { sent += it }))) } }
        onNodeWithText("Alice Rivera").performClick()
        onNodeWithContentDescription("Forget bob.test on this device").performClick()
        assertEquals(
            listOf(HandleSuggestionsEvent.Pick("alice.test"), HandleSuggestionsEvent.Forget("did:plc:bob")),
            sent.filterNot { it is HandleSuggestionsEvent.Focus },
        )
    }

    @Test
    fun anAppViewMatchHasNoCrossAndTheOfferFollows() = runComposeUiTest {
        setContent { AppPreview { LoginUi(LoginSamples.all.getValue("suggestionsTyped")) } }
        onNodeWithText("On Activity Tracker").assertExists()
        onNodeWithText("Alan Park").assertExists()
        onNodeWithContentDescription("Forget alan.test on this device").assertDoesNotExist()
        onNodeWithText("Can't find your account? Search all Bluesky accounts").assertExists()
    }

    @Test
    fun theOfferExplainsWhatIsSentBeforeSearching() = runComposeUiTest {
        setContent { AppPreview { LoginUi(LoginSamples.all.getValue("suggestionsExplaining")) } }
        onNodeWithText("sent to Bluesky's public search", substring = true).assertExists()
        onNodeWithText("Search Bluesky").assertExists()
        onNodeWithText("Not now").assertExists()
    }

    @Test
    fun blueskyMatchesAreMarkedAndTheSearchCanBeTurnedOff() = runComposeUiTest {
        setContent { AppPreview { LoginUi(LoginSamples.all.getValue("suggestionsBluesky")) } }
        onNodeWithText("On Bluesky · not using Activity Tracker yet").assertExists()
        onNodeWithText("Searching Bluesky too").assertExists()
        onNodeWithText("Turn off").assertExists()
    }

    @Test
    fun eachStatusSaysSoInOneLine() {
        for ((sample, line) in
            listOf(
                "suggestionsLoading" to "Looking for accounts…",
                "suggestionsUnavailable" to "Suggestions aren't available right now",
                "suggestionsNone" to "No accounts match",
            )) {
            runComposeUiTest {
                setContent { AppPreview { LoginUi(LoginSamples.all.getValue(sample)) } }
                onNodeWithText(line).assertExists()
            }
        }
    }

    @Test
    fun aHandleWithNoAccountSaysSoUnderTheField() = runComposeUiTest {
        setContent { AppPreview { LoginUi(LoginSamples.all.getValue("handleMissing")) } }
        onNodeWithText("No account found for that handle").assertExists()
    }

    @Test
    fun onDesktopTheSuggestionsOpenInAMenuUnderTheField() = runComposeUiTest {
        setContent { AppPreview(platform = UiPlatform.Desktop) { LoginUi(LoginSamples.all.getValue("suggestionsTyped")) } }
        onNodeWithText("Alan Park").assertExists()
        onNodeWithText("On Activity Tracker").assertExists()
    }

    @Test
    fun suggestionsDoNotMoveTheFieldOrSignIn() {
        fun tops(sample: String): Pair<Float, Float> {
            var tops = 0f to 0f
            runComposeUiTest {
                setContent { AppPreview { LoginUi(LoginSamples.all.getValue(sample)) } }
                tops =
                    onNodeWithText("Handle (e.g. you.bsky.social)").getBoundsInRoot().top.value to
                        onNodeWithText("Sign in").getBoundsInRoot().top.value
            }
            return tops
        }
        val plain = tops("loaded")
        assertEquals(plain, tops("suggestionsDevice"))
        assertEquals(plain, tops("suggestionsTyped"))
        assertEquals(plain, tops("suggestionsExplaining"))
    }

    @Test
    fun onDesktopTheArrowKeysAndEnterPickARow() = runComposeUiTest {
        val sent = mutableListOf<HandleSuggestionsEvent>()
        val state = LoginSamples.all.getValue("suggestionsTyped")
        setContent {
            AppPreview(platform = UiPlatform.Desktop) {
                LoginUi(state.copy(suggestions = state.suggestions.copy(eventSink = { sent += it })))
            }
        }
        val field = onNode(hasSetTextAction())
        field.performClick()
        field.performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
        }
        assertEquals(listOf(HandleSuggestionsEvent.Pick("alan.test")), sent.filterIsInstance<HandleSuggestionsEvent.Pick>())
    }

    @Test
    fun onDesktopEscapeClosesTheMenu() = runComposeUiTest {
        setContent { AppPreview(platform = UiPlatform.Desktop) { LoginUi(LoginSamples.all.getValue("suggestionsTyped")) } }
        val field = onNode(hasSetTextAction())
        field.performClick()
        field.performKeyInput { pressKey(Key.Escape) }
        onNodeWithText("Alan Park").assertDoesNotExist()
    }
}
