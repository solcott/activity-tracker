package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.boards.BoardChoice
import io.github.solcott.activitytracker.app.calendar.WeekDay
import io.github.solcott.activitytracker.app.identity.IdentityMarks
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.moderation.Revealed
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubOwnPlace
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubStatsPeriod
import io.github.solcott.activitytracker.lexicon.app.ClubStatsTotal
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.UpcomingClubEvent
import io.github.solcott.activitytracker.lexicon.app.VouchedOrganization
import io.github.solcott.activitytracker.lexicon.app.rankings
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.hasAnswer
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.pagedStateOf
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate

// Clubs (clubs/club-page): the Clubs tab and a club's page. Their text is chosen in ClubTexts, for the shared and the native UI.

/** The Clubs tab's root: the athlete's clubs. */
@CircuitSerializable(SessionScope::class) data object ClubsHomeScreen : Screen

/** The Clubs tab's two views, switched by tabs (iOS: a segmented control) (design D1 of redesign-clubs-home). */
enum class ClubsView {
    /** The invite row, Coming up, the athlete's clubs and requests, Create club. */
    Yours,

    /** Club search in the tab ([ClubDiscoverSubScreen]). */
    Discover,
}

/** What the Clubs tab's Your clubs view lists: the athlete's clubs, their pending invites, and the clubs they asked to join. */
@Immutable
data class ClubsHomeContent(
    val clubs: ImmutableList<ClubViewBasic> = persistentListOf(),
    val invites: ImmutableList<ClubInvite> = persistentListOf(),
    /** Clubs the athlete asked to join and isn't in yet, listed after their own, marked Pending. */
    val requested: ImmutableList<ClubViewBasic> = persistentListOf(),
)

@Immutable
data class ClubsHomeState(
    /** The athlete's own clubs, loaded (ui/content-loading); invites and requests fill in beside them, and a failure there hides them. */
    val content: ContentState<ClubsHomeContent> = ContentState(ClubsHomeContent()),
    /** Whether the session predates clubs (spaces/client-protocol): Create is hidden and the tab offers to sign in again. */
    val needsSignIn: Boolean = false,
    /** The view shown: Your clubs for an athlete with any club, request or invite, else Discover, then whichever they choose. */
    val view: ClubsView = ClubsView.Yours,
    /** Club search, drawn as the Discover view. */
    val discover: ClubDiscoverSubScreen = ClubDiscoverSubScreen(),
    /**
     * Whether the search field should take the focus, after the bar's search: the UI focuses it, then sends [ClubsHomeEvent.SearchFocused].
     */
    val focusSearch: Boolean = false,
    /**
     * Coming up across the athlete's clubs (add-club-events, design D4): at most three, soonest first, above Your clubs; empty hides it,
     * and so does a failure, which never holds up the clubs.
     */
    val comingUp: ImmutableList<UpcomingClubEvent> = persistentListOf(),
    val eventSink: (ClubsHomeEvent) -> Unit = {},
) : CircuitUiState {
    /** What opening a Coming up card sends; it also names `UpcomingClubEvent`, which Swift has no type for while only a list holds it. */
    fun openEvent(upcoming: UpcomingClubEvent): ClubsHomeEvent = ClubsHomeEvent.OpenEvent(upcoming.event.uri.value)

    /** Sign in again, over the tab's lists, for a session that predates clubs; null for one that doesn't. */
    val signInNotice: SignInAgainNotice?
        get() = SignInAgainNotice.of(null, needsSignIn, UiError.Kind.ClubSignInAgain)

    /** Whether Create club is offered: not to a session that must sign in again first. */
    val canCreate: Boolean
        get() = !needsSignIn

    /** The listed clubs, typed for Swift (a `ContentState`'s data reaches it erased). */
    val clubs: ImmutableList<ClubViewBasic>
        get() = content.data.clubs

    /** The clubs asked to join, typed for Swift. */
    val requested: ImmutableList<ClubViewBasic>
        get() = content.data.requested

    /** "Your clubs (4)": the heading over the athlete's clubs and requests, or null with neither. */
    val yoursHeading: AppText?
        get() = (clubs.size + requested.size).takeIf { it > 0 }?.let { AppText.named("clubs_yours_count", AppText.whole(it)) }

    /** The clubs whose invites wait, typed for Swift: the one, or the first three for the overlapped avatars (design D3). */
    val inviteClubs: ImmutableList<ClubViewBasic>
        get() = content.data.invites.take(INVITE_AVATARS).map { it.club }.toImmutableList()

    /** The invite row's title: the club's name for one invite, "3 club invites" for several; null with none waiting. */
    val inviteTitle: AppText?
        get() =
            when (val count = content.data.invites.size) {
                0 -> null
                1 -> AppText.written(content.data.invites.single().club.displayName)
                else -> AppText.count("clubs_invite_count", count)
            }

    /** The line under one invite's club: its sports and member count; none for several. */
    val inviteLine: AppText?
        get() = content.data.invites.singleOrNull()?.let { ClubRowTexts.sportsAndMembers(it.club) }

    /** What the invite row reads as (design D9): "Invite from Sandy Trail Runners, View" or "3 club invites, View". */
    val inviteLabel: AppText?
        get() {
            val title = inviteTitle ?: return null
            val lead = content.data.invites.singleOrNull()?.let { AppText.named("clubs_invite_from", title) } ?: title
            return AppText.joined(listOf(lead, inviteView))
        }

    /** The invite row's one filled action. */
    val inviteView: AppText
        get() = AppText.named("clubs_invite_view")

    /**
     * With no clubs, no requests and no invites: the tab opens on Discover under a notice on what clubs are, and Your clubs shows the same
     * line and Create club (design D6). False until the clubs have loaded, so a first load or its failure doesn't call the athlete new.
     */
    val isNew: Boolean
        get() = content.hasLoaded && content.data.clubs.isEmpty() && content.data.invites.isEmpty() && content.data.requested.isEmpty()

    /** The views' labels, in the order they are listed. */
    val viewLabels: ImmutableList<AppText>
        get() = ClubsView.entries.map(::viewLabel).toImmutableList()

    /** A view's label. */
    fun viewLabel(view: ClubsView): AppText =
        when (view) {
            ClubsView.Yours -> AppText.named("clubs_yours")
            ClubsView.Discover -> AppText.named("clubs_view_discover")
        }

    private companion object {
        const val INVITE_AVATARS = 3
    }
}

