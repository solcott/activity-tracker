package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.GroupSessionRefusedException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

/**
 * [SingleFlight.launch]es a write the athlete makes as a club under [key]. No session as the club, or one missing the scope, goes to
 * [signIn], so the page asks them to sign in as the club again; a success clears it; any other failure goes to [onError] as [kind]. What
 * follows a success goes at the end of [block].
 */
fun SingleFlight.launchAsClub(
    key: Any,
    kind: UiError.Kind,
    signIn: ClubSignInNeed,
    onError: (UiError) -> Unit,
    block: suspend CoroutineScope.() -> Unit,
): Job? =
    launch(key) {
        runSuspendCatching { block() }
            .onSuccess { signIn.needsSignIn(false) }
            .onFailure {
                if (it is GroupSessionRefusedException || signIn.isScopeMissing(it)) signIn.needsSignIn(true)
                else onError(uiErrorOf(kind, it))
            }
    }
