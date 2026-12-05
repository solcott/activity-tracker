package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.inbox.InboxScreen
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.settled
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.GetUpcomingEvents
import io.github.solcott.activitytracker.lexicon.app.UpcomingClubEvent
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.hasLoaded
import kotlinx.collections.immutable.toImmutableList

/**
 * The Clubs tab (clubs/club-page, redesign-clubs-home): two views on a segmented control. Your clubs lists the athlete's clubs and those
 * they asked to join, with their pending invites (opening the Inbox); invites and requests load beside the athlete's own clubs and never
 * hold them up: a failure there leaves them out. Discover is club search ([ClubDiscoverSubScreen]), which loads nothing until it's shown.
 *
 * The tab opens on Your clubs when the athlete has any club, request or invite, and on Discover otherwise, decided once all three have
 * answered; the view chosen then, or by the athlete, is kept while the session lasts. Coming up lists the next events across the athlete's
 * clubs (add-club-events), loaded beside them and left out on a failure.
 */
@CircuitInject(ClubsHomeScreen::class, SessionScope::class)
@Composable
fun ClubsHomePresenter(navigator: Navigator, clubs: ClubRepository, events: ClubEventRepository, auth: AuthRepository): ClubsHomeState {
    val reload = rememberReload()
    val flights = rememberSingleFlight()
    // Retained, so coming back from a club shows the tab at once; a retry reloads under it.
    val loaded = produceRetainedContentState<List<ClubViewBasic>?>(null, reload.key) { clubs.myClubsOutcome() }
    val invites = produceRetainedContentState<List<ClubInvite>?>(null, reload.key) { clubs.invitesOutcome() }
    val requested = produceRetainedContentState<List<ClubViewBasic>?>(null, reload.key) { outcomeFlow { clubs.requestedClubs() } }
    // Coming up loads beside the clubs and never holds them up; a failure leaves it out.
    val comingUp = produceRetainedContentState<List<UpcomingClubEvent>?>(null, reload.key) { events.upcoming() }
    val mine = loaded.data.orEmpty()
    val own = mine.mapTo(HashSet()) { it.did }
    val content =
        ClubsHomeContent(
            clubs = mine.toImmutableList(),
            invites = invites.data.orEmpty().toImmutableList(),
            requested = requested.data.orEmpty().filter { it.did !in own }.toImmutableList(),
        )
    // Saved as the view's index, so it outlives switching tabs; null until it's decided.
    var chosen by rememberSaveable { mutableStateOf<Int?>(null) }
    val settled = listOf(loaded, invites, requested).all { it.settled }
    val isNew = content.clubs.isEmpty() && content.invites.isEmpty() && content.requested.isEmpty()
    SideEffect(settled) {
        if (settled && chosen == null) chosen = (if (isNew && loaded.hasLoaded) ClubsView.Discover else ClubsView.Yours).ordinal
    }
    var focusSearch by rememberSaveable { mutableStateOf(false) }
    val discover = rememberRetained { ClubDiscoverSubScreen() }
    return ClubsHomeState(
        content = loaded.mapContent { content },
        needsSignIn = clubs.needsSignIn,
        view = ClubsView.entries[chosen ?: ClubsView.Yours.ordinal],
        discover = discover,
        focusSearch = focusSearch,
        comingUp = comingUp.data.orEmpty().take(GetUpcomingEvents.MAX_LIMIT).toImmutableList(),
    ) { event ->
        when (event) {
            is ClubsHomeEvent.Open -> navigator.goTo(ClubScreen(event.club))
            ClubsHomeEvent.OpenInvites -> navigator.goTo(InboxScreen)
            is ClubsHomeEvent.OpenEvent -> {
                val uri = AtUri(event.uri)
                uri.rkey?.let { navigator.goTo(ClubEventScreen(uri.authority, it)) }
            }
            ClubsHomeEvent.Search -> {
                chosen = ClubsView.Discover.ordinal
                focusSearch = true
            }
            ClubsHomeEvent.SearchFocused -> focusSearch = false
            is ClubsHomeEvent.ViewChosen -> chosen = event.view.ordinal
            ClubsHomeEvent.Create -> if (!clubs.needsSignIn) navigator.goTo(CreateClubScreen)
            ClubsHomeEvent.SignInAgain -> flights.launch(ClubsHomeEvent.SignInAgain) { auth.signInAgain() }
            ClubsHomeEvent.Retry -> reload.retry()
        }
    }
}