sealed interface ClubsHomeEvent {
    /** Opens [club]'s page. */
    data class Open(val club: String) : ClubsHomeEvent

    /** Opens the Inbox, where invites are answered (design D3). */
    data object OpenInvites : ClubsHomeEvent

    /** Opens a Coming up event's page, by its AT-URI. */
    data class OpenEvent(val uri: String) : ClubsHomeEvent

    /** The bar's search: switches to Discover and asks for the field's focus. */
    data object Search : ClubsHomeEvent

    /** The field took the focus [ClubsHomeState.focusSearch] asked for. */
    data object SearchFocused : ClubsHomeEvent

    /** Shows [view], kept while the session lasts. */
    data class ViewChosen(val view: ClubsView) : ClubsHomeEvent

    data object Create : ClubsHomeEvent

    data object Retry : ClubsHomeEvent

    data object SignInAgain : ClubsHomeEvent
}

/** A club's page. [club] is its DID or handle; [tab] the one to open on, or null for a member's Feed and anyone else's About. */
@CircuitSerializable(SessionScope::class) data class ClubScreen(val club: String, val tab: ClubTab? = null) : Screen

/** The club page's one main action, set by the viewer's membership (clubs/club-page, design D9). */
enum class ClubAction {
    /** An `open` club: Join. */
    Join,

    /** An `approval` club: Request to join. */
    Request,

    /** Asked to join, unanswered: Requested, with Cancel. */
    Requested,

    /** An `invite` club (or a policy the app doesn't know) and no invite: a muted "Invite only" note, no button. */
    InviteOnly,

    /** Holding the club's invite: Accept invite and Decline. */
    Invited,

    /**
     * Join, Request or Accept invite, in a session that predates clubs (spaces/client-protocol): why it can't, with Sign in again, in their
     * place.
     */
    SignInAgain,

    /** A member: the Member menu with Leave, and Manage club for owners, admins and moderators. */
    Member,

    /** Banned by the club (clubs/club-moderation): a muted note, and neither Join nor Leave. */
    Banned,
}

/**
 * The club page's views (clubs/club-feed, clubs/club-events, clubs/club-discussions, clubs/club-stats): its members' activities, its
 * events, its members' threads, the club's totals and leaderboard, and About with its rules and members.
 */
enum class ClubTab {
    Feed,
    Events,
    /** An approved steward's trails (clubs/trail-stewards), shown to everyone. */
    Trails,

    /** A club organization's vouches, named by their relation (clubs/delegated-verification), shown to everyone while it has any. */
    Members,
    Discussions,
    Stats,
    About,
}

/** A club's totals for one club sport and period, as loaded (clubs/club-stats). */
@Immutable
data class ClubStatsContent(
    val sport: String,
    val period: String,
    val total: ClubStatsTotal,
    /** The club sports with activity in [period], busiest first. */
    val sports: ImmutableList<String>,
    /** Whether the club has ever had an activity count; with none, the view says so instead of its chips and board. */
    val everCounted: Boolean,
)

