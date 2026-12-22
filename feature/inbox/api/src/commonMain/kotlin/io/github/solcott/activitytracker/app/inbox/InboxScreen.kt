package io.github.solcott.activitytracker.app.inbox

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubInvitesTexts
import io.github.solcott.activitytracker.app.club.ClubModerationTexts
import io.github.solcott.activitytracker.app.invites.ActivityInvitesTexts
import io.github.solcott.activitytracker.app.people.PeopleTexts
import io.github.solcott.activitytracker.app.people.Relationship
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.clubs.ClubReportsWaiting
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.InviteView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasLoaded
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.datetime.TimeZone

// The Inbox (graph/people-inbox): everything someone asks of the athlete, follow requests, activity invites and club invites, in one place
// reached from one entry on their own profile (and, for club invites, from the Clubs tab), answered as decision cards. It replaces the
// separate Follow requests, Activity invites and club Invites pages.

/** The signed-in athlete's Inbox. */
@CircuitSerializable(SessionScope::class) data object InboxScreen : Screen

/** The athlete's follow requests: those they haven't answered and those they declined, which they can still approve. */
@Immutable
data class InboxRequests(
    val pending: ImmutableList<ProfileViewBasic> = persistentListOf(),
    val declined: ImmutableList<ProfileViewBasic> = persistentListOf(),
    /** There were more requests than were read. */
    val truncated: Boolean = false,
)

/** The athlete's activity invites: pending ones they haven't declined, and declined ones still pending, which they can still accept. */
@Immutable
data class InboxInvites(
    val pending: ImmutableList<InviteView> = persistentListOf(),
    val declined: ImmutableList<InviteView> = persistentListOf(),
)

/**
 * The athlete's club invites (clubs/club-invites): pending ones they haven't answered, and declined ones still in their inbox, which they
 * can still accept.
 */
@Immutable
data class InboxClubInvites(
    val pending: ImmutableList<ClubInvite> = persistentListOf(),
    val declined: ImmutableList<ClubInvite> = persistentListOf(),
)

