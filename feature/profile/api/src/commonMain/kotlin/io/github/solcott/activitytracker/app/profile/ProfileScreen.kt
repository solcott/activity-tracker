package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import dev.zacsweers.metro.AppScope
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.ActivityListEvent
import io.github.solcott.activitytracker.app.chart.PyramidChart
import io.github.solcott.activitytracker.app.club.ClubEventTexts
import io.github.solcott.activitytracker.app.club.ClubTrailRow
import io.github.solcott.activitytracker.app.club.RaceTexts
import io.github.solcott.activitytracker.app.goals.GoalGlance
import io.github.solcott.activitytracker.app.identity.IdentityMarks
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.moderation.ModerationTexts
import io.github.solcott.activitytracker.app.moderation.NoticeText
import io.github.solcott.activitytracker.app.moderation.Revealed
import io.github.solcott.activitytracker.app.posts.PostEvent
import io.github.solcott.activitytracker.app.posts.QuoteFields
import io.github.solcott.activitytracker.app.report.Reporting
import io.github.solcott.activitytracker.app.report.ReportingEvent
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.segment.SignFigure
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.OrganizationTexts
import io.github.solcott.activitytracker.data.activity.WeekSummary
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.moderation.BlurReason
import io.github.solcott.activitytracker.data.moderation.ModerationDecision
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.data.profile.DetailsVisibility
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.OrganizationProfile
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.activitytracker.lexicon.app.Pyramid
import io.github.solcott.activitytracker.lexicon.app.VouchedOrganization
import io.github.solcott.activitytracker.lexicon.formy.isSharedActivity
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.hasLoaded
import io.github.solcott.uistate.pagedStateOf
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** [actor] is a DID or handle. */
@CircuitSerializable(SessionScope::class) data class ProfileScreen(val actor: String) : Screen

/**
 * A profile shared with someone who isn't signed in (profile/signed-out-profile): the same [ProfileState] as [ProfileScreen], read without
 * an account, as a stranger sees it, with [ProfileState.signedOut] set. Only the web's signed-out shell opens it. [actor] is a DID or
 * handle.
 */
@CircuitSerializable(AppScope::class) data class SharedProfileScreen(val actor: String) : Screen