@Immutable
data class ClubState(
    val club: String,
    /** The club as the viewer may see it, loaded (ui/content-loading); null until it is. */
    val content: ContentState<ClubView?> = ContentState(null),
    /** The first members, owners and admins first; empty while loading, or when the club doesn't show them to the viewer. */
    val members: ImmutableList<ClubMemberView> = persistentListOf(),
    /** The organizations a club organization vouches for, loaded once its members tab is chosen (clubs/delegated-verification). */
    val organizations: PagedState<VouchedOrganization, Unit> = pagedStateOf(),
    /** Whether this account asked to join and hasn't heard back. */
    val requested: Boolean = false,
    /** The viewer's invite from this club, when they hold one. */
    val invite: ClubInvite? = null,
    /** Whether the viewer is in the club since joining or leaving here, or null to go by what the AppView says. */
    val joined: Boolean? = null,
    /** Whether a join, request, cancel, answer or leave is on its way. */
    val acting: Boolean = false,
    /** Why the last of those failed, until dismissed. */
    val error: UiError? = null,
    /** Whether the session predates clubs (spaces/client-protocol), so joining, accepting and inviting wait for signing in again. */
    val needsSignIn: Boolean = false,
    /** The tab the viewer picked on this page, or null for the one they land on (Feed for members, About for anyone else). */
    val chosenTab: ClubTab? = null,
    /** The members' activities the viewer may see, newest started first (clubs/club-feed); loaded only while Feed is shown. */
    val feed: PagedState<ActivityView, Unit> = pagedStateOf(),
    /** The signed-in athlete, so the feed leaves likes off their own activities. */
    val viewerDid: String = "",
    /** Labeled photos the viewer revealed in the feed. */
    val revealed: Revealed = Revealed(),
    /**
     * Whether this club's feed shows the viewer's activities (the Member menu's Show my activities here), or null when it isn't offered:
     * not a member, or their choices can't be read or written now.
     */
    val shownHere: Boolean? = null,
    /** The club's totals for the chosen sport and period (clubs/club-stats); loaded only while Stats is shown. */
    val stats: ContentState<ClubStatsContent?> = ContentState(null),
    /** The leaderboard for the shown sport, period and ranking, with the viewer's own place as its meta (null for a non-member). */
    val board: PagedState<ClubLeaderEntry, ClubOwnPlace?> = pagedStateOf(),
    /** The chosen `ClubStatsPeriod`. */
    val statsPeriod: String = ClubStatsPeriod.THIS_WEEK,
    /** The chosen `ClubRankBy`, or null for the sport's default. */
    val chosenRankBy: String? = null,
    /**
     * Whether this club's stats list the viewer (the Member menu's List me in this club's stats), or null when it isn't offered: not a
     * member, or their choices can't be read or written now.
     */
    val listedHere: Boolean? = null,
    /** Whether the viewer left every club's stats, so this club's choice can't list them. */
    val statsHiddenEverywhere: Boolean = false,
    /**
     * The club's threads (clubs/club-discussions), pinned first, then by last activity; loaded while discussions are on and the viewer may
     * read them, on any tab, since the Discussions control counts what's new.
     */
    val threads: PagedState<ClubThreadView, Unit> = pagedStateOf(),
    /** Whether the club has its discussion space, or null until known. */
    val discussionsOn: Boolean? = null,
    /** Whether the session may write into discussion spaces; else New thread asks the athlete to sign in again. */
    val canWriteDiscussions: Boolean = true,
    /** How many of the first page's threads have moved since the viewer last opened Discussions on this device; 0 once they open them. */
    val unread: Int = 0,
    /** The listed threads whose rows are marked new: moved since the visit before this one, by URI. */
    val newThreads: ImmutableList<String> = persistentListOf(),
    /** Whether Turn on discussions is on its way. */
    val turningOn: Boolean = false,
    /**
     * Whether turning discussions on waits for the admin to sign in as the club again: their session as it predates discussions, or there
     * is none on this device. It turns them on once they have.
     */
    val turnOnNeedsClubSignIn: Boolean = false,
    /** Whether the sign-in as the club is on its way. */
    val signingInAsClub: Boolean = false,
    /** The New thread sheet, or null while it's closed. */
    val compose: ClubThreadDraft? = null,
    /** The club's upcoming events, each series once at its next date (clubs/club-events); loaded only while Events is shown. */
    val events: PagedState<ClubEventView, Unit> = pagedStateOf(),
    /** The club's past events, newest first, each date its own; loaded only while Events is shown, once upcoming has ended. */
    val pastEvents: PagedState<ClubEventView, Unit> = pagedStateOf(),
    /** Whether the club has its events space, or null until known. */
    val eventsOn: Boolean? = null,
    /**
     * Whether the viewer may write the club's events: an owner, admin or moderator. New event signs them in as the club first if need be.
     */
    val canCreateEvent: Boolean = false,
    /** Whether Turn on events is on its way. */
    val turningOnEvents: Boolean = false,
    /**
     * Whether New event or turning events on waits for the organiser to sign in as the club again: their session as it predates events, or
     * there is none on this device.
     */
    val eventsNeedClubSignIn: Boolean = false,
    /** The series whose dates are listed over the Events tab ("7 more dates"), or null while that list is closed. */
    val openSeries: ClubEventView? = null,
    /** [openSeries]' dates, cancelled ones included, soonest first. */
    val seriesDates: PagedState<ClubEventView, Unit> = pagedStateOf(),
    /**
     * Whether non-members see the viewer in this club's member list (the Member menu's Show me to non-members), or null when it isn't
     * offered: not a member, the club doesn't show its members, or their choices can't be read or written now.
     */
    val shownToNonMembers: Boolean? = null,
    /** The one question asked on first being a member of a club that shows its members: may non-members see you? */
    val askingListing: Boolean = false,
    /** Whether the club's rules are up before joining, with Agree and join (clubs/club-moderation). */
    val rulesOpen: Boolean = false,
    /** This week at the club (design D3), read for members only; null until known or for anyone else. */
    val week: ClubWeek? = null,
    /** A Public club's goals in progress for a signed-in non-member (goals/club-goals), a card each; empty for members and anyone else. */
    val visitorGoals: ImmutableList<ClubGoalView> = persistentListOf(),
    /** The club goals joined from this page, by URI, shown as Joined until the AppView says so. */
    val joinedGoals: ImmutableList<String> = persistentListOf(),
    /** The viewer's day, which sets where even pace stands on a visitor's goal card; null until known. */
    val today: LocalDate? = null,
    /** Whether About lists every member the club shows the viewer rather than the first eight. */
    val allMembersShown: Boolean = false,
    /** The trails a steward club looks after, closed then open (clubs/trail-stewards); loaded only while Our trails is shown. */
    val trails: ContentState<ClubTrailGroups> = ContentState(ClubTrailGroups()),
    /** Whether the viewer may post the club's trail updates: an owner, admin or steward of an approved steward. */
    val canPostTrails: Boolean = false,
    /** The status sheet, while it's open. */
    val statusSheet: TrailStatusSheet? = null,
    val eventSink: (ClubEvent) -> Unit = {},
) : CircuitUiState {
    /** Whether the club is an approved steward now, which offers Our trails to everyone (clubs/trail-stewards). */
    val isSteward: Boolean
        get() = ClubStewardTexts.isActive(content.data?.stewardship)

    /**
     * Whether Our trails is offered: to everyone for an approved steward, and to the organizers of a race organizer's club, whose approved
     * course grants list their races' courses there (segments/trail-updates).
     */
    val offersTrails: Boolean
        get() = isSteward || content.data?.basic?.let(ClubStewardTexts::listsRaces) == true

    /** "Steward of 14 trails" in the header, for an approved steward; null otherwise. */
    val stewardBadge: AppText?
        get() = ClubStewardTexts.badge(content.data?.stewardship)

    /** The club's verified domain, shown as its badge beside its handle; null without one. */
    val domain: String?
        get() = content.data?.basic?.domain?.value

    /** The club's class beside its domain ("Government"), while its domain verifies (clubs/organization-accounts); null for none. */
    val organizationClass: String?
        get() = content.data?.basic?.organizationClass

    /** "Staff of Salt Lake County", for a club linked to an organization account (clubs/organization-accounts); null otherwise. */
    val staffOf: AppText?
        get() = content.data?.basic?.staffOf?.let(OrganizationTexts::staffOf)

    /** The domain of the organization the club is staff for, shown as its badge beside [staffOf]; null without one. */
    val staffOfDomain: String?
        get() = content.data?.basic?.staffOf?.domain?.value

    /** The class of the organization the club is staff for, beside [staffOfDomain]. */
    val staffOfClass: String?
        get() = content.data?.basic?.staffOf?.organizationClass

    /** What opens the organization the club is staff for, from its [staffOf] line: its profile, as a member's does; null without one. */
    val openStaffOf: ClubEvent?
        get() = content.data?.basic?.staffOf?.let { ClubEvent.OpenMember(it.did.value) }

    /** Our trails' groups, typed for Swift. */
    val trailGroups: ClubTrailGroups
        get() = trails.data

    /** The loaded club, typed for Swift. */
    val view: ClubView?
        get() = content.data

    /**
     * The header's "Verified by" or paused chip and its Name reserved chip (identity/outside-verifications, identity/reserved-names). The
     * AppView sends a paused verification only to the club's managers.
     */
    val identityMarks: IdentityMarks
        get() = content.data?.basic?.let { IdentityMarks.of(it.verifiedBy, it.verificationPaused, it.nameReserved) } ?: IdentityMarks()

    /** What the club says about itself, with its mentions; a getter, since Swift export drops a member named `description`. */
    val about: MentionText?
        get() =
            content.data?.let { club -> club.description?.takeIf { it.isNotBlank() }?.let { MentionText.of(it, club.descriptionFacets) } }

    /** Its rules, typed for Swift; empty when the viewer may not read them. */
    val rules: ImmutableList<ClubRuleView>
        get() = content.data?.rules.orEmpty().toImmutableList()

    /** The header's cover photo (clubs/club-page), or null for a club without one, whose header shows its ridge. */
    val cover: String?
        get() = content.data?.cover?.takeIf { it.isNotBlank() }

    /** The home area's map on About, or null for a club without one. */
    val homeArea: RouteMap?
        get() = content.data?.homeArea?.let(ClubHomeArea::map)

    /** [homeArea]'s box as the shared map draws it: an encoded polyline. */
    val homeAreaLine: String?
        get() = content.data?.homeArea?.let(ClubHomeArea::outline)

    /**
     * Whether the sun stands over the ridge: one of the club's events that isn't cancelled is on the member's today. Never for a viewer who
     * isn't a member, whose week isn't read.
     */
    val eventToday: Boolean
        get() = isMember && week?.let { it.eventsKnown && it.eventsOn(it.today).isNotEmpty() } == true

    /** What the page says instead of a club the AppView can't read in full, or null for a club it can. */
    val accessNote: AppText?
        get() = content.data?.let { ClubTexts.accessNote(it.basic) }

    /** Whether the viewer is a member: admitted by the club, whether or not their confirmation is written yet. */
    val isMember: Boolean
        get() = joined ?: content.data?.basic?.viewer?.let { it.member || it.unconfirmed == true } ?: false

    /** The page's main action, or null until the club loads. */
    /** The rules sheet's button: Agree and join, or Agree and request for a club that approves members (clubs/club-moderation). */
    val rulesAgree: AppText
        get() = if (action == ClubAction.Request) ClubModerationTexts.agreeAndRequest else ClubModerationTexts.agreeAndJoin

    val action: ClubAction?
        get() {
            val club = content.data?.basic ?: return null
            return when {
                club.viewer?.banned == true && joined != true -> ClubAction.Banned
                isMember -> ClubAction.Member
                needsSignIn && (invite != null || club.joinPolicy == JoinPolicy.OPEN || club.joinPolicy == JoinPolicy.APPROVAL) ->
                    ClubAction.SignInAgain
                invite != null -> ClubAction.Invited
                requested -> ClubAction.Requested
                club.joinPolicy == JoinPolicy.OPEN -> ClubAction.Join
                club.joinPolicy == JoinPolicy.APPROVAL -> ClubAction.Request
                else -> ClubAction.InviteOnly
            }
        }

    /**
     * The viewer's role badge in the header (Owner, Admin, Moderator), or null: none once they've left here, though the AppView may still
     * list them until it catches up.
     */
    val viewerRole: AppText?
        get() = content.data?.basic?.takeIf { joined != false }?.let { ClubTexts.role(it) }

    /** "37 members", counting the viewer's own join or leave from this page, which the AppView's count shows only once it catches up. */
    val membersText: AppText?
        get() {
            val club = content.data?.basic ?: return null
            val served = club.viewer?.let { it.member || it.unconfirmed == true } ?: false
            val count =
                when {
                    joined == true && !served -> club.memberCount + 1
                    joined == false && served -> (club.memberCount - 1).coerceAtLeast(0)
                    else -> club.memberCount
                }
            return AppText.count("club_members", count)
        }

    /** Whether the Member menu offers Invite people and Manage club: to owners, admins and moderators. */
    val canManage: Boolean
        get() = isMember && content.data?.basic?.viewer?.roles.orEmpty().any { it in ClubRole.MANAGERS }

    /** Whether the Member menu offers Invite people: to managers, in a session that doesn't predate clubs. */
    val canInvite: Boolean
        get() = canManage && !needsSignIn

    /** What [ClubAction.SignInAgain] shows in place of the action; null for any other action. */
    val signInNotice: SignInAgainNotice?
        get() = SignInAgainNotice.of(null, action == ClubAction.SignInAgain, UiError.Kind.ClubSignInAgain)

    /**
     * Whether the viewer may read the club's feed: the AppView reads the club in full, and they're a member or it lists its members to
     * anyone.
     */
    val canReadFeed: Boolean
        get() {
            val club = content.data ?: return false
            return club.basic.access == ClubAccess.FULL && (isMember || club.memberListVisibility == ClubMemberListVisibility.ANYONE)
        }

    /**
     * Whether the viewer may read the club's discussions (clubs/club-discussions): the AppView reads the club in full and they're a
     * confirmed member, since a non-member shown its listed members reads its feed alone.
     */
    val canReadDiscussions: Boolean
        get() = isMember && content.data?.basic?.access == ClubAccess.FULL

    /**
     * Whether the viewer may see the club's events (clubs/club-events): the AppView reads the club in full, and they're a member or it's a
     * Public club, whose non-members see its events without who's coming.
     */
    val canReadEvents: Boolean
        get() {
            val club = content.data?.basic ?: return false
            return club.access == ClubAccess.FULL && (isMember || club.visibility == ClubVisibility.PUBLIC)
        }

    /** Whether Events offers Turn on events: the club has no events space, to its owners and admins. */
    val canTurnOnEvents: Boolean
        get() = eventsOn == false && isOwnerOrAdmin

    /** Whether Events offers New event: to organisers, once events are on. */
    val offersNewEvent: Boolean
        get() = canCreateEvent && eventsOn == true

    /** What Events says in place of its list, or null while it lists events. */
    val eventsNote: AppText?
        get() =
            when {
                eventsOn != false -> null
                canTurnOnEvents -> ClubEventTexts.turnOnNote
                else -> ClubEventTexts.off
            }

    /** The upcoming events loaded, a copy Swift can read. */
    val eventItems: List<ClubEventView>
        get() = events.items.toList()

    /** Whether Past shows under Upcoming: once every upcoming event has loaded. */
    val showsPastEvents: Boolean
        get() = events.endReached

    /** Whether Past has answered with nothing: "No past events". */
    val pastEventsEmpty: Boolean
        get() = pastEvents.hasAnswer && pastEvents.endReached && pastEvents.items.isEmpty()

    /** The past events loaded, a copy Swift can read. */
    val pastEventItems: List<ClubEventView>
        get() = pastEvents.items.toList()

    /** The open series' dates loaded, a copy Swift can read. */
    val seriesDateItems: List<ClubEventView>
        get() = seriesDates.items.toList()

    /** The control's label for [tab], Discussions with its [unread] count. */
    fun tabLabel(tab: ClubTab): AppText =
        view?.vouched?.takeIf { tab == ClubTab.Members }?.let(VouchTexts::tab) ?: ClubPageTexts.tab(tab, unread)

    /** Whether the club's counted vouches cover any organization, so its members tab shows (clubs/delegated-verification). */
    val vouchesAny: Boolean
        get() = (view?.vouched?.count ?: 0) > 0

    /** Whether [tab] is offered, asked per tab since a list of enums can't reach Swift. */
    fun offers(tab: ClubTab): Boolean = tab in tabs

    /** Whether the member has joined [goal], here or before. */
    fun isJoined(goal: ClubGoalView): Boolean = goal.viewer?.joinedGoal != null || goal.uri.value in joinedGoals

    /** Whether the Member menu offers New club goal: to owners and admins (goals/club-goals). */
    val offersNewGoal: Boolean
        get() = isOwnerOrAdmin

    /** Whether the viewer is an owner or admin, who turn discussions on and pin threads. */
    val isOwnerOrAdmin: Boolean
        get() = isMember && content.data?.basic?.viewer?.roles.orEmpty().any { it == ClubRole.OWNER || it == ClubRole.ADMIN }

    /** Whether Discussions offers "Turn on discussions": the club has no discussion space, to its owners and admins. */
    val canTurnOn: Boolean
        get() = discussionsOn == false && isOwnerOrAdmin

    /** Whether Discussions offers New thread: to members, once discussions are on. */
    val canPost: Boolean
        get() = isMember && discussionsOn == true

    /** How [thread]'s row shows in the list (clubs/club-moderation): taken down as a placeholder, hidden collapsed. */
    fun threadShown(thread: ClubThreadView): ClubThreadShown = ClubLabels.shown(thread, viewerDid)

    /** The threads loaded, a copy Swift can read. */
    val threadItems: List<ClubThreadView>
        get() = threads.items.toList()

    /** Whether [thread]'s row is marked new. */
    fun isNew(thread: ClubThreadView): Boolean = thread.uri.value in newThreads

    /** What Discussions says in place of its threads, or null while it lists them (clubs/club-discussions). */
    val discussionsNote: AppText?
        get() =
            when {
                discussionsOn != false -> null
                canTurnOn -> ClubDiscussionTexts.turnOnNote
                else -> ClubDiscussionTexts.off
            }

    /**
     * The Feed, Events, Discussions, Stats and About choice: all five for members; for a non-member, Feed where the club shows its members
     * and Events in a Public club, with About (discussions and stats stay members-only); empty when the page is About alone.
     */
    val tabs: ImmutableList<ClubTab>
        get() =
            when {
                isMember && canReadFeed ->
                    ClubTab.entries
                        .filter { (it != ClubTab.Trails || offersTrails) && (it != ClubTab.Members || vouchesAny) }
                        .toImmutableList()
                else ->
                    listOfNotNull(
                            ClubTab.Feed.takeIf { canReadFeed },
                            ClubTab.Events.takeIf { canReadEvents },
                            ClubTab.Trails.takeIf { offersTrails },
                            ClubTab.Members.takeIf { vouchesAny },
                        )
                        .takeIf { it.isNotEmpty() }
                        ?.let { (it + ClubTab.About).toImmutableList() } ?: persistentListOf()
            }

    /** The tab shown: About until the club loads and whenever nothing else is offered; members land on Feed, anyone else on About. */
    val tab: ClubTab
        get() =
            when {
                tabs.isEmpty() -> ClubTab.About
                else -> chosenTab?.takeIf { it in tabs } ?: if (isMember) ClubTab.Feed else ClubTab.About
            }

    /** The feed's loaded activities, a copy Swift can read. */
    val feedItems: List<ActivityView>
        get() = feed.items.toList()

    /** The loaded stats, typed for Swift. */
    val statsContent: ClubStatsContent?
        get() = stats.data

    /** The sport shown, or null until stats load. */
    val statsSport: String?
        get() = stats.data?.sport

    /** What the board ranks by: the chosen ranking when the sport offers it, else the sport's default. */
    val rankBy: String
        get() {
            val offered = ClubStatSport.rankings(statsSport ?: ClubStatSport.RIDE)
            return chosenRankBy?.takeIf { it in offered } ?: offered.first()
        }

    /** The sport, period and Rank by chips, or empty while stats haven't loaded or the club has never had an activity count. */
    val statsChoices: ImmutableList<BoardChoice>
        get() {
            val content = stats.data?.takeIf { it.everCounted } ?: return persistentListOf()
            return persistentListOf(
                ClubStatsTexts.sportChoice(content.sports, content.sport),
                ClubStatsTexts.periodChoice(statsPeriod),
                ClubStatsTexts.rankByChoice(content.sport, rankBy),
            )
        }

    /** The board's loaded entries, a copy Swift can read. */
    val boardItems: List<ClubLeaderEntry>
        get() = board.items.toList()

    /** The viewer's place as the board's first page gave it; null for a non-member or before it loads. */
    val ownPlace: ClubOwnPlace?
        get() = board.meta

    /**
     * The viewer's own row to pin under the board: their entry while it isn't among the rows loaded, or null (also when they're not listed,
     * which [notListed] says instead).
     */
    val pinnedOwnEntry: ClubLeaderEntry?
        get() = ownPlace?.entry?.takeIf { own -> board.items.none { it.actor.did == own.actor.did } }

    /** Whether the viewer is a member this club's stats leave out, so the board's foot says so and offers List me. */
    val notListed: Boolean
        get() = ownPlace?.listed == false

    /** Whether List me can list the viewer here: not while they've left every club's stats, which Settings changes. */
    val canListHere: Boolean
        get() = notListed && !statsHiddenEverywhere && listedHere != null

    /** Whether the shown view's list has another page to load: the feed's on Feed, the board's on Stats. */
    val canLoadMoreHere: Boolean
        get() =
            when (tab) {
                ClubTab.Feed -> feed.canLoadMore
                ClubTab.Events -> eventsOn == true && (events.canLoadMore || pastEvents.canLoadMore)
                ClubTab.Discussions -> discussionsOn == true && threads.canLoadMore
                ClubTab.Stats -> statsContent?.everCounted == true && board.canLoadMore
                ClubTab.Members -> organizations.canLoadMore
                ClubTab.Trails,
                ClubTab.About -> false
            }

    /** Whether [entry] is the viewer's own. */
    fun isOwn(entry: ClubLeaderEntry): Boolean = entry.actor.did.value == viewerDid

    /**
     * Whether the club's week shows (clubs/club-page): to a member, when a part of it has something to show, under the header on every view
     * but About, and in a [wide] window's trailing column on every view. Its figures are the header's.
     */
    fun showsWeekRows(wide: Boolean): Boolean = isMember && week?.hasRows == true && (wide || tab != ClubTab.About)

    /**
     * Whether a wide window sets a trailing column beside the view (clubs/club-feed): for the club's week, or while it is still being read,
     * so the page doesn't change shape as it arrives, and for a visitor's goals.
     */
    val hasTrailingColumn: Boolean
        get() = if (isMember) week?.hasRows != false else visitorGoals.isNotEmpty()

    /** The week strip's days, Monday first; empty while the strip doesn't show. */
    val weekDays: ImmutableList<WeekDay>
        get() = week?.takeIf { it.showsStrip }?.let(ClubPageTexts::weekDays) ?: persistentListOf()

    /** What tapping a ringed [day] does: open its one event, or Events when it holds several; null for a day without events. */
    fun weekDayEvent(day: LocalDate): ClubEvent? {
        val events = week?.eventsOn(day).orEmpty()
        return when (events.size) {
            0 -> null
            1 -> ClubEvent.OpenEvent(events.single().uri.value)
            else -> ClubEvent.SelectTab(ClubTab.Events)
        }
    }

    /** How many members the club has, for About's "Members (37)". */
    val memberCount: Int
        get() = content.data?.basic?.memberCount ?: members.size

    /** Whether About offers "All 37" under its first members. */
    val offersAllMembers: Boolean
        get() = !allMembersShown && members.size >= FIRST_MEMBERS && memberCount > members.size

    /** Each listed member's role label (Owner, Admin, Moderator), or null for a plain member, in [members]' order. */
    fun memberRole(member: ClubMemberView): AppText? = ClubTexts.role(member.roles)
}

