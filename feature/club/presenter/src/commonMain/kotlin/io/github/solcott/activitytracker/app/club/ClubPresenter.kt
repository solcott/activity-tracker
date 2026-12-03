package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.rememberActivityListEventSink
import io.github.solcott.activitytracker.app.activitylist.showLocalLike
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.moderation.rememberRevealed
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.clubs.ClubPrefsRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atgrp.RequestJoin
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flow

/**
 * A club's page (clubs/club-page, clubs/club-membership): the club, its first members, and the one main action the viewer's membership
 * gives. Joining, requests, invites and leaving go straight to the club's host, one at a time; the page shows their outcome at once, ahead
 * of the AppView. A viewer the club admitted whose confirmation is missing has it written when the page loads. Members land on the club's
 * feed (clubs/club-feed), loaded only while Feed is shown, and the Member menu's Show my activities here saves at once.
 */
@CircuitInject(ClubScreen::class, SessionScope::class)
@Composable
// One event per membership action, each with what it changes on the page; and the club, its feed, the feed's taps and the viewer's club
// feed choice each have their own repository.
@Suppress("CyclomaticComplexMethod", "LongParameterList", "LongMethod")
fun ClubPresenter(
    screen: ClubScreen,
    navigator: Navigator,
    clubs: ClubRepository,
    auth: AuthRepository,
    feed: FeedRepository,
    activities: ActivityRepository,
    prefs: ClubPrefsRepository,
): ClubState {
    val reload = rememberReload()
    val content = produceRetainedContentState<ClubView?>(null, reload.key) { clubs.clubOutcome(screen.club) }
    val club = content.data
    var members by rememberRetained { mutableStateOf<List<ClubMemberView>>(emptyList()) }
    var requested by rememberRetained { mutableStateOf(false) }
    var invite by rememberRetained { mutableStateOf<ClubInvite?>(null) }
    var joined by rememberRetained { mutableStateOf<Boolean?>(null) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    var chosenTab by rememberRetained { mutableStateOf<ClubTab?>(null) }
    // Show my activities here as switched on this page, ahead of the save; null goes by the stored choice.
    var shownOverride by rememberRetained { mutableStateOf<Boolean?>(null) }
    val choices by prefs.current.collectAsState()

    // What the AppView doesn't serve: the first members, this account's request, and an invite the viewer holds. None holds the page up.
    LaunchedEffect(club?.basic?.did, reload.key) {
        val basic = club?.basic ?: return@LaunchedEffect
        val viewer = basic.viewer
        if (viewer?.member == false && viewer.unconfirmed == true) runSuspendCatching { clubs.confirm(basic.did) }
        // Holding no role that acts as the club any more (changed elsewhere), this device forgets its session as it.
        runSuspendCatching { clubs.dropSessionIfSteppedDown(basic.did, viewer?.roles.orEmpty()) }
        runSuspendCatching { clubs.members(basic.did, MEMBERS_SHOWN) }.onSuccess { members = it }
        if (viewer?.member != true && viewer?.unconfirmed != true) {
            requested = runSuspendCatching { clubs.hasRequested(basic.did) }.getOrDefault(false)
            if (basic.joinPolicy != JoinPolicy.OPEN) invite = runSuspendCatching { clubs.inviteFrom(basic.did) }.getOrNull()
        }
    }

    val shell =
        ClubState(
            club = screen.club,
            content = content,
            joined = joined,
            chosenTab = chosenTab,
        )
    // The feed loads only while Feed is shown, so a non-member on About asks for nothing.
    val feedFor = club?.basic?.did?.takeIf { shell.tab == ClubTab.Feed }
    val page =
        rememberRetainedPaging(screen, reload.key, idOf = ActivityView::uri, enabled = feedFor != null) { cursor ->
            flow { feedFor?.let { emit(feed.clubFeedPage(it, cursor)) } }
        }
    // The pages aren't cached, so a like is laid over the listed activity once it's queued.
    val activityEvents = rememberActivityListEventSink(navigator, activities, onLike = { page.showLocalLike(feed, it) }) { error = it }
    LaunchedEffect(shell.isMember) { if (shell.isMember && prefs.canUse) prefs.load() }
    val shownHere = club?.basic?.did?.takeIf { shell.isMember && prefs.canUse }?.let { did -> shownOverride ?: choices?.shownIn(did) }

    fun act(kind: UiError.Kind, block: suspend (Did) -> Unit) {
        val did = club?.basic?.did ?: return
        error = null
        flights.launchAction(ACT, kind, { error = it }) { block(did) }
    }

    return ClubState(
        club = screen.club,
        content = content,
        members = members.toImmutableList(),
        requested = requested,
        invite = invite,
        joined = joined,
        acting = flights.isRunning(ACT),
        error = error,
        needsSignIn = clubs.needsSignIn,
        chosenTab = chosenTab,
        feed = page.state,
        viewerDid = clubs.athlete.value,
        revealed = rememberRevealed(),
        shownHere = shownHere,
    ) { event ->
        when (event) {
            ClubEvent.Back -> navigator.pop()
            ClubEvent.Retry -> reload.retry()
            ClubEvent.Join ->
                act(UiError.Kind.JoinClub) { did ->
                    val answer = clubs.requestJoin(did)
                    if (answer.status == RequestJoin.Status.ADMITTED) joined = true else requested = true
                }
            ClubEvent.CancelRequest ->
                act(UiError.Kind.CancelJoinRequest) { did ->
                    clubs.cancelJoinRequest(did)
                    requested = false
                }
            ClubEvent.AcceptInvite ->
                act(UiError.Kind.AnswerClubInvite) {
                    val status = invite?.let { pending -> clubs.acceptInvite(pending) }
                    when (status) {
                        RequestJoin.Status.ADMITTED -> {
                            invite = null
                            joined = true
                        }
                        // The host took it as a request: Requested, and the invite is answered.
                        RequestJoin.Status.PENDING -> {
                            invite = null
                            requested = true
                        }
                    }
                }
            ClubEvent.DeclineInvite ->
                act(UiError.Kind.AnswerClubInvite) {
                    invite?.let { pending -> clubs.declineInvite(pending) }
                    invite = null
                }
            ClubEvent.Leave ->
                act(UiError.Kind.LeaveClub) { did ->
                    val owner = ClubRole.OWNER in club?.basic?.viewer?.roles.orEmpty()
                    clubs.refuseLastOwnerLeaving(members.count { ClubRole.OWNER in it.roles }, owner)
                    clubs.leave(did)
                    joined = false
                    members = members.filterNot { it.actor.did == clubs.athlete }
                }
            ClubEvent.InvitePeople ->
                club?.takeUnless { clubs.needsSignIn }?.let { navigator.goTo(ClubInvitePeopleScreen(it.basic.did.value)) }
            ClubEvent.Manage -> club?.let { navigator.goTo(ClubSettingsScreen(it.basic.did.value)) }
            is ClubEvent.OpenMember -> navigator.goTo(ProfileScreen(event.did))
            ClubEvent.DismissError -> error = null
            ClubEvent.SignInAgain -> flights.launch(ClubEvent.SignInAgain) { auth.signInAgain() }
            is ClubEvent.SelectTab -> chosenTab = event.tab
            ClubEvent.LoadMoreFeed -> page.loadMore()
            ClubEvent.RetryFeed -> page.retry()
            is ClubEvent.Activity -> activityEvents(event.event)
            is ClubEvent.SetShownHere -> {
                val did = club?.basic?.did
                // One save at a time: a switch made meanwhile would show, then be dropped with the flight it couldn't start.
                if (did != null && shownHere != null && !flights.isRunning(ShownHereSave)) {
                    shownOverride = event.show
                    error = null
                    flights.launchAction(
                        ShownHereSave,
                        UiError.Kind.SaveClubFeedChoice,
                        {
                            // The earlier value comes back with what failed (clubs/club-feed).
                            shownOverride = null
                            error = it
                        },
                    ) {
                        prefs.setShownIn(did, event.show)
                        shownOverride = null
                    }
                }
            }
        }
    }
}

/** How many members the page lists. */
private const val MEMBERS_SHOWN = 8

/** The one membership action in flight. */
private object ACT

/** The Show my activities here save in flight. */
private object ShownHereSave
