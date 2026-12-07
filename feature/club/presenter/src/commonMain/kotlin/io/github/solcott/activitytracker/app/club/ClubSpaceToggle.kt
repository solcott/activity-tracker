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
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.Did

/**
 * A club space's "turn it on" (Events, Discussions) as a page shows it: whether the club has it ([on], null until read), whether turning it
 * on is under way ([turningOn]), and whether that waits for the owner to sign in as the club again ([needsClubSignIn], which the page may
 * also set for its own work as the club, a new event).
 */
internal class ClubSpaceToggle(
    val on: Boolean?,
    val turningOn: Boolean,
    val needsClubSignIn: Boolean,
    /** Turns the space on, as the club. */
    val turnOn: () -> Unit,
    /** Says whether the page's next step as the club waits for signing in as it again. */
    val setNeedsClubSignIn: (Boolean) -> Unit,
)

/**
 * The "turn it on" of one of [club]'s spaces: [has] reads whether it's on, again on each [reloadKey]; [turnOn] turns it on under the flight
 * [key], a refusal [isScopeMissing] says needs a session as the club from after the space asking to sign in as it (and calling
 * [onScopeMissing], for the page to remember why), any other failure reported to [onError] as [failure]. Kept per club.
 */
@Composable
@Suppress("LongParameterList") // The club, its reads and writes, and what a failure says.
internal fun rememberClubSpaceToggle(
    club: Did?,
    reloadKey: Int,
    flights: SingleFlight,
    key: Any,
    failure: UiError.Kind,
    has: suspend (Did) -> Boolean,
    turnOn: suspend (Did) -> Unit,
    isScopeMissing: (Throwable) -> Boolean,
    onError: (UiError?) -> Unit,
    onScopeMissing: () -> Unit = {},
): ClubSpaceToggle {
    var on by rememberRetained(club) { mutableStateOf<Boolean?>(null) }
    var needsClubSignIn by rememberRetained(club) { mutableStateOf(false) }
    val read by rememberUpdatedState(has)
    LaunchedEffect(club, reloadKey) {
        val did = club ?: return@LaunchedEffect
        runSuspendCatching { read(did) }.onSuccess { on = it }
    }
    return ClubSpaceToggle(
        on = on,
        turningOn = flights.isRunning(key),
        needsClubSignIn = needsClubSignIn,
        turnOn = turn@{
                val did = club ?: return@turn
                onError(null)
                flights.launch(key) {
                    runSuspendCatching { turnOn(did) }
                        .onSuccess {
                            needsClubSignIn = false
                            on = true
                        }
                        .onFailure { e ->
                            if (isScopeMissing(e)) {
                                needsClubSignIn = true
                                onScopeMissing()
                            } else {
                                onError(uiErrorOf(failure, e))
                            }
                        }
                }
            },
        setNeedsClubSignIn = { needsClubSignIn = it },
    )
}
