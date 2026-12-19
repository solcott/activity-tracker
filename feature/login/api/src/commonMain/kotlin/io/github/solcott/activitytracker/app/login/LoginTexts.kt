package io.github.solcott.activitytracker.app.login

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ErrorTexts
import io.github.solcott.activitytracker.data.auth.AuthStatus
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** Sign-in's text that follows a rule, chosen here for the shared and the native UI (dev/shared-display-text). */
object LoginTexts {
    /** The step of signing in that failed and, when the reason is one worth saying, why (ui/error-messages). */
    fun failure(status: AuthStatus.Failed): AppText =
        if (status.stage == AuthStatus.Stage.LoadPermissions) {
            // Named by its server, with no reason: it's the server's to fix, and later.
            status.host?.let { AppText.named("error_sign_in_permissions", AppText.written(it)) }
                ?: AppText.named("error_sign_in_permissions_unnamed")
        } else {
            stageFailure(status)
        }

    private fun stageFailure(status: AuthStatus.Failed): AppText =
        ErrorTexts.failure(
            AppText.named(
                when (status.stage) {
                    AuthStatus.Stage.Start -> "error_sign_in_start"
                    AuthStatus.Stage.Complete -> "error_sign_in_complete"
                    AuthStatus.Stage.FindAccount -> "error_sign_in_find_account"
                    AuthStatus.Stage.FinishSignUp -> "error_sign_up_finish"
                    AuthStatus.Stage.LoadPermissions -> "error_sign_in_complete"
                },
            ),
            status.reason,
        )

    /** The headline on one line: its two sentences side by side. */
    val headline: AppText
        get() = AppText.Named("login_headline", headlineSentences)

    /**
     * The headline as a page [compact] (a phone's width) shows it: there each sentence takes a line ("Track every sport." / "Keep your
     * data."), rather than the second wrapping after "your"; wider, [headline].
     */
    fun headline(compact: Boolean): AppText = if (compact) AppText.Named("login_headline_lines", headlineSentences) else headline

    private val headlineSentences: ImmutableList<AppText>
        get() = persistentListOf(AppText.named("login_headline_track"), AppText.named("login_headline_keep"))

    /** The web's heading while sign-in finishes, after the account's server has sent the athlete back (ui/web-shell). */
    val signingIn: AppText
        get() = AppText.named("login_signing_in")

    /** The three numbered promises, each stating only what a spec guarantees (auth/oauth-session; design decision 2). */
    val promises: ImmutableList<LoginPromise>
        get() =
            persistentListOf(
                LoginPromise(AppText.named("login_promise_own_title"), AppText.named("login_promise_own")),
                LoginPromise(
                    AppText.named("login_promise_choose_title"),
                    AppText.named("login_promise_choose"),
                    more = AppText.named("login_promise_choose_more"),
                ),
                LoginPromise(AppText.named("login_promise_leave_title"), AppText.named("login_promise_leave")),
            )

    /** [notice]'s title. */
    fun noticeTitle(notice: LoginNotice): AppText =
        AppText.named(
            when (notice) {
                is LoginNotice.Left -> "login_notice_left_title"
                LoginNotice.SignInAgain -> "notice_permissions_title"
                is LoginNotice.Expired -> "login_notice_expired_title"
                is LoginNotice.Shared -> "login_notice_shared_title_${notice.page.token}"
            },
        )

    /** [notice]'s line: an expiry says the recording still runs; leaving names the account that is unchanged (auth/leaving). */
    fun noticeLine(notice: LoginNotice): AppText =
        when (notice) {
            is LoginNotice.Left -> AppText.named("login_notice_left", AppText.written(notice.handle))
            LoginNotice.SignInAgain -> AppText.named("login_sign_in_again")
            is LoginNotice.Expired -> AppText.named(if (notice.recording) "login_notice_expired_recording" else "login_notice_expired")
            is LoginNotice.Shared ->
                // Come from the shared page itself (feed/signed-out-pages): Back returns to it.
                if (notice.reason != null && notice.page in PAGES_SHOWN_SIGNED_OUT) {
                    AppText.named("login_notice_shared_back_${notice.page.token}")
                } else {
                    AppText.named("login_notice_shared")
                }
        }

    /**
     * The page's heading on the web, in the sky (ui/web-shell): what a waiting shared link opens ("Sign in to see this activity"), else the
     * [headline].
     */
    fun heading(state: LoginState): AppText =
        when (val notice = state.notice) {
            is LoginNotice.Shared -> reasonHeading(notice) ?: AppText.named("login_heading_shared_${notice.page.token}")
            else -> headline
        }

    /**
     * What the viewer tried on the shared page, as the heading says it ("Sign in to like this activity"); opening anything else on it (a
     * photo, the map, a commenter) is "Sign in to see more". Null when no shared page asked, so the heading names the shared page.
     */
    private fun reasonHeading(notice: LoginNotice.Shared): AppText? =
        when (val reason = notice.reason) {
            SignInReason.Like ->
                AppText.named(if (notice.page == SharedPage.Post) "login_heading_like_post" else "login_heading_like_activity")
            SignInReason.Comment -> AppText.named("login_heading_comment")
            SignInReason.Repost -> AppText.named("login_heading_repost")
            is SignInReason.MoreFrom -> AppText.named("login_heading_more_from", AppText.written(reason.author))
            SignInReason.Open -> AppText.named("login_heading_open")
            null -> null
        }

    /** The line under the web's heading, saying what the app is; none while the heading names a shared page. */
    fun lede(state: LoginState): AppText? = if (state.notice is LoginNotice.Shared) null else AppText.named("login_lede")

    /** The filled button's label: Sign in again under an expiry or a chosen Sign in again, else Sign in. */
    fun signIn(state: LoginState): AppText =
        AppText.named(
            when (state.notice) {
                is LoginNotice.Expired,
                LoginNotice.SignInAgain -> "action_sign_in_again"
                else -> "login_sign_in"
            },
        )

    val newToAtproto: AppText
        get() = AppText.named("login_new_to_atproto")

    val createAccount: AppText
        get() = AppText.named("login_create_account")
}

/** The pages a link shows signed out (feed/signed-out-pages), whose notice says Back returns to them. */
private val PAGES_SHOWN_SIGNED_OUT = setOf(SharedPage.Activity, SharedPage.Post)

/** The kind's part of a string's name: `login_notice_shared_title_activity`. */
private val SharedPage.token: String
    get() = name.lowercase()

/** One numbered promise on the login screen: its [title], its [line], and [more] behind More where one line can't say it all. */
@Immutable data class LoginPromise(val title: AppText, val line: AppText, val more: AppText? = null)

/** The card a shared page shows someone who isn't signed in (feed/signed-out-pages), and the line under its title. */
object SignedOutTexts {
    /** "See more from alice". */
    fun title(viewer: SignedOutViewer): AppText = AppText.named("signed_out_card_title", AppText.written(viewer.authorName))

    val line: AppText
        get() = AppText.named("signed_out_card_line")

    val signIn: AppText
        get() = AppText.named("login_sign_in")

    val createAccount: AppText
        get() = AppText.named("login_create_account")
}
