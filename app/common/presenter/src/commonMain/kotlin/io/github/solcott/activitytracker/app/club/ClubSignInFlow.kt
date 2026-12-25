package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ClubSignInResult
import io.github.solcott.activitytracker.lexicon.Did

/** A page's sign-in as a club: whether it waits on the browser, and how to start it. */
class ClubSignInFlow(val signingIn: Boolean, val start: () -> Unit)

/**
 * Signing in as [club] from a page that needs a session as it (design D6, task 6.9): [ClubSignInFlow.start] opens the host's sign-in, and
 * when the browser comes back signed in, [onSignedIn] runs; a failed or refused sign-in reports [UiError.Kind.SignInAsClub] to [onError],
 * and one whose browser was closed, or left for the app, only stops waiting. One left may still end either way.
 */
@Composable
fun rememberClubSignInFlow(
    club: Did?,
    signIn: ClubSignIn,
    flights: SingleFlight,
    onSignedIn: () -> Unit,
    onError: (UiError) -> Unit,
): ClubSignInFlow {
    var waiting by rememberRetained { mutableStateOf(false) }
    // Whether this page started a sign-in that hasn't ended, so a failure from before it opened isn't shown here.
    var started by rememberRetained { mutableStateOf(false) }
    val signedIn by rememberUpdatedState(onSignedIn)
    val failed by rememberUpdatedState(onError)
    LaunchedEffect(club) {
        val did = club ?: return@LaunchedEffect
        signIn.results(did).collect { result ->
            when (result) {
                is ClubSignInResult.SignedIn -> {
                    waiting = false
                    started = false
                    signedIn()
                }
                is ClubSignInResult.Failed ->
                    if (started) {
                        waiting = false
                        started = false
                        failed(uiErrorOf(UiError.Kind.SignInAsClub, result.cause))
                    }
                is ClubSignInResult.Cancelled -> waiting = false
            }
        }
    }
    return ClubSignInFlow(waiting || flights.isRunning(SignInStart)) {
        val did = club ?: return@ClubSignInFlow
        flights.launchAction(SignInStart, UiError.Kind.SignInAsClub, failed) {
            signIn.start(did)
            started = true
            waiting = true
        }
    }
}

/** A sign-in as the club, starting. */
private object SignInStart