@Immutable
data class ProfileState(
    /** The profile's header, loaded (ui/content-loading); its loading and failure are the page's. Null until it first loads. */
    val content: ContentState<ProfileView?> = ContentState(null),
    /** The athlete's activities, loaded on their own below the header; empty until they first load. */
    val activities: ContentState<ImmutableList<ActivityView>> = ContentState(persistentListOf()),
    val isSelf: Boolean = false,
    /** The signed-in athlete, so the UI can leave likes off their own activities. */
    val viewerDid: String = "",
    /** A follow or unfollow is on its way to the PDS; the button ignores taps until it lands. */
    val followPending: Boolean = false,
    /** The viewer blocks this athlete ([ProfileView.viewer]'s `blocking`): Unblock shows in place of Follow, and no activities. */
    val blocking: Boolean = false,
    /** The viewer's only block of this athlete is on Bluesky, which this app can't remove: no Unblock, a note instead. */
    val blockedOnBluesky: Boolean = false,
    /** The viewer mutes this athlete: their activities leave the viewer's timeline. */
    val muting: Boolean = false,
    /** The athlete's own unanswered follow requests, when they approve followers; null otherwise or until loaded. */
    val followRequestCount: Int? = null,
    /** There are more requests than [followRequestCount] counts. */
    val moreFollowRequests: Boolean = false,
    /** The athlete's own pending invites to other athletes' activities (feed/activity-invites), less those they declined; 0 shows none. */
    val activityInviteCount: Int = 0,
    /** The athlete's own club invites waiting for an answer (clubs/club-invites), less those they declined; 0 shows none. */
    val clubInviteCount: Int = 0,
    /** The open reports in the clubs the athlete moderates (clubs/club-moderation), which wait in their Inbox too. */
    val clubReportCount: Int = 0,
    /**
     * Who may see each of the athlete's details, read from their own tier spaces: only on their own profile, so the About card can mark the
     * non-public ones; null on anyone else's, and until (or unless) it's read.
     */
    val ownVisibility: DetailsVisibility? = null,
    /** Why an action (a follow, block, mute or like) failed; loading failures are [content]'s and [activities]'. */
    val error: UiError? = null,
    /** Report on someone else's profile, kept when the viewer blocks them. */
    val reporting: Reporting = Reporting(),
    /** The avatar, labeled photos, or a hidden athlete's activities the viewer revealed on this screen. */
    val revealed: Revealed = Revealed(),
    /** Which of the athlete's lists shows below the header: their activities, first, or their posts (feed/posts). */
    val tab: ProfileTab = ProfileTab.Activities,
    /** The athlete's posts the viewer may see, newest first, loaded once Posts is chosen (ui/content-loading). */
    val posts: PagedState<PostView, Unit> = pagedStateOf(),
    /** The organizations an organization vouches for, by relation, loaded once its members tab is chosen (clubs/delegated-verification). */
    val members: PagedState<VouchedOrganization, Unit> = pagedStateOf(),
    /**
     * A race organizer's races the viewer may see (clubs/organization-accounts), upcoming and live first by start, then past ones most
     * recent first, loaded once Races is chosen.
     */
    val races: PagedState<ClubEventView, Unit> = pagedStateOf(),
    /**
     * An organization's latest trail updates, from the club it posts through (clubs/organization-accounts), newest first; empty for an
     * athlete, an organization with no linked club, and until they load.
     */
    val organizationUpdates: ImmutableList<ClubTrailRow> = persistentListOf(),
    /** Whether [organizationUpdates] have been read (or there's no club to read them from), so Updates can say there are none. */
    val organizationUpdatesLoaded: Boolean = false,
    /**
     * On the organization's own page, the name of the club its record names while that club doesn't name it back, for the notice; null
     * otherwise, and while unknown.
     */
    val claimedClubName: String? = null,
    /** The quote sheet and the delete confirmation for posts on the Posts tab (feed/quote-posts). */
    val quote: QuoteFields = QuoteFields(),
    /** The athlete's goals in progress this viewer may see, as the Goals card under the counts (goals/goals-page). */
    val goals: GoalGlance = GoalGlance(),
    /**
     * The athlete's pyramids of the last 12 months this viewer may see (climbing/route-ticks), for the Climbing card after the Goals card;
     * empty when they have no sends the viewer may see, and until (or unless) they're read.
     */
    val climbing: ImmutableList<Pyramid> = persistentListOf(),
    /**
     * The signed-in athlete's week (goals/athlete-week), which the web sky's ranges draw (ui/web-shell): only on their own profile, so
     * another athlete's profile never shows the viewer's week; null elsewhere and until the session first builds it.
     */
    val week: WeekSummary? = null,
    /** The profile's link Share hands on (ui/share-link), on every profile; null until it loads, or when the build has no link host. */
    val shareLink: String? = null,
    /**
     * Set when the page is shared with someone who isn't signed in (profile/signed-out-profile), naming the athlete for its sign-in card:
     * no More menu, only Activities and Posts, and Follow asks them to sign in. Null for a signed-in viewer.
     */
    val signedOut: SignedOutViewer? = null,
    val eventSink: (ProfileEvent) -> Unit = {},
) : CircuitUiState {
    /** The top bar's Settings or More menu shows: not on a profile shared signed out, which has no account to act with. */
    val offersMoreMenu: Boolean
        get() = signedOut == null

    /**
     * What waits in the athlete's own Inbox (graph/people-inbox): their undeclined follow requests and undeclined pending invites, and the
     * open reports in the clubs they moderate.
     */
    val inboxCount: Int
        get() = (followRequestCount ?: 0) + activityInviteCount + clubInviteCount + clubReportCount

    /** Whether the own profile shows its Inbox entry: while something waits, or while the athlete approves followers. */
    val showsInbox: Boolean
        get() = isSelf && (inboxCount > 0 || followRequestCount != null)

    val profile: ProfileView?
        get() = content.data

    /** Whether the Climbing card shows: the viewer may see at least one send of the last 12 months. */
    val showsClimbing: Boolean
        get() = climbing.any { it.sends > 0 }

    /** The Climbing card's figures: Hardest route and Hardest boulder, each left out without one. */
    val climbingFigures: List<SignFigure>
        get() = RouteTexts.climbingFigures(climbing)

    /** The Climbing card's still mini-pyramid: the system with the most sends; null without sends. */
    val climbingChart: PyramidChart?
        get() = climbing.filter { it.sends > 0 }.maxByOrNull { it.sends }?.let(PyramidChart::of)

    /** The Climbing card's line: "47 sends in 12 months". */
    val climbingSends: AppText
        get() = RouteTexts.climbingSends(climbing)

    /** The Climbing card's title. */
    val climbingTitle: AppText
        get() = AppText.named("profile_climbing_card")

    /** The athlete's bio. `ProfileView.description` under another name, since Swift export drops a member named `description`. */
    val bio: String?
        get() = profile?.description

    /** The athlete's activities as loaded so far, typed for Swift, which can't read the erased [activities]' value. */
    val activityList: ImmutableList<ActivityView>
        get() = activities.data

    /** Which row of actions shows under the header: the athlete's own entries, the Bluesky note, Unblock, or the follow button. */
    val actions: ProfileActions
        get() =
            when {
                isSelf -> ProfileActions.Own
                blockedOnBluesky -> ProfileActions.BlockedOnBluesky
                blocking -> ProfileActions.Unblock
                else -> ProfileActions.Follow
            }

    /** What the follow button says: Requested while the follow waits for approval, Following once it counts, Follow otherwise. */
    val followLabel: FollowLabel
        get() =
            when {
                profile?.viewer?.followRequested == true -> FollowLabel.Requested
                profile?.viewer?.following != null -> FollowLabel.Following
                else -> FollowLabel.Follow
            }

    /**
     * The follow button is the filled one: the viewer has no follow record yet, and is signed in, since signed out the page's one filled
     * button is its card's Sign in.
     */
    val followPrimary: Boolean
        get() = signedOut == null && profile?.viewer?.following == null

    /** The menu offers Block or Unblock: not for a block held only on Bluesky, which only Bluesky can remove. */
    val offersBlock: Boolean
        get() = !blockedOnBluesky

    /** The activities (and the list below the header) show: not while the viewer blocks the athlete. */
    val showsActivities: Boolean
        get() = !blocking

    /** The key that reveals a hidden athlete's activities ([Revealed.hiddenKey]). */
    val hiddenKey: String
        get() = Revealed.hiddenKey(profile?.did?.value.orEmpty())

    /** The athlete is hidden by a label and reached by link only: their activities wait behind a warning until revealed. */
    val activitiesHidden: Boolean
        get() {
            val shown = profile ?: return false
            return ModerationDecision.of(shown.labels, null, isSelf) == ModerationDecision.Hidden && hiddenKey !in revealed
        }

    /**
     * How many of the loaded activities on the athlete's own profile are workouts other apps shared that aren't in the app yet
     * (feed/formy-adoption): the Bring in all banner leads the list while there's one; 0 on anyone else's.
     */
    val sharedToBringIn: Int
        get() = if (isSelf && !activitiesHidden) activities.data.count { it.uri.isSharedActivity } else 0

    /** Whether the Bring in all banner leads the list: while [sharedToBringIn] counts any. */
    val offersBringInAll: Boolean
        get() = sharedToBringIn > 0

    /** The athlete has no activities the viewer may see, once they have loaded. */
    val activitiesEmpty: Boolean
        get() = activities.hasLoaded && activities.data.isEmpty()

    /** Why the avatar is blurred, until the viewer reveals it (by the athlete's DID); null when it shows as it is. */
    val avatarBlur: BlurReason?
        get() {
            val shown = profile ?: return null
            return ModerationDecision.mediaOf(shown.labels, null)?.takeUnless { shown.did.value in revealed }
        }

    /**
     * What Report in the menu sends to [reporting], naming the athlete [authorName] as the sheet shows them: their account, with Block
     * offered once sent unless the viewer blocks them already. Null where Report isn't offered: the athlete's own profile, one not loaded
     * yet, or no labeler. Kept on a profile the viewer blocks, which has nothing else to report from.
     */
    fun reportEvent(authorName: String): ReportingEvent.Open? =
        profile
            ?.takeUnless { isSelf || !reporting.available }
            ?.let { ReportingEvent.Open(ReportTarget.Account(it.did), authorName, offerBlock = !blocking) }

    /** The About card's rows this viewer may see, each non-public one marked with its audience on the athlete's own profile. */
    fun aboutRows(now: Instant, units: UnitSystem, countryName: String?): List<ProfileFact> =
        profile?.let { ProfileTexts.aboutRows(it, ownVisibility.takeIf { isSelf }, now, units, countryName) }.orEmpty()

    /** The athlete follows the viewer (an effective follow): never on their own profile. */
    val followsYou: Boolean
        get() = !isSelf && profile?.viewer?.followedBy != null

    /** The athlete approves who follows them ([FollowPolicy.APPROVE]). */
    val approvesFollowers: Boolean
        get() = profile?.followPolicy == FollowPolicy.APPROVE

    /** The sports the athlete lists, as chips under the bio; none on an organization's page. */
    val sports: List<ProfileSport>
        get() = profile?.takeUnless { isOrganization }?.let(ProfileTexts::sports).orEmpty()

    /**
     * The owner's "Add sports" in place of the sports, which opens Edit profile (DESIGN.md "Read and edit"): only on their own profile with
     * none.
     */
    val offersAddSports: Boolean
        get() = isSelf && profile != null && !isOrganization && sports.isEmpty()

    /** The owner's "Add details" in the About card while it holds only when they joined: only on their own profile. */
    val offersAddDetails: Boolean
        get() = isSelf && profile?.let { !ProfileTexts.hasAboutDetails(it.details) } == true

    /** Whether this is an organization's page (clubs/organization-accounts), laid out as one: no sports, activity count or Activities. */
    val isOrganization: Boolean
        get() = profile?.organization != null

    /** The tabs below the header, as the account's kind picks them ([ProfileTexts.tabs]). */
    val tabs: ImmutableList<ProfileTabOption>
        get() =
            ProfileTexts.tabs(profile?.organization?.kind, profile?.organization?.vouched).let {
                if (signedOut != null) ProfileTexts.signedOutTabs(it) else it
            }

    /** Whether the page draws its tab row: not for a single tab (a brand's Posts, listed directly under the header). */
    val showsTabRow: Boolean
        get() = tabs.size > 1

    /** The tab showing: the chosen one when the page offers it, else the page's first (an organization opens on Updates). */
    val shownTab: ProfileTab
        get() = tabs.firstOrNull { it.tab == tab }?.tab ?: tabs.first().tab

    /**
     * Whether [race] has ended at [now], so its card in Races draws as past, as a club's past events do. Swift asks it with the clock it
     * shows.
     */
    fun isPastRace(race: ClubEventView, now: Instant): Boolean = now >= race.endsAt

    /**
     * The heading over the race at [index] of Races at [now]: "Past" over the first that has ended, as a club's Events puts Past over its
     * past events (the AppView lists upcoming and live races first, then past ones); null over every other. Swift asks it per row.
     */
    fun raceHeading(index: Int, now: Instant): AppText? {
        val items = races.items
        val race = items.getOrNull(index) ?: return null
        val startsPast = isPastRace(race, now) && (index == 0 || !isPastRace(items[index - 1], now))
        return ClubEventTexts.past.takeIf { startsPast }
    }

    /** "No races yet": Races once it has loaded with none the viewer may see (a members-only club's to a non-member). */
    val racesEmpty: AppText
        get() = RaceTexts.none

    /** Updates has loaded with none to show. */
    val organizationUpdatesEmpty: Boolean
        get() = organizationUpdatesLoaded && organizationUpdates.isEmpty()

    /**
     * The owner's notice on its organization page while the club its record names doesn't name it back, naming that club; null for anyone
     * else, a linked organization and an athlete.
     */
    val organizationWaiting: AppText?
        get() {
            val org = profile?.organization ?: return null
            return OrganizationTexts.clubWaiting(claimedClubName).takeIf { isSelf && org.club == null && org.clubClaimed != null }
        }

    /**
     * The header's "Verified by" or paused chip and its Name reserved chip (identity/outside-verifications, identity/reserved-names): a
     * paused verification only on the athlete's own profile, which is the only one the AppView sends it to.
     */
    val identityMarks: IdentityMarks
        get() =
            profile?.let { IdentityMarks.of(it.verifiedBy, it.verificationPaused.takeIf { isSelf }, it.nameReserved) } ?: IdentityMarks()

    /** The name the header shows, which the verified sheet's rows name: the display name, or the handle where there is none. */
    val identityName: String
        get() = profile?.shownName.orEmpty()

    /** The organization section under the bio, for an account that declares itself one (clubs/organization-accounts); null otherwise. */
    val organization: ProfileOrganization?
        get() = profile?.let { p -> p.organization?.let { ProfileOrganization.of(it, p.shownName) } }

    /** The counts under the header: an organization's leave out its activities. */
    val counts: List<ProfileCount>
        get() = profile?.let { ProfileTexts.counts(it, activities = !isOrganization) }.orEmpty()

    /** The labels' notices over the header: a warning, the athlete's own note that their media is blurred, or a takedown. */
    fun notices(): List<NoticeText> =
        profile?.let { ModerationTexts.notices(ModerationDecision.of(it.labels, null, isSelf), isSelf) }.orEmpty()
}

