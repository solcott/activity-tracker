package io.github.solcott.activitytracker.app.inbox

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.invites.ActivityInvitesTexts
import io.github.solcott.activitytracker.app.people.PeopleTexts
import io.github.solcott.activitytracker.app.people.Relationship
import io.github.solcott.activitytracker.app.text.AppText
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

// The Inbox (graph/people-inbox): everything someone asks of the athlete, follow requests and activity invites, in one place reached from
// one entry on their own profile, answered as decision cards. It replaces the separate Follow requests and Activity invites pages.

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

@Immutable
data class InboxState(
    /** The follow requests, loaded on their own (ui/content-loading), with the answers given here laid over them. */
    val requests: ContentState<InboxRequests> = ContentState(InboxRequests()),
    /** The activity invites, loaded on their own, with the answers given anywhere laid over them. */
    val invites: ContentState<InboxInvites> = ContentState(InboxInvites()),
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

    /** How many requests and invites wait for an answer, among those loaded. */
    val waiting: Int
        get() = pendingRequests.size + pendingInvites.size

    /** How many the Declined fold holds. */
    val declinedCount: Int
        get() = declinedRequests.size + declinedInvites.size

    /** Whether Follow requests shows: while the athlete approves followers, or while there are requests (or they failed to load). */
    val showsRequests: Boolean
        get() = approvesFollowers || pendingRequests.isNotEmpty() || !requests.isLoadedOrLoading

    /** Whether Activity invites shows: while there are invites, or they failed to load. */
    val showsInvites: Boolean
        get() = pendingInvites.isNotEmpty() || !invites.isLoadedOrLoading

    /** Whether the Declined fold shows: while it holds anything. */
    val showsDeclined: Boolean
        get() = declinedCount > 0

    /** Whether a card offers Decline: not while the session must sign in again. */
    val offersDecline: Boolean
        get() = !needsSignIn

    /** Why an answer failed, or that the session must sign in again to decline, once over the sections; null for neither. */
    val notice: SignInAgainNotice?
        get() = SignInAgainNotice.of(error, needsSignIn)

    /** What the requests section shows (ui/content-loading), on its own. */
    val requestsShown: ContentShown
        get() = ContentShown.of(requests, UiError.Kind.LoadFollowRequests)

    /** What the invites section shows, on its own. */
    val invitesShown: ContentShown
        get() = ContentShown.of(invites, UiError.Kind.LoadActivityInvites)

    /**
     * What the whole page shows in place of its banner and sections while neither section has answered (progress) or both failed to load
     * (the requests' failure, whose Try again retries both); null once either has loaded, when each section shows its own.
     */
    val pageShown: ContentShown?
        get() {
            val requests = requestsShown
            val invites = invitesShown
            return when {
                requests is ContentShown.Progress && invites is ContentShown.Progress -> ContentShown.Progress
                requests is ContentShown.Failure && invites is ContentShown.Failure -> requests
                else -> null
            }
        }

    /** A refresh that failed for both sections, said once over them; each section says its own otherwise ([sectionRefreshError]). */
    val pageRefreshError: UiError?
        get() {
            val requests = (requestsShown as? ContentShown.Content)?.refreshError
            val invites = (invitesShown as? ContentShown.Content)?.refreshError
            return requests.takeIf { invites != null }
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

    /** Loads both sections again after both failed. */
    data object Retry : InboxEvent

    /** Loads the requests again after they failed. */
    data object RetryRequests : InboxEvent

    /** Loads the invites again after they failed. */
    data object RetryInvites : InboxEvent

    /** Signs out, so the athlete can sign in again with access to the declines in their space ([InboxState.needsSignIn]). */
    data object SignInAgain : InboxEvent
}
