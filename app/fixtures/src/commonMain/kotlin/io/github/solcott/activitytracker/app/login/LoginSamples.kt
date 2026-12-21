package io.github.solcott.activitytracker.app.login

import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.data.auth.AuthStatus
import io.github.solcott.activitytracker.data.auth.HostCheck
import io.github.solcott.activitytracker.data.auth.PrivateData
import io.github.solcott.activitytracker.data.auth.SignUpHost
import io.github.solcott.activitytracker.data.auth.SignUpMethod
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.DataError
import kotlinx.collections.immutable.persistentListOf

object LoginSamples {
    private fun state(
        status: AuthStatus,
        handle: String = "alice.test",
        expired: Expiry? = null,
        signingInAgain: Boolean = false,
        leftHandle: String? = null,
    ) = LoginState(textFieldStateOf(handle), status, expired, signingInAgain, leftHandle, eventSink = {})

    val all: Map<String, LoginState>
        get() =
            mapOf(
                SampleKind.LOADED to state(AuthStatus.Idle, handle = ""),
                "starting" to state(AuthStatus.Starting),
                "failed" to state(AuthStatus.Failed(AuthStatus.Stage.Start, DataError.Network)),
                "expired" to state(AuthStatus.Idle, expired = Expiry(recording = false)),
                "expiredRecording" to state(AuthStatus.Idle, expired = Expiry(recording = true)),
                "signInAgain" to state(AuthStatus.Idle, signingInAgain = true),
                "left" to state(AuthStatus.Idle, handle = "", leftHandle = "alice.test"),
                "waiting" to state(AuthStatus.WaitingForBrowser),
                "expiredFailed" to state(AuthStatus.Failed(AuthStatus.Stage.Start, DataError.Network), expired = Expiry(recording = true)),
                "signUpFailed" to state(AuthStatus.Failed(AuthStatus.Stage.FinishSignUp), handle = ""),
                "permissionsFailed" to state(AuthStatus.Failed(AuthStatus.Stage.LoadPermissions, host = "bsky.social")),
                "shared" to state(AuthStatus.Idle, handle = "").copy(shared = SharedPage.Activity),
                "suggestionsDevice" to state(AuthStatus.Idle, handle = "").copy(suggestions = deviceSuggestions),
                "suggestionsTyped" to state(AuthStatus.Idle, handle = "al").copy(suggestions = typedSuggestions),
                "suggestionsExplaining" to
                    state(AuthStatus.Idle, handle = "carol")
                        .copy(
                            suggestions =
                                HandleSuggestions(shown = true, offer = BlueskyOffer.Explaining, status = SuggestionStatus.NoMatches),
                        ),
                "suggestionsBluesky" to
                    state(AuthStatus.Idle, handle = "carol")
                        .copy(
                            suggestions = HandleSuggestions(shown = true, bluesky = persistentListOf(carol), offer = BlueskyOffer.On),
                        ),
                "suggestionsLoading" to
                    state(AuthStatus.Idle, handle = "zz")
                        .copy(
                            suggestions = HandleSuggestions(shown = true, offer = BlueskyOffer.Offer, status = SuggestionStatus.Loading),
                        ),
                "suggestionsUnavailable" to
                    state(AuthStatus.Idle, handle = "alice.test")
                        .copy(
                            suggestions =
                                HandleSuggestions(shown = true, offer = BlueskyOffer.Offer, status = SuggestionStatus.Unavailable),
                        ),
                "suggestionsNone" to
                    state(AuthStatus.Idle, handle = "zzq")
                        .copy(
                            suggestions = HandleSuggestions(shown = true, offer = BlueskyOffer.Offer, status = SuggestionStatus.NoMatches),
                        ),
                "handleMissing" to state(AuthStatus.Idle, handle = "alcie.test").copy(handleMissing = true),
            )

    private val alice = HandleSuggestion("did:plc:alice", "alice.test", "Alice Rivera", null, HandleSuggestion.Source.Device)
    private val bob = HandleSuggestion("did:plc:bob", "bob.test", null, null, HandleSuggestion.Source.Device)
    private val alan = HandleSuggestion("did:plc:alan", "alan.test", "Alan Park", null, HandleSuggestion.Source.AppView)
    private val carol = HandleSuggestion("did:plc:carol", "carol.bsky.social", "Carol", null, HandleSuggestion.Source.Bluesky)

    /** The field focused while empty: this device's accounts alone. */
    val deviceSuggestions: HandleSuggestions
        get() = HandleSuggestions(shown = true, device = persistentListOf(alice, bob))

    /** `al` typed: this device's match, the AppView's, and the offer to search Bluesky. */
    val typedSuggestions: HandleSuggestions
        get() =
            HandleSuggestions(shown = true, device = persistentListOf(alice), appView = persistentListOf(alan), offer = BlueskyOffer.Offer)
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
        status: AuthStatus = AuthStatus.Idle,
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
                        status = AuthStatus.SignUpPageOpened,
                    ),
            )
}
