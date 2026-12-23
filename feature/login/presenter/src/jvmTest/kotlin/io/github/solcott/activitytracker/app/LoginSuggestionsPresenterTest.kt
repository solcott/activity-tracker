package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.app.login.BlueskyOffer
import io.github.solcott.activitytracker.app.login.HandleSuggestionsEvent
import io.github.solcott.activitytracker.app.login.LoginEvent
import io.github.solcott.activitytracker.app.login.LoginState
import io.github.solcott.activitytracker.app.login.SuggestionStatus
import io.github.solcott.activitytracker.data.auth.AuthStatus
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** Sign-in's handle suggestions, the Bluesky offer and the check on a pause (auth/handle-typeahead). */
class LoginSuggestionsPresenterTest : LoginPresenterTestBase() {
    private suspend fun rememberAliceAndBob() {
        known.remember(Did(BOB), Handle("bob.test"))
        known.remember(Did(ALICE), Handle("alice.test"))
        known.refresh(Did(ALICE), Handle("alice.test"), "Alice Rivera", null)
    }

    private fun LoginState.focus() = suggestions.eventSink(HandleSuggestionsEvent.Focus(true))

    private fun LoginState.type(text: String) = handle.setTextAndPlaceCursorAtEnd(text)

    @Test
    fun theEmptyFieldFocusedListsThisDevicesAccountsNewestFirst() = runTest {
        rememberAliceAndBob()
        presenter().test {
            val first = awaitUntil { it.suggestions.device.size == 2 }
            assertFalse(first.suggestions.shown, "nothing shows until the field is focused")
            first.focus()
            val shown = awaitUntil { it.suggestions.shown }
            assertEquals(listOf(ALICE, BOB), shown.suggestions.device.map { it.did })
            assertEquals("Alice Rivera", shown.suggestions.device.first().title)
            assertEquals(BlueskyOffer.None, shown.suggestions.offer)
            assertTrue(appViewQueries.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun oneCharacterAsksNoOne() = runTest {
        rememberAliceAndBob()
        presenter().test {
            val state = awaitItem()
            state.focus()
            state.type("a")
            // This device's accounts are read from Room, so wait for them rather than the first state with "a" in it.
            val typed = awaitUntil { it.handle.text.toString() == "a" && it.suggestions.device.isNotEmpty() }
            assertEquals(listOf(ALICE), typed.suggestions.device.map { it.did }, "this device's matches show from the first character")
            testScheduler.advanceTimeBy(2.seconds)
            testScheduler.runCurrent()
            assertTrue(appViewQueries.isEmpty())
            assertEquals(BlueskyOffer.None, expectMostRecentItem().suggestions.offer)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun twoCharactersMergeThisDeviceThenTheAppViewWithEachAccountOnce() = runTest {
        rememberAliceAndBob()
        appViewActors["al"] = listOf(suggestion(ALICE, "alice.test"), suggestion(ALAN, "alan.test"))
        presenter().test {
            val state = awaitItem()
            state.focus()
            state.type("al")
            // This device's accounts come from Room and the others from the AppView, in either order.
            val merged = awaitUntil { it.suggestions.device.isNotEmpty() && it.suggestions.appView.isNotEmpty() }
            assertEquals(listOf(ALICE), merged.suggestions.device.map { it.did })
            assertEquals(listOf(ALAN), merged.suggestions.appView.map { it.did })
            assertEquals(BlueskyOffer.Offer, merged.suggestions.offer)
            assertEquals(listOf("al"), appViewQueries)
            assertTrue(blueskyQueries.isEmpty(), "nothing goes to Bluesky until the athlete turns it on")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun searchBlueskyTurnsItOnForThisDeviceAndTurnOffStopsIt() = runTest {
        presenter().test {
            val state = awaitItem()
            state.focus()
            state.type("ca")
            awaitUntil { it.suggestions.offer == BlueskyOffer.Offer }.suggestions.eventSink(HandleSuggestionsEvent.OfferBluesky)
            val explaining = awaitUntil { it.suggestions.offer == BlueskyOffer.Explaining }
            assertTrue(blueskyQueries.isEmpty())
            explaining.suggestions.eventSink(HandleSuggestionsEvent.SearchBluesky)
            val on = awaitUntil { it.suggestions.offer == BlueskyOffer.On && it.suggestions.bluesky.isNotEmpty() }
            assertEquals(listOf(CAROL), on.suggestions.bluesky.map { it.did })
            assertEquals(listOf("ca"), blueskyQueries)
            assertTrue(bluesky.isEnabled())
            on.suggestions.eventSink(HandleSuggestionsEvent.TurnOffBluesky)
            val off = awaitUntil { it.suggestions.offer == BlueskyOffer.Offer }
            assertTrue(off.suggestions.bluesky.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
        assertFalse(bluesky.isEnabled())
    }

    @Test
    fun notNowClosesTheExplanation() = runTest {
        presenter().test {
            val state = awaitItem()
            state.focus()
            state.type("ca")
            awaitUntil { it.suggestions.offer == BlueskyOffer.Offer }.suggestions.eventSink(HandleSuggestionsEvent.OfferBluesky)
            awaitUntil { it.suggestions.offer == BlueskyOffer.Explaining }.suggestions.eventSink(HandleSuggestionsEvent.NotNow)
            awaitUntil { it.suggestions.offer == BlueskyOffer.Offer }
            assertFalse(bluesky.isEnabled())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun noMatchesStillOffersBluesky() = runTest {
        presenter().test {
            val state = awaitItem()
            state.focus()
            state.type("zz")
            val none = awaitUntil { it.suggestions.status == SuggestionStatus.NoMatches }
            assertTrue(none.suggestions.shown)
            assertEquals(BlueskyOffer.Offer, none.suggestions.offer)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSlowAnswerShowsLoadingAfterAMoment() = runTest {
        val gate = CompletableDeferred<Unit>()
        appViewGate = gate
        appViewActors["al"] = listOf(suggestion(ALAN, "alan.test"))
        presenter().test {
            val state = awaitItem()
            state.focus()
            state.type("al")
            awaitUntil { it.suggestions.status == SuggestionStatus.Loading }
            gate.complete(Unit)
            val answered = awaitUntil { it.suggestions.appView.isNotEmpty() }
            assertEquals(SuggestionStatus.Idle, answered.suggestions.status)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedAnswerSaysSoAndKeepsTheRowsItHad() = runTest {
        appViewActors["al"] = listOf(suggestion(ALAN, "alan.test"))
        presenter().test {
            val state = awaitItem()
            state.focus()
            state.type("al")
            awaitUntil { it.suggestions.appView.isNotEmpty() }
            appViewFails = true
            state.type("ala")
            val failed = awaitUntil { it.suggestions.status == SuggestionStatus.Unavailable }
            assertEquals(listOf(ALAN), failed.suggestions.appView.map { it.did })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNoticesHandleShowsNoSuggestionsUntilItsEdited() = runTest {
        val presenter = presenter()
        known.remember(Did(ALICE), Handle("alice.test"))
        aliceExpired()
        presenter.test {
            val state = awaitUntil { it.handle.text.toString() == "alice.test" && it.suggestions.device.isNotEmpty() }
            state.focus()
            testScheduler.advanceTimeBy(2.seconds)
            testScheduler.runCurrent()
            assertFalse(expectMostRecentItem().suggestions.shown)
            assertTrue(checkedHandles.isEmpty(), "a notice's handle isn't checked")
            state.type("alice.tes")
            awaitUntil { it.suggestions.shown }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aPickFillsTheFieldAndSignsIn() = runTest {
        rememberAliceAndBob()
        presenter().test {
            val state = awaitUntil { it.suggestions.device.size == 2 }
            state.focus()
            awaitUntil { it.suggestions.shown }.suggestions.eventSink(HandleSuggestionsEvent.Pick("alice.test"))
            val signingIn = awaitUntil { it.status !is AuthStatus.Idle }
            assertEquals("alice.test", signingIn.handle.text.toString())
            assertFalse(signingIn.suggestions.shown)
            // The sign-in fails on another thread, so the first state after Idle may already be the failed one.
            if (signingIn.status !is AuthStatus.Failed) awaitUntil { it.status is AuthStatus.Failed }
            assertEquals(listOf<String?>("alice.test"), resolvedHandles)
            testScheduler.advanceTimeBy(2.seconds)
            testScheduler.runCurrent()
            assertTrue(checkedHandles.isEmpty(), "a picked handle isn't checked")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun forgettingAnAccountTakesItOffTheList() = runTest {
        rememberAliceAndBob()
        presenter().test {
            val state = awaitUntil { it.suggestions.device.size == 2 }
            state.suggestions.eventSink(HandleSuggestionsEvent.Forget(BOB))
            assertEquals(listOf(ALICE), awaitUntil { it.suggestions.device.size == 1 }.suggestions.device.map { it.did })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aHandleWithNoAccountSaysSoOnAPauseUntilEdited() = runTest {
        missingHandles += "nobody.test"
        missingHandles += "nobody.testx"
        presenter().test {
            val state = awaitItem()
            state.type("nobody.test")
            val missing = awaitUntil { it.handleMissing }
            assertTrue(missing.canSubmit, "Sign in stays enabled")
            state.type("nobody.testx")
            awaitUntil { !it.handleMissing }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aHandleWithAnAccountOrNoDotIsntMissing() = runTest {
        presenter().test {
            val state = awaitItem()
            state.type("alice")
            testScheduler.advanceTimeBy(2.seconds)
            testScheduler.runCurrent()
            assertTrue(checkedHandles.isEmpty(), "text without a dot isn't checked")
            state.type("alice.test")
            testScheduler.advanceTimeBy(2.seconds)
            testScheduler.runCurrent()
            assertFalse(expectMostRecentItem().handleMissing)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedSignInTakesPrecedenceOverTheCheck() = runTest {
        missingHandles += "nobody.test"
        presenter().test {
            val state = awaitItem()
            state.type("nobody.test")
            awaitUntil { it.handleMissing }.eventSink(LoginEvent.Submit)
            val failed = awaitUntil { it.status is AuthStatus.Failed }
            assertFalse(failed.handleMissing)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