/**
 * An organization account's section on its profile (clubs/organization-accounts): its [kind] ("Land manager"), its verified [domain] with
 * its [organizationClass], what it's [about] and its [contact] (opening [contactLink] when it's an email address or web link), its [grant]
 * ("Manages trails in Salt Lake County · 212 trails"), and the club that posts its trail updates ([club], its DID, with its [clubName] and
 * [clubAvatar], said in [clubLine]); with no club linked, none of the three.
 */
@Immutable
data class ProfileOrganization(
    val kind: AppText,
    val domain: String?,
    val organizationClass: String?,
    val about: String?,
    val contact: String?,
    val grant: AppText?,
    val club: String?,
    val clubLine: AppText?,
    val clubName: String? = null,
    val clubAvatar: String? = null,
) {
    /** Where [contact] opens, or null when it shows as written. */
    val contactLink: String?
        get() = contact?.let(OrganizationTexts::contactLink)

    companion object {
        /** [org]'s section, its grant line naming the organization as [name] when its jurisdiction has none. */
        fun of(org: OrganizationProfile, name: String): ProfileOrganization =
            ProfileOrganization(
                kind = OrganizationTexts.kind(org.kind),
                domain = org.domain?.value,
                organizationClass = org.organizationClass,
                about = org.about,
                contact = org.contact,
                grant = org.grant?.let { OrganizationTexts.grant(it, name) },
                club = org.club?.did?.value,
                clubLine = org.club?.let { OrganizationTexts.clubLine(org.kind, it.displayName) },
                clubName = org.club?.displayName,
                clubAvatar = org.club?.avatar,
            )
    }
}

