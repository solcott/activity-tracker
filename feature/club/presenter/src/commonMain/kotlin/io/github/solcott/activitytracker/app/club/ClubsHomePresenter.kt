package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.inbox.InboxScreen
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.toImmutableList

/**
 * The Clubs tab (clubs/club-page): the athlete's clubs and those they asked to join, with their pending invites (opening the inbox the
 * first time) and up to five public clubs near where their latest mapped activity started, so the tab never asks for the device's location.
 * Invites and nearby clubs load beside the athlete's own and never hold them up: a failure there leaves them out.
 */
@CircuitInject(ClubsHomeScreen::class, SessionScope::class)
@Composable
fun ClubsHomePresenter(navigator: Navigator, clubs: ClubRepository, feed: FeedRepository, auth: AuthRepository): ClubsHomeState {
    val reload = rememberReload()
    val flights = rememberSingleFlight()
    // Retained, so coming back from a club shows the tab at once; a retry reloads under it.
    val loaded = produceRetainedContentState<List<ClubViewBasic>?>(null, reload.key) { clubs.myClubsOutcome() }
    val invites = produceRetainedContentState<List<ClubInvite>?>(null, reload.key) { clubs.invitesOutcome() }
    val requested = produceRetainedContentState<List<ClubViewBasic>?>(null, reload.key) { outcomeFlow { clubs.requestedClubs() } }
    val near =
        produceRetainedContentState<List<ClubViewBasic>?>(null, reload.key) {
            outcomeFlow { feed.latestOwnStart()?.let { clubs.nearby(it) }.orEmpty() }
        }
    val mine = loaded.data.orEmpty()
    val own = mine.mapTo(HashSet()) { it.did }
    val content =
        ClubsHomeContent(
            clubs = mine.toImmutableList(),
            invites = invites.data.orEmpty().toImmutableList(),
            requested = requested.data.orEmpty().filter { it.did !in own }.toImmutableList(),
            nearby = near.data.orEmpty().filter { it.did !in own }.toImmutableList(),
        )
    return ClubsHomeState(content = loaded.mapContent { content }, needsSignIn = clubs.needsSignIn) { event ->
        when (event) {
            is ClubsHomeEvent.Open -> navigator.goTo(ClubScreen(event.club))
            ClubsHomeEvent.OpenInvites -> navigator.goTo(InboxScreen)
            ClubsHomeEvent.Search -> navigator.goTo(ClubSearchScreen)
            ClubsHomeEvent.Create -> if (!clubs.needsSignIn) navigator.goTo(CreateClubScreen)
            ClubsHomeEvent.SignInAgain -> flights.launch(ClubsHomeEvent.SignInAgain) { auth.signInAgain() }
            ClubsHomeEvent.Retry -> reload.retry()
        }
    }
}
