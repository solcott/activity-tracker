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
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

/**
 * A club space's "turn it on" (Events, Discussions) as a page shows it: whether the club has it ([on], null until read), whether turning it
 * on is under way ([turningOn]), and whether that waits for the owner to sign in as the club again ([needsClubSignIn], which the page may
 * also set for its own work as the club, a new event). While it isn't known, the page's list says so in its place ([page]): loading, or why
 * it couldn't be read ([failure]) with a [retry].
 */
@Suppress("LongParameterList") // What the page shows of the space, and what it can do.
internal class ClubSpaceToggle(
    val on: Boolean?,
    /** Why whether it's on couldn't be read, while that isn't known. */
    val failure: Outcome.Error?,
    /** Reads again whether it's on. */
    val retry: () -> Unit,
    val turningOn: Boolean,
    val needsClubSignIn: Boolean,
    /** Turns the space on, as the club. */
    val turnOn: () -> Unit,
    /** Says whether the page's next step as the club waits for signing in as it again. */
    val setNeedsClubSignIn: (Boolean) -> Unit,
) {
    /** A page of the space's list: what [read] answers once it's on, else that it's loading, or why that couldn't be read. */
    fun <T> page(read: suspend () -> Outcome<Page<T, Unit>>): Flow<Outcome<Page<T, Unit>>> =
        when {
            on == true -> flow { emit(read()) }
            failure != null -> flowOf(failure)
            else -> heldLoad()
        }
}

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
    var readFailure by rememberRetained(club) { mutableStateOf<Outcome.Error?>(null) }
    val again = rememberReload()
    var needsClubSignIn by rememberRetained(club) { mutableStateOf(false) }
    val read by rememberUpdatedState(has)
    LaunchedEffect(club, reloadKey, again.key) {
        val did = club ?: return@LaunchedEffect
        readFailure = null
        when (val answer = outcomeOf { read(did) }) {
            is Outcome.Data -> on = answer.data
            // A reread that fails leaves what's known.
            is Outcome.Error -> if (on == null) readFailure = answer
            Outcome.Loading -> Unit
        }
    }
    return ClubSpaceToggle(
        on = on,
        failure = readFailure,
        retry = again::retry,
        turningOn = flights.isRunning(key),
        needsClubSignIn = needsClubSignIn,
        turnOn = turn@{
                val did = club ?: return@turn
                onError(null)
                flights.launchAsClub(
                    key,
                    failure,
                    ClubSignInNeed(isScopeMissing) {
                        needsClubSignIn = it
                        if (it) onScopeMissing()
                    },
                    onError = onError,
                ) {
                    turnOn(did)
                    on = true
                }
            },
        setNeedsClubSignIn = { needsClubSignIn = it },
    )
}
