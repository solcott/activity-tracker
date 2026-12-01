package io.github.solcott.activitytracker.app.login

import io.github.solcott.activitytracker.data.auth.AuthCoordinator.Status
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When Sign in is offered (auth/sign-in), which the Compose and native screens both ask. */
class LoginStateTest {
    private fun state(handle: String = "") = LoginState(textFieldStateOf(handle), Status.Idle, eventSink = {})

    @Test
    fun aBlankHandleCannotBeSubmitted() {
        assertFalse(state().canSubmit(""))
        assertFalse(state().canSubmit("   "))
        assertFalse(state().canSubmit("\n\t"))
        assertTrue(state().canSubmit("alice.test"))
    }

    @Test
    fun theFieldAsItIsDecidesWithoutTypedText() {
        assertFalse(state(" ").canSubmit)
        assertTrue(state("alice.test").canSubmit)
    }
}
