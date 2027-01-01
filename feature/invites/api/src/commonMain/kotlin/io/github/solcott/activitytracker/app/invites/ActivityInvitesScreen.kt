package io.github.solcott.activitytracker.app.invites

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.PublishesNew
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.ActivityFormTexts
import io.github.solcott.activitytracker.app.people.PeopleSearch
import io.github.solcott.activitytracker.app.people.PeopleTexts
import io.github.solcott.activitytracker.app.people.Relationship
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.CardStatsText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityInviteRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.InviteStatus
import io.github.solcott.activitytracker.lexicon.app.InviteView
import io.github.solcott.activitytracker.lexicon.app.InviteeView
import io.github.solcott.activitytracker.lexicon.app.MAX
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

// Activity invites (feed/activity-invites): accepting one (its list is the Inbox's, graph/people-inbox), and the owner adding people to an
// activity.

/** What an invite says, in the Inbox and on Join activity, chosen here for the shared and the native UI (dev/shared-display-text). */
object ActivityInvitesTexts {
    /** The invite's activity by its title, or by its type when it has none. */
    fun title(invite: InviteView): AppText =
        invite.record.title?.let(AppText::written) ?: LabelText.activityType(ActivityType(invite.record.sport, invite.record.subSport))

    /** Who added the athlete: "Bob added you". */
    fun from(invite: InviteView): AppText = AppText.named("activity_invites_from", LabelText.name(invite.inviter))

    /** The activity's distance in [units] and its time, or its time alone when it has no distance. */
    fun summary(invite: InviteView, units: UnitSystem): AppText {
        val time = AppText.written(StatText.duration(invite.record.elapsedTime))
        val distance = invite.record.distance ?: return time
        return AppText.dotted(StatText.distance(distance.toDouble(), units), time)
    }
}

/** One invite naming the athlete: what accepting copies, its visibility, and Accept or Decline. [invite] is the invite's AT-URI. */
@CircuitSerializable(SessionScope::class) data class AcceptInviteScreen(val invite: String) : Screen

@Immutable
data class AcceptInviteState(
    /** The invite and what it lets the athlete copy; null when it's gone (cancelled, lapsed or accepted). */
    val content: ContentState<InviteView?> = ContentState(null),
    /** The copy's title, prefilled from the original's. */
    val title: TextFieldState = textFieldStateOf(),
    /** The copy's visibility and its categories', prefilled from the athlete's defaults. */
    val visibility: VisibilityFields = VisibilityFields(),
    /** The athlete already has an activity overlapping this one: they may have recorded part of it. */
    val overlaps: Boolean = false,
    val accepting: Boolean = false,
    val declining: Boolean = false,
    /** Whether this session can decline: one signed in before declines were in its grant can't. */
    val canDecline: Boolean = true,
    /** Why accepting or declining failed; loading failures are [content]'s. */
    val error: UiError? = null,
    val eventSink: (AcceptInviteEvent) -> Unit = {},
) : CircuitUiState, PublishesNew {
    /** Accepting or declining is running, so neither can start again and the form is held. */
    val busy: Boolean
        get() = accepting || declining

    /** The publish bar's title (DESIGN.md "Save bar"): "Adds your copy". */
    override val publishTitle: AppText
        get() = AcceptInviteTexts.publishTitle

    /**
     * Under it, the activity it copies and who will see the copy: "Gravel loop · Public". The original's title, not the field's, so the
     * line needs no redraw while the athlete types.
     */
    override val publishLine: AppText?
        get() =
            if (visibility.mustChoose) ActivityFormTexts.chooseAudience
            else
                AppText.dotted(
                    listOfNotNull(
                        invite?.record?.title?.takeIf { it.isNotBlank() }?.let(AppText::written),
                        LabelText.visibility(visibility.activity),
                    ),
                )

    /** Join, or "Joining…" while it runs. */
    override val publishLabel: AppText
        get() = AcceptInviteTexts.accept(accepting)

    override val publishing: Boolean
        get() = accepting

    /** Join waits for the invite, for who sees the copy to be chosen and for nothing else to run. */
    override val canPublish: Boolean
        get() = invite != null && !busy && !visibility.mustChoose

    /** The invite once loaded; null before, or when it's gone. */
    val invite: InviteView?
        get() = content.data

    /** The activity's route as the line preview draws it; null when it has none. */
    val routeMap: RouteMap?
        get() = invite?.record?.let { record -> record.polyline?.let { RouteMap.of(it, record.polylineGaps) } }

    /** Whether a failure is the session needing to sign in again, which offers Sign in again. */
    val offersSignInAgain: Boolean
        get() = error?.kind == UiError.Kind.SignInAgain

    /** The inviter's relationship badge on their person row (graph/people-lists); null for none or before the invite loads. */
    val inviterBadge: AppText?
        get() = invite?.let { PeopleTexts.badge(Relationship.of(it.inviter.viewer)) }

    /** The map-and-figures card's figures (the shared activity form's first card), from the invite's record in [units]. */
    fun figures(units: UnitSystem): List<LabeledText> = invite?.record?.let { CardStatsText.of(it, units) }.orEmpty()
}

/** What Accept invite says, chosen here for the shared and the native UI (dev/shared-display-text). */
object AcceptInviteTexts {
    val title: AppText = AppText.named("accept_invite_title")

    /** What accepting copies and leaves out, naming who added the athlete: the whole explanation. */
    fun intro(invite: InviteView): AppText = AppText.named("accept_invite_intro", LabelText.name(invite.inviter))