@Immutable
data class InboxState(
    /** The follow requests, loaded on their own (ui/content-loading), with the answers given here laid over them. */
    val requests: ContentState<InboxRequests> = ContentState(InboxRequests()),
    /** The activity invites, loaded on their own, with the answers given anywhere laid over them. */
    val invites: ContentState<InboxInvites> = ContentState(InboxInvites()),
    /** The club invites, loaded on their own, with the answers given here laid over them. */
    val clubInvites: ContentState<InboxClubInvites> = ContentState(InboxClubInvites()),
    /** The clubs the athlete moderates with open reports (clubs/club-moderation), one card each, loaded on their own. */
    val clubReports: ContentState<ImmutableList<ClubReportsWaiting>> = ContentState(persistentListOf()),
    /** Whether the athlete approves followers, so Follow requests shows even with none waiting. */
    val approvesFollowers: Boolean = false,
    /** The session can't read or write declines, so everything shows as pending and nothing can be declined until signing in again. */
    val needsSignIn: Boolean = false,
    /** Requests whose approval or decline is being written. */
    val answeringRequests: ImmutableSet<Did> = persistentSetOf(),
    /** Requests that can't be answered: their DID isn't a valid record key. */
    val unanswerable: ImmutableSet<Did> = persistentSetOf(),
    /** Invites whose decline is being written. */
    val answeringInvites: ImmutableSet<AtUri> = persistentSetOf(),
    /** The session predates clubs (spaces/client-protocol): club invites can be declined but not accepted until signing in again. */
    val clubNeedsSignIn: Boolean = false,
    /** Club invites whose answer is being written, by URI. */
    val answeringClubInvites: ImmutableSet<String> = persistentSetOf(),
    /** Why the last answer failed; loading failures are each section's own. */
    val error: UiError? = null,
    /** The signed-in athlete, whose relationship each card's badge names. */
    val viewer: Did = Did("did:plc:unknown"),
    val eventSink: (InboxEvent) -> Unit = {},
) : CircuitUiState {
    /** The requests waiting, once loaded (a typed getter, since Swift reads a content state's data erased). */
    val pendingRequests: ImmutableList<ProfileViewBasic>
        get() = requests.data.pending

    val declinedRequests: ImmutableList<ProfileViewBasic>
        get() = requests.data.declined

    val pendingInvites: ImmutableList<InviteView>
        get() = invites.data.pending

    val declinedInvites: ImmutableList<InviteView>
        get() = invites.data.declined

    val pendingClubInvites: ImmutableList<ClubInvite>
        get() = clubInvites.data.pending

    val declinedClubInvites: ImmutableList<ClubInvite>
        get() = clubInvites.data.declined

    /** The clubs with open reports, once loaded. */
    val waitingClubReports: ImmutableList<ClubReportsWaiting>
        get() = clubReports.data

    /** How many requests and invites wait for an answer, and reports for review, among those loaded. */
    val waiting: Int
        get() = pendingRequests.size + pendingInvites.size + pendingClubInvites.size + waitingClubReports.sumOf { it.open }

    /** How many the Declined fold holds. */
    val declinedCount: Int
        get() = declinedRequests.size + declinedInvites.size + declinedClubInvites.size

    /** Whether Follow requests shows: while the athlete approves followers, or while there are requests (or they failed to load). */
    val showsRequests: Boolean
        get() = approvesFollowers || pendingRequests.isNotEmpty() || !requests.isLoadedOrLoading

    /** Whether Activity invites shows: while there are invites, or they failed to load. */
    val showsInvites: Boolean
        get() = pendingInvites.isNotEmpty() || !invites.isLoadedOrLoading

    /** Whether Club invites shows: while there are club invites, or they failed to load. */
    val showsClubInvites: Boolean
        get() = pendingClubInvites.isNotEmpty() || !clubInvites.isLoadedOrLoading

    /** Whether Club reports shows: while a club the athlete moderates has open reports, or they failed to load. */
    val showsClubReports: Boolean
        get() = waitingClubReports.isNotEmpty() || !clubReports.isLoadedOrLoading

    /** Whether the Declined fold shows: while it holds anything. */
    val showsDeclined: Boolean
        get() = declinedCount > 0

    /** Whether a card offers Decline: not while the session must sign in again. */
    val offersDecline: Boolean
        get() = !needsSignIn

    /** Whether a club invite offers Accept: not while the session predates clubs. */
    val offersClubAccept: Boolean
        get() = !clubNeedsSignIn

    /**
     * Why an answer failed, or that the session must sign in again, once over the sections; null for neither. Signing in again for the
     * account's declines comes first; for clubs alone it says why clubs need it (DESIGN.md, Notices: the most specific wins).
     */
    val notice: SignInAgainNotice?
        get() =
            if (needsSignIn || !clubNeedsSignIn) SignInAgainNotice.of(error, needsSignIn)
            else SignInAgainNotice.of(error, needsSignIn = true, kind = UiError.Kind.ClubSignInAgain)

    /** What the requests section shows (ui/content-loading), on its own. */
    val requestsShown: ContentShown
        get() = ContentShown.of(requests, UiError.Kind.LoadFollowRequests)

    /** What the invites section shows, on its own. */
    val invitesShown: ContentShown
        get() = ContentShown.of(invites, UiError.Kind.LoadActivityInvites)

    /** What the club invites section shows, on its own. */
    val clubInvitesShown: ContentShown
        get() = ContentShown.of(clubInvites, UiError.Kind.LoadClubInvites)

    /** What the club reports section shows, on its own. */
    val clubReportsShown: ContentShown
        get() = ContentShown.of(clubReports, UiError.Kind.LoadClubReports)

    private val sectionsShown: List<ContentShown>
        get() = listOf(requestsShown, invitesShown, clubInvitesShown, clubReportsShown)

    /**
     * What the whole page shows in place of its banner and sections while no section has answered (progress) or all failed to load (the
     * requests' failure, whose Try again retries them all); null once any has loaded, when each section shows its own.
     */
    val pageShown: ContentShown?
        get() {
            val shown = sectionsShown
            return when {
                shown.all { it is ContentShown.Progress } -> ContentShown.Progress
                shown.all { it is ContentShown.Failure } -> shown.first()
                else -> null
            }
        }

    /** A refresh that failed for every section, said once over them; each section says its own otherwise ([sectionRefreshError]). */
    val pageRefreshError: UiError?
        get() {
            val errors = sectionsShown.map { (it as? ContentShown.Content)?.refreshError }
            return errors.first().takeIf { errors.all { error -> error != null } }
        }

    /** [shown]'s refresh failure, when it's that section's alone. */
    fun sectionRefreshError(shown: ContentShown): UiError? =
        (shown as? ContentShown.Content)?.refreshError.takeIf { pageRefreshError == null }

    /** [account]'s relationship badge on its card (the Inbox isn't sectioned by relationship), from the served viewer state. */
    fun badge(account: ProfileViewBasic): AppText? = PeopleTexts.badge(Relationship.of(account, viewer))

    /** Whether [account]'s request can be answered now: not while its answer is written, nor when it can't be answered at all. */
    fun canAnswer(account: ProfileViewBasic): Boolean = account.did !in answeringRequests && account.did !in unanswerable

    /** Whether [invite]'s answers can be used now: not while its decline is written. */
    fun canAnswer(invite: InviteView): Boolean = invite.uri !in answeringInvites

    /** Whether [invite]'s answers can be used now: not while one is written. */
    fun canAnswer(invite: ClubInvite): Boolean = invite.uri !in answeringClubInvites
}

/** Whether a section has loaded, or is still loading for the first time, rather than failed with nothing loaded (which it shows). */
private val ContentState<*>.isLoadedOrLoading: Boolean
    get() = hasLoaded || errorOrNull == null

/** What the Inbox says, chosen here for the shared and the native UI (dev/shared-display-text). */
object InboxTexts {
    val title: AppText = AppText.named("inbox_title")

    /** The line under the title. */
    val subtitle: AppText = AppText.named("inbox_subtitle")

    /** The count banner: "3 waiting", or "Nothing waiting" with nothing to answer. */
    fun waiting(count: Int): AppText = if (count == 0) AppText.named("inbox_nothing_waiting") else AppText.count("inbox_waiting", count)

