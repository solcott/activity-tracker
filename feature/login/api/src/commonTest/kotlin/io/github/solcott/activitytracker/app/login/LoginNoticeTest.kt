package io.github.solcott.activitytracker.app.login

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.auth.AuthStatus
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** auth/oauth-session and auth/leaving: one notice in the promises' place, the most specific first. */
class LoginNoticeTest {
    private fun state(
        expired: Expiry? = null,
        signingInAgain: Boolean = false,
        leftHandle: String? = null,
        status: AuthStatus = AuthStatus.Idle,
        shared: SharedPage? = null,
    ) = LoginState(textFieldStateOf(), status, expired, signingInAgain, leftHandle, shared = shared, eventSink = {})

    @Test
    fun noReasonShowsThePromises() {
        assertNull(state().notice)
        assertEquals(3, LoginTexts.promises.size)
    }

    @Test
    fun leftWinsOverSignInAgainWhichWinsOverAnExpiry() {
        assertEquals(LoginNotice.Left("alice.test"), state(Expiry(false), signingInAgain = true, leftHandle = "alice.test").notice)
        assertEquals(LoginNotice.SignInAgain, state(Expiry(false), signingInAgain = true).notice)
        assertEquals(LoginNotice.Expired(recording = true), state(Expiry(recording = true)).notice)
    }

    @Test
    fun aWaitingSharedLinkComesLast() {
        assertEquals(LoginNotice.Shared(SharedPage.Club), state(shared = SharedPage.Club).notice)
        assertEquals(LoginNotice.Expired(recording = false), state(Expiry(false), shared = SharedPage.Activity).notice)
        assertEquals(LoginNotice.SignInAgain, state(signingInAgain = true, shared = SharedPage.Activity).notice)
        assertEquals(LoginNotice.Left("alice.test"), state(leftHandle = "alice.test", shared = SharedPage.Activity).notice)
    }

    @Test
    fun anExpiryDuringARecordingSaysItStillRuns() {
        assertEquals(AppText.named("login_notice_expired_recording"), LoginTexts.noticeLine(LoginNotice.Expired(recording = true)))
        assertEquals(AppText.named("login_notice_expired"), LoginTexts.noticeLine(LoginNotice.Expired(recording = false)))
    }

    @Test
    fun leavingNamesTheUnchangedAccount() {
        assertEquals(
            AppText.named("login_notice_left", AppText.written("alice.test")),
            LoginTexts.noticeLine(LoginNotice.Left("alice.test")),
        )
    }

    @Test
    fun aFailureKeepsTheNotice() {
        val failed = state(Expiry(false), status = AuthStatus.Failed(AuthStatus.Stage.Start))
        assertEquals(LoginNotice.Expired(recording = false), failed.notice)
    }

    @Test
    fun theButtonSaysSignInAgainUnderAnExpiryOrSignInAgain() {
        assertEquals(AppText.named("login_sign_in"), LoginTexts.signIn(state()))
        assertEquals(AppText.named("login_sign_in"), LoginTexts.signIn(state(leftHandle = "alice.test")))
        assertEquals(AppText.named("action_sign_in_again"), LoginTexts.signIn(state(Expiry(false))))
        assertEquals(AppText.named("action_sign_in_again"), LoginTexts.signIn(state(signingInAgain = true)))
    }

    @Test
    fun createAccountIsNotOfferedWhileSigningIn() {
        assertTrue(state().offersCreateAccount)
        assertTrue(state(status = AuthStatus.Failed(AuthStatus.Stage.Start)).offersCreateAccount)
        for (status in listOf(AuthStatus.Starting, AuthStatus.WaitingForBrowser, AuthStatus.Completing)) {
            assertFalse(state(status = status).offersCreateAccount, status.toString())
        }
    }
}
