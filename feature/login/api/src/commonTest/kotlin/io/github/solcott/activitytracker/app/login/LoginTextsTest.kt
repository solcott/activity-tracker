package io.github.solcott.activitytracker.app.login

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.auth.AuthStatus
import io.github.solcott.activitytracker.lexicon.Handle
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
    fun aServerThatCantLoadThePermissionsIsNamedWithNoReason() {
        // auth/permission-sets: the server's to fix, so no reason follows even when one was classified.
        assertEquals(
            AppText.named("error_sign_in_permissions", AppText.written("pds.example")),
            LoginTexts.failure(AuthStatus.Failed(AuthStatus.Stage.LoadPermissions, DataError.Network, host = "pds.example")),
        )
        assertEquals(
            AppText.named("error_sign_in_permissions_unnamed"),
            LoginTexts.failure(AuthStatus.Failed(AuthStatus.Stage.LoadPermissions)),
        )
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

    @Test
    fun aSharedPagesReasonHeadsTheFrontPageAndBackReturnsToIt() {
        fun heading(page: SharedPage, reason: SignInReason) =
            LoginTexts.heading(LoginState(textFieldStateOf(), AuthStatus.Idle, shared = page, reason = reason, eventSink = {}))
        assertEquals(AppText.named("login_heading_like_activity"), heading(SharedPage.Activity, SignInReason.Like))
        assertEquals(AppText.named("login_heading_like_post"), heading(SharedPage.Post, SignInReason.Like))
        assertEquals(AppText.named("login_heading_comment"), heading(SharedPage.Activity, SignInReason.Comment))
        assertEquals(AppText.named("login_heading_repost"), heading(SharedPage.Post, SignInReason.Repost))
        assertEquals(
            AppText.named("login_heading_more_from", AppText.written("Alice Reyes")),
            heading(SharedPage.Activity, SignInReason.MoreFrom("Alice Reyes")),
        )
        // Opening anything else on the page (a photo, the map, a commenter) asks to see more, not to see the page it came from.
        assertEquals(AppText.named("login_heading_open"), heading(SharedPage.Activity, SignInReason.Open))
        assertEquals(
            AppText.named("login_heading_follow", AppText.written("Alice Rivera")),
            heading(SharedPage.Profile, SignInReason.Follow("Alice Rivera")),
        )
        assertEquals(
            AppText.named("login_heading_follow", LabelText.unknownAccount),
            heading(SharedPage.Profile, SignInReason.Follow(Handle.INVALID.value)),
        )
        assertEquals(AppText.named("login_heading_report_conditions"), heading(SharedPage.Place, SignInReason.ReportConditions))
        assertEquals(AppText.named("login_heading_leaderboard"), heading(SharedPage.Place, SignInReason.Leaderboard))
        assertEquals(
            AppText.named("login_notice_shared_back_post"),
            LoginTexts.noticeLine(LoginNotice.Shared(SharedPage.Post, SignInReason.Comment)),
        )
        // A profile, segment or trail is shown signed out too (profile/signed-out-profile, segments/signed-out-segment-pages).
        assertEquals(
            AppText.named("login_notice_shared_back_profile"),
            LoginTexts.noticeLine(LoginNotice.Shared(SharedPage.Profile, SignInReason.Follow("Alice Rivera"))),
        )
        assertEquals(
            AppText.named("login_notice_shared_back_place"),
            LoginTexts.noticeLine(LoginNotice.Shared(SharedPage.Place, SignInReason.Leaderboard)),
        )
        // A link waiting with no shared page behind it says it opens once signed in.
        assertEquals(AppText.named("login_notice_shared"), LoginTexts.noticeLine(LoginNotice.Shared(SharedPage.Post)))
    }
}
