package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.activityfile.TimeZones
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.rememberActivityListEventSink
import io.github.solcott.activitytracker.app.club.ClubEventScreen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.club.ClubStewardTexts
import io.github.solcott.activitytracker.app.goals.GoalGlance
import io.github.solcott.activitytracker.app.goals.GoalsScreen
import io.github.solcott.activitytracker.app.inbox.InboxScreen
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.links.ShareLinks
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.moderation.rememberRevealed
import io.github.solcott.activitytracker.app.posts.rememberPostEventSink
import io.github.solcott.activitytracker.app.posts.rememberQuoting
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberRetainedExtra
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.report.rememberReporting
import io.github.solcott.activitytracker.app.search.AthleteSearchScreen
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.segment.StarredSegmentsScreen
import io.github.solcott.activitytracker.app.settings.OrganizationSettingsScreen
import io.github.solcott.activitytracker.app.settings.SettingsScreen
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.AthleteWeek
import io.github.solcott.activitytracker.data.clubs.ClubModerationRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubTrailRepository
import io.github.solcott.activitytracker.data.clubs.RaceOptInRepository
import io.github.solcott.activitytracker.data.clubs.VouchRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feed.QuotePosts
import io.github.solcott.activitytracker.data.feedstate.withLikeOverrides
import io.github.solcott.activitytracker.data.feedstate.withQuoteOverrides
import io.github.solcott.activitytracker.data.feedstate.withRepostOverrides
import io.github.solcott.activitytracker.data.goals.GoalRepository
import io.github.solcott.activitytracker.data.invites.ActivityInvitesRepository
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.profile.FollowRequestsRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.segments.SegmentNames
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClubTrailKind
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import io.github.solcott.uistate.updated
import kotlin.time.Clock
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

