package io.github.solcott.activitytracker.app.login

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.auth.AuthCoordinator.Status
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every string the login texts choose exists (dev/shared-display-text): `SharedTextNamesTest` can't see a feature's contracts. */
class LoginTextNamesTest {
    @Test
    fun everyNameTheLoginTextsChooseHasItsString() {
        val notices = listOf(LoginNotice.Left("alice.test"), LoginNotice.SignInAgain, LoginNotice.Expired(true), LoginNotice.Expired(false))
        val texts =
            LoginTexts.promises.flatMap { listOfNotNull(it.title, it.line, it.more) } +
                notices.flatMap { listOf(LoginTexts.noticeTitle(it), LoginTexts.noticeLine(it)) } +
                Status.Stage.entries.map { LoginTexts.failure(Status.Failed(it)) } +
                listOf(LoginTexts.headline, LoginTexts.newToAtproto, LoginTexts.createAccount) +
                listOf(LoginTexts.signIn(state(signingInAgain = false)), LoginTexts.signIn(state(signingInAgain = true)))
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun state(signingInAgain: Boolean) =
        LoginState(textFieldStateOf(), Status.Idle, signingInAgain = signingInAgain, eventSink = {})

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