sealed interface ClubEvent {
    data object Back : ClubEvent

    data object Retry : ClubEvent

    /** Joins an open club, or asks to join an approval one. */
    data object Join : ClubEvent

    data object CancelRequest : ClubEvent

    data object AcceptInvite : ClubEvent

    data object DeclineInvite : ClubEvent

    /** Closes the rules sheet without joining. */
    data object CloseRules : ClubEvent

    /** Agrees to the club's rules and joins, or asks to. */
    data object AgreeAndJoin : ClubEvent

    /** Leaves the club, once the viewer confirmed it. */
    data object Leave : ClubEvent

    /** Opens Invite people, for owners, admins and moderators. */
    data object InvitePeople : ClubEvent

    /** Opens Manage club, for owners, admins and moderators. */
    data object Manage : ClubEvent

    /** Opens a member's profile. */
    data class OpenMember(val did: String) : ClubEvent

    /**
     * Opens the organization [did], a club's page when [isClub]: one the club vouches for, or whoever wrote a vouch, from the Verified by
     * sheet's "Open Utah League" (clubs/delegated-verification).
     */
    data class OpenOrganization(val did: String, val isClub: Boolean) : ClubEvent

    data object LoadMoreOrganizations : ClubEvent

    data object RetryOrganizations : ClubEvent

