package io.github.solcott.activitytracker.app.login

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.auth.AuthStatus
import io.github.solcott.activitytracker.data.auth.HostCheck
import io.github.solcott.activitytracker.data.auth.PrivateData
import io.github.solcott.activitytracker.data.auth.SignUpHost
import io.github.solcott.activitytracker.data.auth.SignUpMethod
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.ImmutableList

/**
 * Create an account (auth/create-account), a sheet over sign-in that the login presenter runs, since a signed-out app has no back stack:
 * the listed hosts, each with what its live check found, and Another host by address. Sign up goes through [AuthCoordinator.signUp][
 * io.github.solcott.activitytracker.data.auth.AuthCoordinator.signUp], whose [status] this shares with sign-in.
 */
@Immutable
data class CreateAccountState(
    val hosts: ImmutableList<HostRow>,
    val address: TextFieldState,
    /** The typed host once Check found it a host's address, with its check (null while checking). */
    val typed: HostRow?,
    /** The typed text isn't a host's address; nothing was opened. */
    val addressRefused: Boolean,
    val status: AuthStatus,
    val eventSink: (CreateAccountEvent) -> Unit,
) {
    /** Sign up is running or waiting for the browser, so no other may start. */
    val busy: Boolean
        get() = status is AuthStatus.Starting || status is AuthStatus.Completing || status is AuthStatus.WaitingForBrowser
}

/** One host on the page: [check] is null while it's being checked. Sign up is offered whatever it found. */
@Immutable data class HostRow(val host: SignUpHost, val check: HostCheck?)

sealed interface CreateAccountEvent {
    data class SignUp(val host: SignUpHost) : CreateAccountEvent

    /** Checks the typed address as a listed host is checked. */
    data object CheckAddress : CreateAccountEvent

    data object Close : CreateAccountEvent
}

/** What the Create an account page says, for the shared and the native UIs (dev/shared-display-text). */
object CreateAccountTexts {
    val title: AppText
        get() = AppText.named("create_account_title")

    /** That the account is made at the host, not by the app, and works with other ATProto apps. */
    val intro: AppText
        get() = AppText.named("create_account_intro")

    val hostsHeading: AppText
        get() = AppText.named("create_account_hosts")

    val anotherHost: AppText
        get() = AppText.named("create_account_another_host")

    val addressLabel: AppText
        get() = AppText.named("create_account_address")

    val check: AppText
        get() = AppText.named("create_account_check")

    val addressRefused: AppText
        get() = AppText.named("create_account_address_refused")

    val signUp: AppText
        get() = AppText.named("create_account_sign_up")

    /** What [row]'s check found about private data: checking, keeps private data, public only, or couldn't be checked. */
    fun privateData(row: HostRow): AppText =
        AppText.named(
            when (row.check?.privateData) {
                null -> "create_account_checking"
                PrivateData.Kept -> "create_account_private_kept"
                PrivateData.PublicOnly -> "create_account_public_only"
                PrivateData.Unchecked -> "create_account_unchecked"
            },
        )

    /** How signing up at [row] works, once known. */
    fun method(row: HostRow): AppText? =
        when (row.check?.signUp) {
            SignUpMethod.InBrowser -> AppText.named("create_account_in_browser")
            SignUpMethod.HostPage -> AppText.named("create_account_host_page")
            SignUpMethod.Unchecked,
            null -> null
        }

    /** A line for [status] on this page: waiting, the host's page opened, or a failure (ui/error-messages); null for none. */
    fun status(status: AuthStatus): AppText? =
        when (status) {
            AuthStatus.WaitingForBrowser -> AppText.named("login_waiting_for_browser")
            AuthStatus.SignUpPageOpened -> AppText.named("create_account_page_opened")
            is AuthStatus.Failed -> LoginTexts.failure(status)
            else -> null
        }
}
