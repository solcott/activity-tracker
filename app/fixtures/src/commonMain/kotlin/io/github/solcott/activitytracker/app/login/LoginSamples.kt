package io.github.solcott.activitytracker.app.login

import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.data.auth.AuthCoordinator.Status
import io.github.solcott.activitytracker.data.auth.HostCheck
import io.github.solcott.activitytracker.data.auth.PrivateData
import io.github.solcott.activitytracker.data.auth.SignUpHost
import io.github.solcott.activitytracker.data.auth.SignUpMethod
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.DataError
import kotlinx.collections.immutable.persistentListOf

object LoginSamples {
    private fun state(
        status: Status,
        handle: String = "alice.test",
        expired: Expiry? = null,
        signingInAgain: Boolean = false,
        leftHandle: String? = null,
    ) = LoginState(textFieldStateOf(handle), status, expired, signingInAgain, leftHandle, eventSink = {})

    val all: Map<String, LoginState>
        get() =
            mapOf(
                SampleKind.LOADED to state(Status.Idle, handle = ""),
                "starting" to state(Status.Starting),
                "failed" to state(Status.Failed(Status.Stage.Start, DataError.Network)),
                "expired" to state(Status.Idle, expired = Expiry(recording = false)),
                "expiredRecording" to state(Status.Idle, expired = Expiry(recording = true)),
                "signInAgain" to state(Status.Idle, signingInAgain = true),
                "left" to state(Status.Idle, handle = "", leftHandle = "alice.test"),
                "waiting" to state(Status.WaitingForBrowser),
                "expiredFailed" to state(Status.Failed(Status.Stage.Start, DataError.Network), expired = Expiry(recording = true)),
                "signUpFailed" to state(Status.Failed(Status.Stage.FinishSignUp), handle = ""),
            )
}

/** The Create an account page's states (auth/create-account): its hosts as their checks find them, and Another host. */
object CreateAccountSamples {
    private val bluesky = SignUpHost("Bluesky", "https://bsky.social", "https://bsky.app")
    private val typedHost = SignUpHost("pds.example.com", "https://pds.example.com", "https://pds.example.com")

    private fun state(
        check: HostCheck?,
        typed: HostRow? = null,
        address: String = "",
        refused: Boolean = false,
        status: Status = Status.Idle,
    ) =
        CreateAccountState(
            persistentListOf(HostRow(bluesky, check)),
            textFieldStateOf(address),
            typed,
            refused,
            status,
            eventSink = {},
        )

    val all: Map<String, CreateAccountState>
        get() =
            mapOf(
                "checking" to state(check = null),
                SampleKind.LOADED to state(HostCheck(PrivateData.PublicOnly, SignUpMethod.InBrowser)),
                "unreachable" to state(HostCheck(PrivateData.Unchecked, SignUpMethod.Unchecked)),
                "anotherHost" to
                    state(
                        HostCheck(PrivateData.PublicOnly, SignUpMethod.InBrowser),
                        typed = HostRow(typedHost, HostCheck(PrivateData.Kept, SignUpMethod.HostPage)),
                        address = "pds.example.com",
                    ),
                "refused" to state(HostCheck(PrivateData.PublicOnly, SignUpMethod.InBrowser), address = "hello", refused = true),
                "pageOpened" to
                    state(
                        HostCheck(PrivateData.PublicOnly, SignUpMethod.InBrowser),
                        typed = HostRow(typedHost, HostCheck(PrivateData.Kept, SignUpMethod.HostPage)),
                        address = "pds.example.com",
                        status = Status.SignUpPageOpened,
                    ),
            )
}
