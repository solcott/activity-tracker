package io.github.solcott.activitytracker.app.login

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.auth.AuthStatus
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every string the login texts choose exists (dev/shared-display-text): `SharedTextNamesTest` can't see a feature's contracts. */
class LoginTextNamesTest {
    @Test
    fun everyNameTheLoginTextsChooseHasItsString() {
        val notices =
            listOf(LoginNotice.Left("alice.test"), LoginNotice.SignInAgain, LoginNotice.Expired(true), LoginNotice.Expired(false)) +
                SharedPage.entries.map { LoginNotice.Shared(it) } +
                SharedPage.entries.flatMap { page -> reasons.map { LoginNotice.Shared(page, it) } }
        val texts =
            LoginTexts.promises.flatMap { listOfNotNull(it.title, it.line, it.more) } +
                notices.flatMap { listOf(LoginTexts.noticeTitle(it), LoginTexts.noticeLine(it)) } +
                AuthStatus.Stage.entries.map { LoginTexts.failure(AuthStatus.Failed(it)) } +
                listOf(
                    LoginTexts.headline,
                    LoginTexts.headline(compact = true),
                    LoginTexts.signingIn,
                    LoginTexts.newToAtproto,
                    LoginTexts.createAccount,
                ) +
                listOf(LoginTexts.signIn(state(signingInAgain = false)), LoginTexts.signIn(state(signingInAgain = true))) +
                SharedPage.entries.map { LoginTexts.heading(state(signingInAgain = false, shared = it)) } +
                listOfNotNull(LoginTexts.lede(state(signingInAgain = false))) +
                SharedPage.entries.flatMap { page -> reasons.map { LoginTexts.heading(state(signingInAgain = false, page, it)) } } +
                listOf(
                    SignedOutTexts.title(SignedOutViewer("Alice")),
                    SignedOutTexts.line,
                    SignedOutTexts.signIn,
                    SignedOutTexts.createAccount,
                ) +
                suggestionTexts
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private val suggestionTexts: List<AppText> =
        listOf(
            HandleSuggestionTexts.device,
            HandleSuggestionTexts.appView,
            HandleSuggestionTexts.bluesky,
            HandleSuggestionTexts.forget(HandleSuggestion("did:plc:alice", "alice.test", null, null, HandleSuggestion.Source.Device)),
            HandleSuggestionTexts.offer,
            HandleSuggestionTexts.offerExplain,
            HandleSuggestionTexts.searchBluesky,
            HandleSuggestionTexts.notNow,
            HandleSuggestionTexts.blueskyOn,
            HandleSuggestionTexts.turnOff,
            HandleSuggestionTexts.handleMissing,
        ) + SuggestionStatus.entries.mapNotNull(HandleSuggestionTexts::status)

    private val reasons =
        listOf(SignInReason.Like, SignInReason.Comment, SignInReason.Repost, SignInReason.MoreFrom("alice"), SignInReason.Open)

    private fun state(signingInAgain: Boolean, shared: SharedPage? = null, reason: SignInReason? = null) =
        LoginState(textFieldStateOf(), AuthStatus.Idle, signingInAgain = signingInAgain, shared = shared, reason = reason, eventSink = {})

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