    data object DismissError : ClubEvent

    data object SignInAgain : ClubEvent

    /** Feed or About picked among the page's views. */
    data class SelectTab(val tab: ClubTab) : ClubEvent

    /** Opens what the club's description mentions: a person's DID or a place's URI. */
    data class OpenMention(val target: String) : ClubEvent

    /** Loads the feed's next page; ignored while a page loads, after a failed page, or at the end. */
    data object LoadMoreFeed : ClubEvent

    /** Loads again what failed in the feed: its first page, or the page that failed. */
    data object RetryFeed : ClubEvent

    /** A tap on one of [ClubState.feed]'s activities. */
    data class Activity(val event: ActivityListEvent) : ClubEvent

    /** Show my activities here, turned on or off from the Member menu; saved at once. */
    data class SetShownHere(val show: Boolean) : ClubEvent

    /** A stats chip's choice: a club sport, null for the AppView's default. */
    data class SelectStatsSport(val sport: String?) : ClubEvent

    /** A stats chip's choice: a `ClubStatsPeriod`. */
    data class SelectStatsPeriod(val period: String?) : ClubEvent

    /** A stats chip's choice: a `ClubRankBy`. */
    data class SelectRankBy(val rankBy: String?) : ClubEvent

    /** Loads the board's next page; ignored while a page loads, after a failed page, or at the end. */
    data object LoadMoreBoard : ClubEvent

