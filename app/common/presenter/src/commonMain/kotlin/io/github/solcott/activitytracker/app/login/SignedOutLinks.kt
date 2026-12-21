package io.github.solcott.activitytracker.app.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.links.SignedOutTwins

/**
 * Where a tap on a signed-out page goes (feed/signed-out-pages): a page with a signed-out twin (a profile, an activity, a post, a segment,
 * a trail) opens the twin; anything else asks the viewer to sign in, with what they tried as the login page's heading.
 */
class SignedOutLinks(private val navigator: Navigator, private val asks: SignInAsks) {
    /** Opens [screen]'s signed-out twin, or asks to sign in for [reason] when only a session shows it. */
    fun open(screen: Screen, reason: SignInReason = SignInReason.Open) {
        val twin = SignedOutTwins.of(screen)
        if (twin != null) navigator.goTo(twin) else ask(reason)
    }

    /** Opens the login page asking for [reason], at Create an account when [createAccount]. */
    fun ask(reason: SignInReason, createAccount: Boolean = false) {
        asks.ask = SignInAsk(reason, createAccount)
        navigator.goTo(LoginScreen)
    }
}

/** A [SignedOutLinks] over [navigator] for this composition. */
@Composable
fun rememberSignedOutLinks(navigator: Navigator, asks: SignInAsks): SignedOutLinks =
    remember(navigator, asks) { SignedOutLinks(navigator, asks) }