/** The lists a profile switches between below its header: an athlete's Activities and Posts, an organization's kind's (Updates first). */
enum class ProfileTab {
    Activities,
    Posts,

    /** An organization's trail updates (clubs/organization-accounts). */
    Updates,

    /** The organizations an organization vouches for, named by their relation (clubs/delegated-verification). */
    Members,

    /** A race organizer's races (clubs/organization-accounts, clubs/race-events). */
    Races,
}

/** One of a page's tabs, with what it says; a class so Swift can read a list of them (dev/ios-swift-interop). */
@Immutable data class ProfileTabOption(val tab: ProfileTab, val label: AppText)

/** Immutable, so a [ProfileEntry] carrying one is stable. */
@Immutable
sealed interface ProfileEvent {
    data object Back : ProfileEvent

    /** The sign-in card on a profile shared signed out: the front page, saying [reason], on Create an account when [createAccount]. */
    data class AskSignIn(val reason: SignInReason, val createAccount: Boolean = false) : ProfileEvent

    /** The Goals card's heading: the athlete's Goals page. */
    data object OpenGoals : ProfileEvent

    /** A goal in the Goals card: its page. */
    data class OpenGoal(val uri: String) : ProfileEvent

    /** The Climbing card: the athlete's pyramid page (climbing/route-ticks). */
    data object OpenClimbing : ProfileEvent

