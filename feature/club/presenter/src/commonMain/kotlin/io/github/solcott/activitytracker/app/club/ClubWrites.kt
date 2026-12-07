package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

/**
 * [SingleFlight.launch]es a write the athlete makes as a club under [key]. A session as the club granted before the write's scope
 * ([isScopeMissing]) sets [needsSignIn] so the page asks them to sign in as the club again; a success clears it; any other failure goes to
 * [onError] as [kind]. What follows a success goes at the end of [block].
 */
internal fun SingleFlight.launchAsClub(
    key: Any,
    kind: UiError.Kind,
    isScopeMissing: (Throwable) -> Boolean,
    needsSignIn: (Boolean) -> Unit,
    onError: (UiError) -> Unit,
    block: suspend CoroutineScope.() -> Unit,
): Job? =
    launch(key) {
        runSuspendCatching { block() }
            .onSuccess { needsSignIn(false) }
            .onFailure { if (isScopeMissing(it)) needsSignIn(true) else onError(uiErrorOf(kind, it)) }
    }