    /** Loads the stats again after they failed. */
    data object RetryStats : ClubEvent

    /** Loads again what failed on the board. */
    data object RetryBoard : ClubEvent

    /** List me in this club's stats, turned on or off from the Member menu or the board's List me; saved at once. */
    data class SetListedHere(val listed: Boolean) : ClubEvent

    /** Loads the next page of threads; ignored while a page loads, after a failed page, or at the end. */
    data object LoadMoreThreads : ClubEvent

    /** Loads again what failed in the threads: their first page, or the page that failed. */
    data object RetryThreads : ClubEvent

    /** Opens the thread [uri]'s page. */
    data class OpenThread(val uri: String) : ClubEvent

    /** Opens the New thread sheet, or asks to sign in again when the session can't write threads. */
    data object NewThread : ClubEvent

    /** Turns discussions on for a club without them, for its owners and admins. */
    data object TurnOnDiscussions : ClubEvent

    /** Signs in as the club again, so discussions can be turned on. */
    data object SignInAsClub : ClubEvent

    /** The Member menu's Show me to non-members, saved at once. */
    data class SetShownToNonMembers(val shown: Boolean) : ClubEvent

    /** Answers the listing question: Show me, or Not now (which saves nothing). Either way it isn't asked again here. */
    data class AnswerListing(val show: Boolean) : ClubEvent

