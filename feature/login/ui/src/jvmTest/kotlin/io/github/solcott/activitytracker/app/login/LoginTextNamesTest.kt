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
                SharedPage.entries.map { LoginNotice.Shared(it) }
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
                listOfNotNull(LoginTexts.lede(state(signingInAgain = false)))
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun state(signingInAgain: Boolean, shared: SharedPage? = null) =
        LoginState(textFieldStateOf(), AuthStatus.Idle, signingInAgain = signingInAgain, shared = shared, eventSink = {})

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