@CircuitInject(ProfileScreen::class, SessionScope::class)
@Composable
@Suppress("CyclomaticComplexMethod") // One branch per profile event; each hands off to a helper or the navigator.
fun ProfilePresenter(
    screen: ProfileScreen,
    navigator: Navigator,
    profiles: ProfileRepository,
    feed: FeedRepository,
    activities: ActivityRepository,
    followRequests: FollowRequestsRepository,
    invites: ActivityInvitesRepository,
    blocks: BlockRepository,
    reports: ReportRepository,
    names: SegmentNames,
    quotes: QuotePosts,
    clubs: ClubRepository,
    clubModeration: ClubModerationRepository,
    goals: GoalRepository,
    routes: RouteRepository,
    unitsRepository: UnitsRepository,
    clubTrails: ClubTrailRepository,
    vouches: VouchRepository,
    races: RaceOptInRepository,
    clock: Clock,
    athleteWeek: AthleteWeek,
    shareLinks: ShareLinks,
): ProfileState {
    val reload = rememberReload()
    // The header drives the page. Retained, so coming back from an activity shows it at once; a retry reloads under it.
    val header =
        produceRetainedContentState<ProfileView?>(null, screen.actor, reload.key) {
            profiles.profileOutcome(screen.actor).map { outcome -> outcome.mapData(blocks::applyTo) }
        }
    // An action's answer, shown over the loaded profile until the next load answers, which the repositories lay the same changes over.
    var acted by remember(header.data) { mutableStateOf<ProfileView?>(null) }
    // The account's own brand looks to it as others see it: ordinary until an operator approves it (clubs/organization-accounts).
    val profile =
        (acted ?: header.data)?.let { shown ->
            shown.organization?.let { org ->
                if (OrganizationTexts.asOthersSeeIt(org) == null) shown.copy(organization = null) else shown
            } ?: shown
        }
    // The activities are cached under the athlete's DID, so a handle waits for the header to resolve it.
    val did = profile?.did?.value ?: screen.actor.takeIf { it.startsWith("did:") }
    val latestDid by rememberUpdatedState(did)
    val items = remember {
        snapshotFlow { latestDid }.filterNotNull().distinctUntilChanged()
    }
        .produceRetainedContentState<String, ImmutableList<ActivityView>>(persistentListOf(), reload.key) { author ->
            feed.authorOutcomes(author).map { outcome -> outcome.mapData { it.toImmutableList() } }
        }
    // Why an action failed; never a loading failure, which is [header]'s or [items]'.
    var error by remember { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val activityEvents = rememberActivityListEventSink(navigator, activities) { error = it }

    val viewerDid = profiles.did.value
    val isSelf = (did ?: screen.actor) == viewerDid
    val toggleBlockOrMute = { event: ProfileEvent ->
        flights.toggleBlockOrMute(
            event,
            profile.takeUnless { isSelf },
            blocks,
            onDone = {
                acted = it
                error = null
            },
        ) {
            error = it
        }
    }
    // The report sheet offers Block only while the viewer doesn't block them, so its block is the menu's Block, after the same
    // confirmation.
    val reporting =
        rememberReporting(reports) { _, _ -> if (profile?.viewer?.blocking == null) toggleBlockOrMute(ProfileEvent.ToggleBlock) }
    // Retained, so coming back from a segment shows the same list; the posts load only once Posts is chosen (feed/posts).
    var tab by rememberRetained { mutableStateOf(ProfileTab.Activities) }
    // A page with Posts alone (a brand's) shows them whatever was chosen.
    val tabsOffered = ProfileTexts.tabs(profile?.organization?.kind, profile?.organization?.vouched)
    val shownTab = tabsOffered.firstOrNull { it.tab == tab }?.tab ?: tabsOffered.first().tab
    val postsFor = did?.takeIf { shownTab == ProfileTab.Posts }
    val posts =
        rememberRetainedPaging(did.orEmpty(), reload.key, idOf = PostView::uri, enabled = postsFor != null) { cursor ->
            flow { postsFor?.let { emit(feed.authorPostsPage(Did(it), cursor)) } }
        }
    // An organization's members load once its members tab is chosen (clubs/delegated-verification).
    val membersOf = did?.takeIf { shownTab == ProfileTab.Members }
    val members =
        rememberRetainedPaging(did.orEmpty(), reload.key, idOf = { it.organization.did }, enabled = membersOf != null) { cursor ->
            flow { membersOf?.let { emit(vouches.vouchedPage(Did(it), cursor)) } }
        }
    // A race organizer's races load once Races is chosen, which its page opens on (clubs/organization-accounts).
    val racesOf = did?.takeIf { shownTab == ProfileTab.Races }
    val racesList =
        rememberRetainedPaging(did.orEmpty(), reload.key, idOf = { it.uri }, enabled = racesOf != null) { cursor ->
            flow { racesOf?.let { emit(races.racesPage(Did(it), cursor)) } }
        }
    val postChanges by names.changes.collectAsState()
    val localPosts by feed.localPosts.changes.collectAsState()
    // The viewer's like and repost toggles show at once on the pages already loaded (feed/posts, feed/reposts).
    val likeOverrides by feed.likeOverrides.collectAsState()
    val repostOverrides by feed.localReposts.overrides.collectAsState()
    val quoteOverrides by feed.localQuotes.overrides.collectAsState()
    val shownPosts =
        remember(posts.state, postChanges, localPosts, likeOverrides, repostOverrides, quoteOverrides) {
            posts.state.updated(PostView::uri) { items ->
                // The athlete's own quotes show first on their Posts until listed (feed/quote-posts); removed posts are left out.
                feed.localPosts.applyTo(items, includeNew = isSelf, at = localPosts).map {
                    names
                        .applyTo(it)
                        .withLikeOverrides(likeOverrides)
                        .withRepostOverrides(repostOverrides)
                        .withQuoteOverrides(quoteOverrides)
                }
            }
        }
    val quoting = rememberQuoting(quotes) { error = it }
    val postEvents = rememberPostEventSink(navigator, names, activities, reporting, quoting) { error = it }
    val approves = isSelf && profile?.followPolicy == FollowPolicy.APPROVE
    // Counted afresh each time the athlete's own profile shows, so answering requests and coming back updates it.
    // A failed read clears it rather than showing a count that may be stale.
    val requests =
        rememberRetainedExtra(enabled = approves, clearOnFailure = true) {
            runSuspendCatching { followRequests.followRequests() }.getOrNull()
        }
    // Counted afresh too, so answering invites and coming back updates it.
    val inviteCount =
        rememberRetainedExtra(enabled = isSelf, clearOnFailure = true) {
            runSuspendCatching { invites.incoming().pending.size }.getOrNull()
        } ?: 0
    val clubInviteCount =
        rememberRetainedExtra(enabled = isSelf, clearOnFailure = true) { runSuspendCatching { clubs.inbox().pending.size }.getOrNull() }
            ?: 0
    val clubReportCount =
        rememberRetainedExtra(enabled = isSelf, clearOnFailure = true) {
            runSuspendCatching { clubModeration.waiting().sumOf { it.open } }.getOrNull()
        } ?: 0
    // Who may see each of the athlete's own details, for the About card's marks: read from their tier spaces, only on their own profile,
    // and afresh each time it shows, so coming back from edit profile shows what was saved. Kept while it reloads, so marks don't flicker;
    // a session without the spaces' grant, or a failed read, leaves the details unmarked.
    // An earlier read's marks may no longer be true (an edit since), so a failed read clears them rather than leaving stale ones.
    val ownVisibility =
        rememberRetainedExtra(reload.key, enabled = isSelf, clearOnFailure = true) {
            runSuspendCatching { profiles.ownProfile() }.getOrNull()?.let { own -> own.visibility.takeUnless { own.needsSignIn } }
        }
    // The goals this viewer may see (the AppView filters by each goal's visibility); best effort, so a failure shows no card.
    val goalChanges by goals.changes.collectAsState()
    val units by unitsRepository.units.collectAsState()
    val shownGoals by
        produceState(emptyList<GoalView>(), did, reload.key, goalChanges) {
            value = did?.let { runSuspendCatching { goals.goals(it) }.getOrNull() } ?: value
        }
    val glance = GoalGlance(shownGoals.toImmutableList(), isOwn = isSelf, today = goals.today(), units = units)
    // The pyramids of the last 12 months this viewer may see, for the Climbing card (climbing/route-ticks); best effort, so a failure
    // keeps the last card, or shows none before one; retained, so coming back shows it at once.
    val climbing = rememberRetainedExtra(did, reload.key) { did?.let { runSuspendCatching { routes.pyramids(it) }.getOrNull() } }.orEmpty()

    // An organization's latest trail updates, from the club it posts through (clubs/organization-accounts). A failed read (the club not
    // yet an approved steward, say) shows none rather than an error: the page is the organization's either way.
    val linkedClub = profile?.organization?.club?.did
    val organizationUpdates =
        rememberRetainedExtra(linkedClub, reload.key, enabled = linkedClub != null, clearOnFailure = true) {
            linkedClub?.let { club ->
                runSuspendCatching { clubTrails.latestUpdates(club, LATEST_UPDATES) }
                    .getOrNull()
                    ?.let { trails -> trails.map { ClubStewardTexts.row(it, clock.now(), TimeZones.device()) } }
            }
        }
    // On the organization's own page, the name of the club its record names while that club doesn't name it back: one the athlete owns or
    // administers, as Settings → Organization only offers those. Best effort; the notice says "Your club" without it.
    val claimed = profile?.organization?.clubClaimed?.takeIf { isSelf }
    val claimedClubName =
        rememberRetainedExtra(claimed, reload.key, enabled = claimed != null, clearOnFailure = true) {
            claimed
                ?.let { did -> runSuspendCatching { clubs.myClubs() }.getOrNull()?.firstOrNull { it.did == did } }
                ?.let { it.displayName.ifBlank { it.handle.value } }
        }
    // The athlete's own week for the web sky (ui/web-shell); never the viewer's on someone else's profile.
    val week by athleteWeek.week.collectAsState()
    return ProfileState(
        content = header.mapContent { profile },
        activities = items,
        isSelf = isSelf,
        viewerDid = viewerDid,
        followPending = flights.isRunning(ProfileEvent.ToggleFollow),
        blocking = profile.blockedBy(isSelf),
        blockedOnBluesky = profile.blockedOnBluesky(isSelf),
        muting = profile.mutedBy(isSelf),
        followRequestCount = requests?.pending?.size,
        moreFollowRequests = requests?.truncated == true,
        activityInviteCount = inviteCount,
        clubInviteCount = clubInviteCount,
        clubReportCount = clubReportCount,
        ownVisibility = ownVisibility.takeIf { isSelf },
        week = week.takeIf { isSelf },
        error = error,
        reporting = reporting,
        revealed = rememberRevealed(),
        tab = tab,
        posts = shownPosts,
        members = members.state,
        races = racesList.state,
        quote = quoting.fields,
        goals = glance,
        climbing = climbing.toImmutableList(),
        organizationUpdates = organizationUpdates.orEmpty().toImmutableList(),
        organizationUpdatesLoaded = linkedClub == null || organizationUpdates != null,
        claimedClubName = claimedClubName,
        // Share on every profile, the viewer's own included (ui/share-link).
        shareLink = did?.let { shareLinks.of(ProfileScreen(it)) },
    ) { event ->
        when (event) {
            ProfileEvent.Back -> {
                navigator.pop()
            }

            // Only a profile shared signed out offers sign-in.
            is ProfileEvent.AskSignIn -> Unit

            ProfileEvent.OpenGoals -> did?.let { navigator.goTo(GoalsScreen(it)) }

            is ProfileEvent.OpenGoal -> navigator.goTo(glance.screenFor(event.uri))

            ProfileEvent.OpenClimbing -> did?.let { navigator.goTo(ClimbingPyramidScreen(it, profile?.shownName)) }

            is ProfileEvent.Activity -> {
                activityEvents(event.event)
            }

            is ProfileEvent.SelectTab -> {
                tab = event.tab
            }

            ProfileEvent.BringInAll -> {
                navigator.goTo(ImportActivityScreen(bringInAll = true))
            }

            is ProfileEvent.Post -> {
                postEvents(event.event)
            }

            ProfileEvent.LoadMoreMembers -> {
                members.loadMore()
            }

            ProfileEvent.RetryMembers -> {
                members.retry()
            }

            is ProfileEvent.OpenRace -> {
                AtUri(event.uri).let { uri -> uri.rkey?.let { navigator.goTo(ClubEventScreen(uri.authority, it)) } }
            }

            ProfileEvent.LoadMoreRaces -> {
                racesList.loadMore()
            }

            ProfileEvent.RetryRaces -> {
                racesList.retry()
            }

            is ProfileEvent.OpenOrganization -> {
                navigator.goTo(if (event.isClub) ClubScreen(event.did) else ProfileScreen(event.did))
            }

            ProfileEvent.LoadMorePosts -> {
                posts.loadMore()
            }

            ProfileEvent.RetryPosts -> {
                posts.retry()
            }

            ProfileEvent.ToggleFollow -> {
                val current = profile
                if (current != null) {
                    flights.launchAction(ProfileEvent.ToggleFollow, UiError.Kind.UpdateFollow, onError = { error = it }) {
                        acted = if (current.viewer?.following == null) profiles.follow(current) else profiles.unfollow(current)
                        error = null
                    }
                }
            }

            ProfileEvent.ToggleBlock,
            ProfileEvent.ToggleMute -> {
                toggleBlockOrMute(event)
            }

            ProfileEvent.OpenFollowers -> {
                navigator.goTo(FollowListScreen(did ?: screen.actor, FollowListKind.Followers))
            }

            ProfileEvent.OpenFollowing -> {
                navigator.goTo(FollowListScreen(did ?: screen.actor, FollowListKind.Following))
            }

            ProfileEvent.OpenInbox -> {
                if (isSelf) navigator.goTo(InboxScreen)
            }

            ProfileEvent.OpenFindAthletes -> {
                navigator.goTo(AthleteSearchScreen)
            }

            ProfileEvent.OpenSettings -> {
                navigator.goTo(SettingsScreen)
            }

            ProfileEvent.OpenOrganizationSettings -> {
                if (isSelf) navigator.goTo(OrganizationSettingsScreen)
            }

            is ProfileEvent.OpenClub -> {
                navigator.goTo(ClubScreen(event.did))
            }

            is ProfileEvent.OpenTrail -> {
                navigator.goTo(if (event.row.kind == ClubTrailKind.PATH) PathScreen(event.row.uri) else SegmentScreen(event.row.uri))
            }

            ProfileEvent.OpenStarredSegments -> {
                if (isSelf) navigator.goTo(StarredSegmentsScreen)
            }

            ProfileEvent.EditProfile -> {
                navigator.goTo(EditProfileScreen)
            }

            ProfileEvent.Retry -> {
                reload.retry()
            }
        }
    }
}

/**
 * Blocks or unblocks ([ProfileEvent.ToggleBlock]), or mutes or unmutes, [current]'s athlete (nothing for none, or the athlete's own), and
 * hands [onDone] the profile as it now shows ([BlockRepository.applyTo]); a failure goes to [onError], a session that can't write there
 * asked to sign in again.
 */
private fun SingleFlight.toggleBlockOrMute(
    event: ProfileEvent,
    current: ProfileView?,
    blocks: BlockRepository,
    onDone: (ProfileView) -> Unit,
    onError: (UiError) -> Unit,
) {
    val block = event == ProfileEvent.ToggleBlock
    // Nothing here can remove a Bluesky block, so a block held only by one stays.
    if (current == null || (block && current.blockedOnBluesky(isSelf = false))) return
    launchAction(event, if (block) UiError.Kind.UpdateBlock else UiError.Kind.UpdateMute, onError) {
        if (block) blocks.setBlocked(current.did, current.viewer?.blocking == null)
        else blocks.setMuted(current.did, current.viewer?.muting == null)
        onDone(blocks.applyTo(current))
    }
}

/** Whether the viewer blocks this athlete; never on their own profile. */
private fun ProfileView?.blockedBy(isSelf: Boolean): Boolean = !isSelf && this?.viewer?.blocking != null

/** Whether the viewer's only block of this athlete is an `app.bsky.graph.block` (`viewer.blocking` names the app's one first). */
private fun ProfileView?.blockedOnBluesky(isSelf: Boolean): Boolean =
    blockedBy(isSelf) && this?.viewer?.blocking?.collection == Nsid.BSKY_GRAPH_BLOCK

/** Whether the viewer mutes this athlete; never on their own profile. */
private fun ProfileView?.mutedBy(isSelf: Boolean): Boolean = !isSelf && this?.viewer?.muting != null

/** How many of an organization's latest trail updates its page shows. */
private const val LATEST_UPDATES = 5