    /**
     * Loads the next page of events: upcoming until they end, then past; ignored while a page loads, after a failed page, or at the end.
     */
    data object LoadMoreEvents : ClubEvent

    /** Loads again what failed in the events. */
    data object RetryEvents : ClubEvent

    /** Opens the event [uri]'s page. */
    data class OpenEvent(val uri: String) : ClubEvent

    /** Opens the New event sheet, or signs in as the club first when the organiser's session can't write events. */
    data object NewEvent : ClubEvent

    /** Opens a club goal's page. */
    data class OpenGoal(val uri: String) : ClubEvent

    /** Joins a club goal from its This week row; a goal already joined opens its page instead. */
    data class JoinGoal(val uri: String) : ClubEvent

    /** Opens the new club goal form, for owners and admins. */
    data object NewGoal : ClubEvent

    /** Turns events on for a club without them, for its owners and admins. */
    data object TurnOnEvents : ClubEvent

    /** Lists the series [seriesId]'s dates, from its card's "7 more dates". */
    data class OpenSeries(val seriesId: String) : ClubEvent

    /** Closes the series' dates. */
    data object CloseSeries : ClubEvent

    /** Loads the next page of the open series' dates. */
    data object LoadMoreSeries : ClubEvent

    /** About's "All 37": lists every member the club shows, not only the first eight. */
    data object ShowAllMembers : ClubEvent

    /** Opens an Our trails row's trail or segment page. */
    data class OpenTrail(val row: ClubTrailRow) : ClubEvent

    /**
     * Opens the status sheet on [uri], from its row's pill, for members who may post; with [race] (its event's AT-URI) a race's course
     * segment, the sheet scheduled for its window (segments/trail-updates).
     */
    data class ChangeTrailStatus(val uri: String, val race: String? = null) : ClubEvent

    /** Opens the status sheet on every course segment of the race [event] in Our trails, scheduled for its window. */
    data class PostForRace(val event: String) : ClubEvent

    /** Opens the status sheet on its trail picker, from Our trails' heading. */
    data object PostToSeveral : ClubEvent

    /** Loads Our trails again after it failed. */
    data object RetryTrails : ClubEvent
}

/** How many members About lists before "All 37". */
const val FIRST_MEMBERS = 8