    /** The line under the inviter's person row, which names them already. */
    val addedYou: AppText = AppText.named("accept_invite_added_you")

    /** The intro's one line (DESIGN.md, Explanations): its own sentence, which [introMore] adds to under More. */
    val introLine: AppText = AppText.named("accept_invite_intro_line")

    /** What More adds to [introLine]: what the copy keeps and leaves out. */
    val introMore: AppText = AppText.named("accept_invite_intro_more")

    /** The More that opens [introMore], or Less once it's open. */
    fun more(open: Boolean): AppText = AppText.named(if (open) "explanation_less" else "explanation_more")

    /** The athlete already has an activity overlapping this one. */
    val overlap: AppText = AppText.named("accept_invite_overlap")

    /** The invite was cancelled, lapsed or accepted. */
    val gone: AppText = AppText.named("accept_invite_gone")

    /** The publish bar's title: accepting adds the athlete's own copy. */
    val publishTitle: AppText = AppText.named("accept_invite_publish_title")

    /** Join, the page's one filled action, or "Joining…" while it runs. */
    fun accept(accepting: Boolean): AppText = AppText.named(if (accepting) "accept_invite_joining" else "accept_invite_join")

    val decline: AppText = AppText.named("accept_invite_decline")
}

sealed interface AcceptInviteEvent {
    data object Back : AcceptInviteEvent

    /** Publishes the athlete's own copy and goes back. */
    data object Accept : AcceptInviteEvent

    /** Declines the invite, privately, and goes back. */
    data object Decline : AcceptInviteEvent

    data object Retry : AcceptInviteEvent

    data object SignInAgain : AcceptInviteEvent
}

/** The followers the athlete added to their own [activity] (its AT-URI), and adding more. */
@CircuitSerializable(SessionScope::class) data class AddPeopleScreen(val activity: String) : Screen

@Immutable
data class AddPeopleState(
    val content: ContentState<AddPeopleContent> = ContentState(AddPeopleContent()),
    /** Whether this session can add people: one signed in before invites were in its grant can't, and is asked to sign in again. */
    val canInvite: Boolean = true,
    /** Accounts being added or removed. */
    val busy: ImmutableSet<Did> = persistentSetOf(),
    /** Why adding or removing failed; loading failures are [content]'s. */
    val error: UiError? = null,
    /** The search over the followers, owned by the presenter. */
    val query: TextFieldState = textFieldStateOf(""),
    /** [query]'s text as the presenter last read it, so a native view redraws as it's typed. */
    val searched: String = "",
    val eventSink: (AddPeopleEvent) -> Unit = {},
) : CircuitUiState {
    val invitees: ImmutableList<InviteeView>
        get() = content.data.invitees

    val followers: ImmutableList<ProfileViewBasic>
        get() = content.data.followers

    /** The followers [searched] finds ([PeopleSearch.matches]): all of them while it's blank. */
    val shownFollowers: ImmutableList<ProfileViewBasic>
        get() = followers.filter { PeopleSearch.matches(it, searched) }.toImmutableList()

    /** A search found none of the followers there are. */
    val noMatch: Boolean
        get() = followers.isNotEmpty() && shownFollowers.isEmpty()

    /** No one more can be added. */
    val full: Boolean
        get() = content.data.full

    /** Why adding or removing failed, or that the session must sign in again to add people, over the lists; null for neither. */
    val notice: SignInAgainNotice?
        get() = SignInAgainNotice.of(error, needsSignIn = !canInvite)

    /** Whether [follower] can be added now: while the session can invite, the activity isn't full and they aren't being added. */
    fun canAdd(follower: ProfileViewBasic): Boolean = canInvite && !full && follower.did !in busy

    /** Whether [invitee] can be cancelled or removed now: while the session can invite and they aren't being removed. */
    fun canRemove(invitee: InviteeView): Boolean = canInvite && invitee.invitee.did !in busy
}

/** What Add people says, chosen here for the shared and the native UI (dev/shared-display-text). */
object AddPeopleTexts {
    /** Whether [invitee] joined or is still pending, a declined invite included. */
    fun status(invitee: InviteeView): AppText =
        AppText.named(if (invitee.status == InviteStatus.JOINED) "add_people_joined" else "add_people_pending")

    /** When a search finds none of the followers: "No followers match “zed”". */
    fun noMatch(searched: String): AppText = AppText.named("add_people_no_match", AppText.written(searched.trim()))

    /** [invitee]'s button: Remove from the group once joined, Cancel the invite before. */
    fun remove(invitee: InviteeView): AppText =
        AppText.named(if (invitee.status == InviteStatus.JOINED) "add_people_remove" else "add_people_cancel")
}

@Immutable
data class AddPeopleContent(
    /** Who was added, oldest first, each Pending or Joined. */
    val invitees: ImmutableList<InviteeView> = persistentListOf(),
    /** The athlete's followers not added yet. */
    val followers: ImmutableList<ProfileViewBasic> = persistentListOf(),
) {
    /** No one more can be added. */
    val full: Boolean
        get() = invitees.size >= ActivityInviteRecord.MAX
}

sealed interface AddPeopleEvent {
    data object Back : AddPeopleEvent

    data class Add(val did: Did) : AddPeopleEvent

    /** Cancels a pending invite, or removes a joined invitee from the group; their copy stays theirs. */
    data class Remove(val invitee: InviteeView) : AddPeopleEvent

    data object Retry : AddPeopleEvent

    data object SignInAgain : AddPeopleEvent
}
