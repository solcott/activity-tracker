package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.rememberActivityListEventSink
import io.github.solcott.activitytracker.app.activitylist.showLocalLike
import io.github.solcott.activitytracker.app.edit.rememberPhotoReminder
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mentions.mentionScreen
import io.github.solcott.activitytracker.app.moderation.rememberRevealed
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.rememberOptimisticSetting
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.clubs.ClubDiscussionRepository
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.clubs.ClubListingAsks
import io.github.solcott.activitytracker.data.clubs.ClubPrefsRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ClubStats
import io.github.solcott.activitytracker.data.clubs.ClubStatsRepository
import io.github.solcott.activitytracker.data.clubs.ClubTrailRepository
import io.github.solcott.activitytracker.data.clubs.VouchRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.goals.ClubGoalRepository
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubStatsPeriod
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.rankings
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atgrp.RequestJoin
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlin.time.Clock
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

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
    statsRepo: ClubStatsRepository,
    discussionsRepo: ClubDiscussionRepository,
    signIn: ClubSignIn,
    embedSources: ClubThreadEmbedSources,
    clock: Clock,
    listingAsks: ClubListingAsks,
    eventsRepo: ClubEventRepository,
    trailsRepo: ClubTrailRepository,
    clubGoals: ClubGoalRepository,
    goalsRepo: GoalRepository,
    vouches: VouchRepository,
    photoReminder: PhotoReminderSetting,
): ClubState {
    val reload = rememberReload()
    var joined by rememberRetained { mutableStateOf<Boolean?>(null) }
    // Read again once the AppView counts a viewer who is joining; settled when that wait is over for this read.
    val load = ClubLoad(reload.key, joined == true)
    var settled by rememberRetained { mutableStateOf<ClubLoad?>(null) }
    val content = produceRetainedContentState<ClubView?>(null, load) { clubs.clubOnceCounted(screen.club, load.joined) { settled = load } }
    val club = content.data
    var members by rememberRetained { mutableStateOf<List<ClubMemberView>>(emptyList()) }
    var requested by rememberRetained { mutableStateOf(false) }
    var invite by rememberRetained { mutableStateOf<ClubInvite?>(null) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    var chosenTab by rememberRetained { mutableStateOf(screen.tab) }
    // Show my activities here as switched on this page, ahead of the save; it goes by the stored choice otherwise.
    val shownSetting = rememberOptimisticSetting<Boolean>(flights, ShownHereSave)
    val choices by prefs.current.collectAsState()
    // Stats choices (clubs/club-stats): the sport picked (null: the AppView's), the period and the ranking (null: the sport's default).
    var statsSport by rememberRetained { mutableStateOf<String?>(null) }
    var statsPeriod by rememberRetained { mutableStateOf(ClubStatsPeriod.THIS_WEEK) }
    var chosenRankBy by rememberRetained { mutableStateOf<String?>(null) }
    val listedSetting = rememberOptimisticSetting<Boolean>(flights, ListedHereSave)
    // Show me to non-members, as switched here or answered in the question, ahead of the save.
    val nonMembersSetting = rememberOptimisticSetting<Boolean>(flights, NonMembersSave)
    var askingListing by rememberRetained { mutableStateOf(false) }
    var rulesOpen by rememberRetained { mutableStateOf(false) }
    var allMembersShown by rememberRetained { mutableStateOf(false) }
    val statsReload = rememberReload()

    // What the AppView doesn't serve: this account's request, and an invite the viewer holds. None holds the page up.
    LaunchedEffect(club?.basic?.did, reload.key) {
        val basic = club?.basic ?: return@LaunchedEffect
        val viewer = basic.viewer
        // Holding no role that acts as the club any more (changed elsewhere), this device forgets its session as it.
        runSuspendCatching { clubs.dropSessionIfSteppedDown(basic.did, viewer?.roles.orEmpty()) }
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
    // Until the AppView counts a viewer who is joining, the page reads what it would for a visitor, and what only members may read waits.
    val joining = shell.isMember && club?.basic?.viewer?.member != true && settled != load
    val reader = if (joining) ClubState(club = screen.club, content = content, joined = false, chosenTab = chosenTab) else shell
    val held = joining && !reader.canReadFeed
    // About's members: the first eight, or once asked for, every one the club shows the viewer.
    LaunchedEffect(club?.basic?.did, reload.key, allMembersShown, held) {
        val did = club?.basic?.did?.takeIf { !held } ?: return@LaunchedEffect
        runSuspendCatching { if (allMembersShown) clubs.allMembers(did) else clubs.members(did, FIRST_MEMBERS) }.onSuccess { members = it }
    }
    // The feed loads only while Feed is shown, so a non-member on About asks for nothing.
    val feedFor = club?.basic?.did?.takeIf { shell.tab == ClubTab.Feed }
    val page =
        rememberRetainedPaging(screen, reload.key, held, idOf = ActivityView::uri, enabled = feedFor != null) { cursor ->
            if (held) heldLoad() else flow { feedFor?.let { emit(feed.clubFeedPage(it, cursor)) } }
        }
    // A club organization's vouches load only while its members tab is shown (clubs/delegated-verification).
    val organizationsOf = club?.basic?.did?.takeIf { shell.tab == ClubTab.Members }
    val organizations =
        rememberRetainedPaging(screen, reload.key, idOf = { it.organization.did }, enabled = organizationsOf != null) { cursor ->
            flow { organizationsOf?.let { emit(vouches.vouchedPage(it, cursor)) } }
        }
    // Stats and the board load only while Stats is shown; a new choice keeps the old ones on screen until the new ones arrive.
    val statsFor = club?.basic?.did?.takeIf { shell.tab == ClubTab.Stats }
    val stats =
        produceRetainedContentState<ClubStatsContent?>(null, statsFor, statsSport, statsPeriod, reload.key, statsReload.key, held) {
            when {
                statsFor == null -> emptyFlow()
                held -> heldLoad()
                else -> statsRepo.clubStats(statsFor, statsSport, statsPeriod).map { outcome -> outcome.mapData { it.toContent() } }
            }
        }
    val boardSport = statsSport ?: stats.data?.sport
    val rankings = ClubStatSport.rankings(boardSport ?: ClubStatSport.RIDE)
    val rankBy = chosenRankBy?.takeIf { it in rankings } ?: rankings.first()
    val board =
        rememberRetainedPaging(
            screen,
            statsFor,
            boardSport,
            statsPeriod,
            rankBy,
            reload.key,
            statsReload.key,
            idOf = { entry: ClubLeaderEntry -> entry.actor.did.value },
            enabled = statsFor != null && boardSport != null && !held,
        ) { cursor ->
            flow {
                if (statsFor != null && boardSport != null) {
                    emit(statsRepo.clubLeaderboardPage(statsFor, boardSport, statsPeriod, rankBy, cursor))
                }
            }
        }
    // Discussions (clubs/club-discussions) load whenever the viewer, a member, may read them, so the control counts what's new from any
    // tab.
    val reminder = rememberPhotoReminder(photoReminder)
    val discussions =
        rememberClubDiscussions(
            screen,
            club?.basic?.did?.takeIf { reader.canReadDiscussions },
            clubName = club?.basic?.displayName.orEmpty(),
            shown = shell.tab == ClubTab.Discussions,
            reloadKey = reload.key,
            navigator = navigator,
            discussions = discussionsRepo,
            clubs = clubs,
            signIn = signIn,
            embedSources = embedSources,
            auth = auth,
            clock = clock,
            flights = flights,
            reminder = reminder,
        ) {
            error = it
        }
    // Events (clubs/club-events) load while Events is shown, for anyone who may read them.
    val organiser = shell.isMember && club?.basic?.viewer?.roles.orEmpty().any { it in ClubRole.MANAGERS }
    val events =
        rememberClubEvents(
            screen,
            club?.basic?.did?.takeIf { reader.canReadEvents },
            shown = shell.tab == ClubTab.Events,
            organiser = organiser,
            reloadKey = reload.key,
            navigator = navigator,
            events = eventsRepo,
            clubs = clubs,
            signIn = signIn,
            flights = flights,
        ) {
            error = it
        }
    // Our trails (clubs/trail-stewards) load while shown, for anyone, once the club is an approved steward.
    val trails =
        rememberClubTrails(
            club,
            shown = shell.tab == ClubTab.Trails,
            reloadKey = reload.key,
            navigator = navigator,
            trailsRepo = trailsRepo,
            clubs = clubs,
            signIn = signIn,
            flights = flights,
            clock = clock,
            reminder = reminder,
        )
    val goalsHere = rememberClubGoals(club, reader.isMember, reload.key, clubGoals, goalsRepo, navigator, flights) { error = it }
    val ownerOrAdmin = shell.isMember && club?.basic?.viewer?.roles.orEmpty().any { it == ClubRole.OWNER || it == ClubRole.ADMIN }
    val week =
        rememberClubWeek(club?.basic?.did?.takeIf { reader.isMember }, events.eventsOn, reload.key, eventsRepo, statsRepo, clock)
            ?.copy(
                goals = goalsHere.goals.toImmutableList(),
                offersSetGoal = ownerOrAdmin && goalsHere.read && goalsHere.goals.isEmpty(),
                goalsError = goalsHere.failure,
            )
    // The pages aren't cached, so a like is laid over the listed activity once it's queued.
    val activityEvents = rememberActivityListEventSink(navigator, activities, onLike = { page.showLocalLike(feed, it) }) { error = it }
    LaunchedEffect(shell.isMember) { if (shell.isMember && prefs.canUse) prefs.load() }
    val showsMembers = club?.memberListVisibility == ClubMemberListVisibility.ANYONE
    // Asked once per club on this device, the first time the viewer is a member of it while it shows its members (clubs/club-membership).
    LaunchedEffect(club?.basic?.did, shell.isMember, showsMembers) {
        val did = club?.basic?.did ?: return@LaunchedEffect
        if (!shell.isMember || !showsMembers || !prefs.canUse) return@LaunchedEffect
        val loaded = runSuspendCatching { prefs.load() }.getOrNull() ?: return@LaunchedEffect
        if (!loaded.shownToNonMembers(did) && !listingAsks.asked(clubs.athlete, did)) askingListing = true
    }
    val shownHere = club?.basic?.did?.takeIf { shell.isMember && prefs.canUse }?.let { did -> shownSetting.shown(choices?.shownIn(did)) }
    val listedHere =
        club
            ?.basic
            ?.did
            ?.takeIf { shell.isMember && prefs.canUse }
            ?.let { did ->
                listedSetting.shown(choices?.let { did !in it.statsHiddenClubs })
            }

    val shownToNonMembers =
        club
            ?.basic
            ?.did
            ?.takeIf { shell.isMember && showsMembers && prefs.canUse }
            ?.let { did ->
                nonMembersSetting.shown(choices?.shownToNonMembers(did))
            }

    fun saveListing(did: Did, show: Boolean) {
        error = null
        nonMembersSetting.save(show, UiError.Kind.SaveClubListingChoice, { error = it }) { prefs.setListedIn(did, show) }
    }

    fun act(kind: UiError.Kind, block: suspend (Did) -> Unit) {
        val did = club?.basic?.did ?: return
        error = null
        flights.launchAction(ACT, kind, { error = it }) { block(did) }
    }

    fun join() =
        act(UiError.Kind.JoinClub) { did ->
            val answer = clubs.requestJoin(did)
            if (answer.status == RequestJoin.Status.ADMITTED) joined = true else requested = true
        }

    return ClubState(
        club = screen.club,
        content = content,
        members = members.toImmutableList(),
        organizations = organizations.state,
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
        stats = stats,
        board = board.state,
        statsPeriod = statsPeriod,
        chosenRankBy = chosenRankBy,
        listedHere = listedHere,
        statsHiddenEverywhere = choices?.statsHidden == true,
        threads = discussions.threads,
        discussionsOn = discussions.discussionsOn,
        canWriteDiscussions = discussions.canWrite,
        unread = discussions.unread,
        newThreads = discussions.newThreads,
        turningOn = discussions.turningOn,
        turnOnNeedsClubSignIn = discussions.turnOnNeedsClubSignIn,
        signingInAsClub = discussions.signingInAsClub,
        compose = discussions.compose,
        shownToNonMembers = shownToNonMembers,
        askingListing = askingListing && shownToNonMembers != null,
        rulesOpen = rulesOpen,
        events = events.upcoming,
        pastEvents = events.past,
        eventsOn = events.eventsOn,
        canCreateEvent = organiser,
        turningOnEvents = events.turningOn,
        eventsNeedClubSignIn = events.needsClubSignIn,
        openSeries = events.openSeries,
        seriesDates = events.seriesDates,
        week = week,
        visitorGoals = (if (shell.isMember) emptyList() else goalsHere.goals).toImmutableList(),
        joinedGoals = goalsHere.joined,
        today = week?.today ?: remember(clock) { clock.todayIn(TimeZone.currentSystemDefault()) },
        allMembersShown = allMembersShown,
        trails = trails.content,
        canPostTrails = trails.canPost,
        statusSheet = trails.sheet,
    ) { event ->
        if (discussions.on(event)) return@ClubState
        if (trails.on(event)) return@ClubState
        if (goalsHere.on(event)) return@ClubState
        if (events.on(event)) return@ClubState
        when (event) {
            ClubEvent.Back -> navigator.pop()
            ClubEvent.Retry -> reload.retry()
            // A club with rules asks the athlete to agree to them first (clubs/club-moderation); the agreement is client-side only.
            ClubEvent.Join -> if (club?.rules.orEmpty().isNotEmpty()) rulesOpen = true else join()
            ClubEvent.CloseRules -> rulesOpen = false
            ClubEvent.AgreeAndJoin -> {
                rulesOpen = false
                join()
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
            is ClubEvent.OpenMention -> mentionScreen(event.target)?.let(navigator::goTo)
            is ClubEvent.OpenOrganization -> navigator.goTo(if (event.isClub) ClubScreen(event.did) else ProfileScreen(event.did))
            ClubEvent.LoadMoreOrganizations -> organizations.loadMore()
            ClubEvent.RetryOrganizations -> organizations.retry()
            ClubEvent.DismissError -> error = null
            ClubEvent.ShowAllMembers -> allMembersShown = true
            ClubEvent.SignInAgain -> flights.launch(ClubEvent.SignInAgain) { auth.signInAgain() }
            is ClubEvent.SelectTab -> chosenTab = event.tab
            ClubEvent.LoadMoreFeed -> page.loadMore()
            ClubEvent.RetryFeed -> page.retry()
            is ClubEvent.Activity -> activityEvents(event.event)
            is ClubEvent.SetShownHere -> {
                val did = club?.basic?.did
                // One save at a time; a failure brings the earlier value back with what failed (clubs/club-feed).
                if (did != null && shownHere != null && !shownSetting.saving) {
                    error = null
                    shownSetting.save(event.show, UiError.Kind.SaveClubFeedChoice, { error = it }) { prefs.setShownIn(did, event.show) }
                }
            }
            is ClubEvent.SelectStatsSport -> statsSport = event.sport
            is ClubEvent.SelectStatsPeriod -> event.period?.let { statsPeriod = it }
            is ClubEvent.SelectRankBy -> chosenRankBy = event.rankBy
            ClubEvent.LoadMoreBoard -> board.loadMore()
            ClubEvent.RetryStats -> statsReload.retry()
            ClubEvent.RetryBoard -> board.retry()
            is ClubEvent.SetShownToNonMembers -> {
                val did = club?.basic?.did
                if (did != null && shownToNonMembers != null && !nonMembersSetting.saving) saveListing(did, event.shown)
            }
            is ClubEvent.AnswerListing -> {
                val did = club?.basic?.did
                askingListing = false
                if (did != null) {
                    flights.launch(AskedMark) { runSuspendCatching { listingAsks.markAsked(clubs.athlete, did) } }
                    if (event.show && !nonMembersSetting.saving) saveListing(did, true)
                }
            }
            is ClubEvent.SetListedHere -> {
                val did = club?.basic?.did
                if (did != null && listedHere != null && !listedSetting.saving) {
                    error = null
                    listedSetting.save(event.listed, UiError.Kind.SaveClubStatsChoice, { error = it }) {
                        prefs.setClubStatsHidden(did, !event.listed)
                        // The totals and the viewer's own place follow the choice when read again.
                        statsReload.retry()
                    }
                }
            }
            ClubEvent.LoadMoreThreads,
            ClubEvent.RetryThreads,
            is ClubEvent.OpenThread,
            ClubEvent.NewThread,
            ClubEvent.TurnOnDiscussions,
            ClubEvent.SignInAsClub,
            ClubEvent.LoadMoreEvents,
            ClubEvent.RetryEvents,
            is ClubEvent.OpenEvent,
            ClubEvent.NewEvent,
            ClubEvent.TurnOnEvents,
            is ClubEvent.OpenSeries,
            ClubEvent.CloseSeries,
            ClubEvent.LoadMoreSeries,
            is ClubEvent.OpenTrail,
            is ClubEvent.ChangeTrailStatus,
            is ClubEvent.PostForRace,
            ClubEvent.PostToSeveral,
            ClubEvent.RetryTrails,
            is ClubEvent.OpenGoal,
            is ClubEvent.JoinGoal,
            ClubEvent.NewGoal -> Unit
        }
    }
}

/** The one membership action in flight. */
private object ACT

/** The Show my activities here save in flight. */
private object ShownHereSave

/** The List me in this club's stats save in flight. */
private object ListedHereSave

/** The Show me to non-members save in flight. */
private object NonMembersSave

/** Remembering that the listing question was answered. */
private object AskedMark

private fun ClubStats.toContent() = ClubStatsContent(sport, period, total, sports.toImmutableList(), everCounted)
