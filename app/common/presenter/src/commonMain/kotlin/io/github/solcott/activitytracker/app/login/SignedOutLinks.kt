package io.github.solcott.activitytracker.app.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.links.SignedOutTwins
import io.github.solcott.activitytracker.app.posts.PostEvent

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

/** The AppView's answer to a signed-out page's read: [value] is null when it isn't served signed out. */
@Immutable class Served<T : Any>(val value: T?)

/**
 * Replaces a signed-out page with the front page once [answer] says it isn't served to a viewer who isn't signed in, for whatever reason,
 * so it looks like any link waiting for sign-in. Nothing while the answer is on its way.
 */
@Composable
fun LeaveWhenNotServed(answer: Served<*>?, asks: SignInAsks, navigator: Navigator) {
    SideEffect(answer) {
        if (answer != null && answer.value == null) {
            asks.ask = null
            navigator.resetRoot(LoginScreen)
        }
    }
}

/** What a tap on a signed-out post card asks the viewer to sign in for: a like, a repost or quote, more from [author], else opening. */
fun signedOutReason(event: PostEvent, author: String): SignInReason =
    when (event) {
        is PostEvent.Like -> SignInReason.Like
        is PostEvent.Repost,
        is PostEvent.Quote -> SignInReason.Repost
        is PostEvent.OpenComments -> SignInReason.Comment
        is PostEvent.OpenAuthor -> SignInReason.MoreFrom(author)
        else -> SignInReason.Open
    }