    data class SelectTab(val tab: ProfileTab) : ProfileEvent

    /** Opens the club [did] that posts an organization's trail updates (clubs/organization-accounts). */
    data class OpenClub(val did: String) : ProfileEvent

    /** Opens the trail or segment of one of an organization's latest updates. */
    data class OpenTrail(val row: ClubTrailRow) : ProfileEvent

    /**
     * Opens the organization [did], a club's page when [isClub]: a member on the members tab, or whoever wrote a vouch, from the Verified
     * by sheet's "Open Utah League" (clubs/delegated-verification).
     */
    data class OpenOrganization(val did: String, val isClub: Boolean) : ProfileEvent

    data object LoadMoreMembers : ProfileEvent

    data object RetryMembers : ProfileEvent

    /** Opens one of a race organizer's races, by its event's AT-URI (clubs/organization-accounts). */
    data class OpenRace(val uri: String) : ProfileEvent

    data object LoadMoreRaces : ProfileEvent

    data object RetryRaces : ProfileEvent

    /** Opens the batch import of every shared workout from other apps not in the app yet (Bring in all; feed/formy-adoption). */
    data object BringInAll : ProfileEvent

    /** A tap on one of [ProfileState.posts]. */
    data class Post(val event: PostEvent) : ProfileEvent