    /** The banner's lead numeral ("3"), set larger than its label; null with nothing waiting. The banner reads as [waiting] aloud. */
    fun waitingNumber(count: Int): AppText? = if (count == 0) null else AppText.whole(count)

    /** What follows the numeral: "waiting", or "Nothing waiting" alone with nothing to answer. */
    fun waitingLabel(count: Int): AppText =
        if (count == 0) AppText.named("inbox_nothing_waiting") else AppText.Plural("inbox_waiting_label", count)

    val requests: AppText = AppText.named("inbox_follow_requests")

    val invites: AppText = AppText.named("inbox_activity_invites")

    /** The Declined fold, with how many it holds. */
    fun declined(count: Int): AppText = AppText.named("inbox_declined", AppText.whole(count))

    /** What a request asks. */
    val wantsToFollow: AppText = AppText.named("inbox_wants_to_follow")

    val clubInvitesTitle: AppText = AppText.named("inbox_club_invites")

    /** What a club invite asks: that it invites the athlete to join. Its message, if any, follows ([clubInviteMessage]). */
    val clubInviteAsks: AppText = AppText.named("inbox_club_invites_you")

    /** The message the club wrote with [invite], under what it asks; null when it wrote none. */
    fun clubInviteMessage(invite: ClubInvite): AppText? = ClubInvitesTexts.message(invite)

    /** When [invite] lapses, in [zone]; null for one that doesn't. */
    fun clubInviteExpiry(invite: ClubInvite, zone: TimeZone): AppText? = ClubInvitesTexts.expiry(invite, zone)

    val accept: AppText = AppText.named("club_invite_accept")

    val clubReportsTitle: AppText = ClubModerationTexts.inboxSection

    /** A club's card: "3 reports to review". */
    fun clubReports(waiting: ClubReportsWaiting): AppText = ClubModerationTexts.toReview(waiting.open)

    /** The club's name on its card, or "Unknown account" before its row is known. */
    fun clubName(waiting: ClubReportsWaiting): AppText = waiting.view?.displayName?.let(AppText::written) ?: LabelText.unknownAccount

    val review: AppText = ClubModerationTexts.review

    val declinedClubInvitesNote: AppText = AppText.named("inbox_club_invites_declined_help")

    /** Follow requests' empty line, while the athlete approves followers and none wait. */
    val noRequests: AppText = AppText.named("follow_requests_none")

    /** That only the first requests were read. */
    val truncated: AppText = AppText.named("follow_requests_truncated")

    /** The Declined fold's notes: that only the athlete sees whom they declined, and that a declined invite can still be accepted. */
    val declinedRequestsNote: AppText = AppText.named("follow_requests_declined_help")

    val declinedInvitesNote: AppText = AppText.named("activity_invites_declined_help")

    val approve: AppText = AppText.named("follow_requests_approve")

    val decline: AppText = AppText.named("follow_requests_decline")

    val view: AppText = AppText.named("activity_invites_view")

    /** The invite's activity by its title, or by its type when it has none. */
    fun inviteTitle(invite: InviteView): AppText = ActivityInvitesTexts.title(invite)

    /** The activity's distance in [units] and its time, or its time alone when it has no distance. */
    fun inviteSummary(invite: InviteView, units: UnitSystem): AppText = ActivityInvitesTexts.summary(invite, units)
}

sealed interface InboxEvent {
    data object Back : InboxEvent

    /** Approves [did]'s request, waiting or declined. */
    data class Approve(val did: Did) : InboxEvent

    /** Declines [did]'s request, privately. */
    data class DeclineRequest(val did: Did) : InboxEvent

    /** Opens Join activity for [invite]. */
    data class View(val invite: AtUri) : InboxEvent

    /** Declines [invite], privately. */
    data class DeclineInvite(val invite: AtUri) : InboxEvent

    /** Opens [did]'s profile. */
    data class OpenProfile(val did: Did) : InboxEvent

    /** Joins [uri]'s club with the invite, waiting or declined, then opens the club. */
    data class AcceptClubInvite(val uri: String) : InboxEvent

    /** Declines the club invite [uri], on this account. */
    data class DeclineClubInvite(val uri: String) : InboxEvent

    /** Opens [did]'s club page, to read it before answering. */
    data class OpenClub(val did: Did) : InboxEvent

    /** Opens [did]'s review of its open reports (clubs/club-moderation). */
    data class ReviewClub(val did: Did) : InboxEvent

    /** Loads the club reports again after they failed. */
    data object RetryClubReports : InboxEvent

    /** Loads the club invites again after they failed. */
    data object RetryClubInvites : InboxEvent

    /** Loads every section again after all failed. */
    data object Retry : InboxEvent

    /** Loads the requests again after they failed. */
    data object RetryRequests : InboxEvent

    /** Loads the invites again after they failed. */
    data object RetryInvites : InboxEvent

    /** Signs out, so the athlete can sign in again with access to the declines in their space ([InboxState.needsSignIn]). */
    data object SignInAgain : InboxEvent
}
