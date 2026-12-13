package io.github.solcott.activitytracker.app.login

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.auth.AuthStatus
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.DataError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What sign-in says when it fails (auth/sign-in, ui/error-messages): the step that failed, and why only when that helps. */
class LoginTextsTest {
    @Test
    fun eachStageSaysWhatFailed() {
        assertEquals(AppText.named("error_sign_in_start"), LoginTexts.failure(AuthStatus.Failed(AuthStatus.Stage.Start)))
        assertEquals(AppText.named("error_sign_in_complete"), LoginTexts.failure(AuthStatus.Failed(AuthStatus.Stage.Complete)))
        assertEquals(AppText.named("error_sign_in_find_account"), LoginTexts.failure(AuthStatus.Failed(AuthStatus.Stage.FindAccount)))
    }

    @Test
    fun aReasonWorthSayingFollowsWhatFailed() =
        assertEquals(
            AppText.named("error_with_reason", AppText.named("error_sign_in_start"), AppText.named("error_reason_unreachable")),
            LoginTexts.failure(AuthStatus.Failed(AuthStatus.Stage.Start, DataError.Network)),
        )

    @Test
    fun aReasonThatDoesNotHelpIsLeftOut() =
        assertEquals(
            AppText.named("error_sign_in_complete"),
            LoginTexts.failure(AuthStatus.Failed(AuthStatus.Stage.Complete, DataError.Http(404))),
        )

    @Test
    fun eachSharedKindNamesItsPage() {
        for (page in SharedPage.entries) {
            val kind = page.name.lowercase()
            val state = LoginState(textFieldStateOf(), AuthStatus.Idle, shared = page, eventSink = {})
            assertEquals(AppText.named("login_notice_shared_title_$kind"), LoginTexts.noticeTitle(LoginNotice.Shared(page)))
            assertEquals(AppText.named("login_notice_shared"), LoginTexts.noticeLine(LoginNotice.Shared(page)))
            assertEquals(AppText.named("login_heading_shared_$kind"), LoginTexts.heading(state))
            assertNull(LoginTexts.lede(state))
            assertEquals(AppText.named("login_sign_in"), LoginTexts.signIn(state))
        }
    }

    @Test
    fun withNoSharedLinkTheHeadingIsTheHeadline() {
        val state = LoginState(textFieldStateOf(), AuthStatus.Idle, expired = Expiry(false), shared = SharedPage.Activity, eventSink = {})
        assertEquals(LoginTexts.headline, LoginTexts.heading(state))
        assertEquals(AppText.named("login_lede"), LoginTexts.lede(state))
    }
}