    data object LoadMorePosts : ProfileEvent

    data object RetryPosts : ProfileEvent

    /** Follows, unfollows, or cancels a follow request. */
    data object ToggleFollow : ProfileEvent

    /** Blocks the athlete (the UI confirms first) or unblocks them; ignored while [ProfileState.blockedOnBluesky]. */
    data object ToggleBlock : ProfileEvent

    /** Mutes or unmutes the athlete; no confirmation, since it can be undone. */
    data object ToggleMute : ProfileEvent

    data object OpenFollowers : ProfileEvent

    data object OpenFollowing : ProfileEvent

    /** The athlete's own Inbox (graph/people-inbox): their follow requests and activity invites. */
    data object OpenInbox : ProfileEvent

    /** The bar's Find athletes, on the athlete's own profile. */
    data object OpenFindAthletes : ProfileEvent

    data object OpenSettings : ProfileEvent

    /** The organization's own Settings → Organization; ignored on anyone else's page. */
    data object OpenOrganizationSettings : ProfileEvent

    /** The athlete's own starred segments; ignored on anyone else's profile. */
    data object OpenStarredSegments : ProfileEvent

    data object EditProfile : ProfileEvent

    /** A tap on one of [ProfileState.activities]. */
    data class Activity(val event: ActivityListEvent) : ProfileEvent

    /** Loads the profile and its activities again after either failed to. */
    data object Retry : ProfileEvent
}
