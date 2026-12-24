package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubSignInFlow
import io.github.solcott.activitytracker.app.club.rememberClubSignInFlow
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.GroupSessionRefusedException
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** A club whose own profile didn't follow a save: should it name the organization ([linking]) or stop, and why it didn't. */
internal data class Owed(val club: Did, val linking: Boolean, val reason: OrganizationClubNotice.Reason)

/** Settling a club's side again, after a sign-in as it or Retry. */
private data class Resettle(val club: Did)

/**
 * The club's side of an organization's link (clubs/organization-accounts). The link counts once both sides name each other, and the club's
 * side is written as the club, which needs a session as it on this device: what didn't follow a save stays on the page as a notice, with
 * Sign in as the club or Retry, rather than failing the save. One club is signed in as at a time: the first that needs it.
 */
@Stable
internal class OrganizationClubLinks(
    private val org: Did,
    private val clubs: ClubRepository,
    private val flights: SingleFlight,
    private val owedState: MutableState<List<Owed>>,
) {
    private var owed: List<Owed>
        get() = owedState.value
        set(value) {
            owedState.value = value
        }

    internal lateinit var signInFlow: ClubSignInFlow

    /** The club a sign-in is for: the first that needs one. */
    val signInFor: Did?
        get() = owed.firstOrNull { it.reason == OrganizationClubNotice.Reason.NoSession }?.club

    /** Whether a sign-in or a retry runs. */
    val busy: Boolean
        get() = signInFlow.signingIn || owed.any { flights.isRunning(Resettle(it.club)) }

    /** The notices, named from [names] (a club's DID to its name); one not known has no name to show ([Handle.INVALID]). */
    fun notices(names: Map<String, String>): ImmutableList<OrganizationClubNotice> =
        owed
            .map {
                OrganizationClubNotice(
                    it.club.value,
                    names[it.club.value] ?: Handle.INVALID.value,
                    it.linking,
                    it.reason,
                    signInHere = it.club == signInFor,
                )
            }
            .toImmutableList()

    /**
     * After a save naming [chosen] (or none), names the organization in its profile and stops [left] (the club named before), and any club
     * still owed a stop from an earlier save, from naming it; what fails becomes the notices.
     */
    suspend fun saved(chosen: Did?, left: Did?) {
        val leaving = (listOfNotNull(left) + owed.filter { !it.linking }.map { it.club }).distinct().filter { it != chosen }
        owed = leaving.mapNotNull { settle(it, linking = false) } + listOfNotNull(chosen?.let { settle(it, linking = true) })
    }

    /** After the organization ended: stops [left] and every club still owed anything from naming it. */
    suspend fun ended(left: Did?) {
        owed = (listOfNotNull(left) + owed.map { it.club }).distinct().mapNotNull { settle(it, linking = false) }
    }

    /** Signs in as [club], when it is the club a sign-in is for. */
    fun signIn(club: Did) {
        if (club == signInFor) signInFlow.start()
    }

    /** Writes [club]'s side again. */
    fun retry(club: Did) {
        val entry = owed.firstOrNull { it.club == club } ?: return
        flights.launch(Resettle(club)) {
            val now = settle(club, entry.linking)
            owed = owed.mapNotNull { if (it.club == club) now else it }
        }
    }

    private suspend fun settle(club: Did, linking: Boolean): Owed? = runSuspendCatching {
        if (linking) clubs.nameOrganization(club, org)
        else {
            clubs.unnameOrganization(club, org)
            true
        }
    }
        .fold(
            onSuccess = { written -> Owed(club, linking, OrganizationClubNotice.Reason.NoProfile).takeUnless { written } },
            onFailure = { e ->
                val reason =
                    if (e is GroupSessionRefusedException) OrganizationClubNotice.Reason.NoSession else OrganizationClubNotice.Reason.Failed
                Owed(club, linking, reason)
            },
        )
}

/** [OrganizationClubLinks] for [org], kept with the screen; a failed sign-in reports to [onError]. */
@Composable
internal fun rememberOrganizationClubLinks(
    org: Did,
    clubs: ClubRepository,
    signIn: ClubSignIn,
    flights: SingleFlight,
    onError: (UiError) -> Unit,
): OrganizationClubLinks {
    val owed = rememberRetained { mutableStateOf(emptyList<Owed>()) }
    // Only what's owed is retained: [flights] end with this composition, so links kept past it could never retry.
    val links = remember(org, flights) { OrganizationClubLinks(org, clubs, flights, owed) }
    links.signInFlow =
        rememberClubSignInFlow(links.signInFor, signIn, flights, onSignedIn = { links.signInFor?.let(links::retry) }, onError)
    return links
}
