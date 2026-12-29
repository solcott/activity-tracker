package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.data.clubs.ClubJoinRequest
import io.github.solcott.activitytracker.data.clubs.SentClubInvite
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Manage club (clubs/club-page "Managing a club"), for its owners, admins and moderators, as two views (redesign-club-management D1):
 * People (join requests, pending invites, members and their roles) and Club (profile, access, rules, features, ownership), each part shown
 * only to the roles that can change it. Every change is saved to the club's host at once; a failure puts the earlier value back and says
 * what failed under the part it was in. [club] is its DID or handle.
 */
@CircuitSerializable(SessionScope::class) data class ClubSettingsScreen(val club: String) : Screen

/** What a member's role menu offers, within the viewer's `canAssign` (design D2). */
enum class ClubRoleChange {
    MakeOwner,
    MakeAdmin,
    MakeModerator,

    /** Back to a plain member. */
    MakeMember,
    Remove,
}

/** Manage club's two views (design D1): the requests and the members, or what the club is and who may find and join it. */
enum class ClubSettingsPart {
    People,
    Club,
}

/** Where on Manage club a failed save says why: under the part it was made in (design D4). */
enum class ClubSettingsArea {
    Requests,
    Invites,
    Members,
    Profile,
    Access,
    Rules,
    Features,
    Ownership,
}

/** One of a member's role menu choices, as Swift reads them (`ClubSettingsState.roleOptions`). */
@Immutable data class ClubRoleOption(val change: ClubRoleChange)

/** One of Manage club's views, as Swift reads them (`ClubSettingsState.parts`). */
@Immutable data class ClubSettingsPartOption(val part: ClubSettingsPart)

@Suppress("TooManyFunctions") // One per condition both UIs ask, so Swift doesn't write them again.
@Immutable
data class ClubSettingsState(
    /** The club as the AppView serves it to the viewer, loaded (ui/content-loading). */
    val content: ContentState<ClubView?> = ContentState(null),
    /**
     * The scope a club organization's vouches are judged by (clubs/delegated-verification), for its owners and admins; null while unknown
     * and when no trust lets it vouch, which hides Verified organizations.
     */
    val vouchScope: VouchScope? = null,
    /** The view shown; a viewer who may only manage people ([offersParts] false) always gets [ClubSettingsPart.People]. */
    val part: ClubSettingsPart = ClubSettingsPart.People,
    /** The join policy shown: the saved one, or the one being saved. */
    val joinPolicy: String = JoinPolicy.APPROVAL,
    /** A [ClubVisibility] value, as shown: the saved one, or the one being saved. */
    val visibility: String = ClubVisibility.PUBLIC,
    /** "Show members to anyone", as shown: the saved one, or the one being saved. */
    val membersShown: Boolean = false,
    /** Whether the AppView may read the club ("Show this club in Activity Tracker"), as shown. */
    val appAccess: Boolean = true,
    /** Pending join requests, read live from the host; empty until loaded. */
    val requests: ImmutableList<ClubJoinRequest> = persistentListOf(),
    /** Whether [requests] have been read: until then the page can't say no one is waiting. */
    val requestsRead: Boolean = true,
    /** Why the last read of [requests] failed, said with Retry. */
    val requestsError: UiError? = null,
    /** How many reports wait for review, for owners, admins and moderators holding a session as the club (clubs/club-moderation). */
    val reportsWaiting: Int = 0,
    /** DIDs the club banned, whose join requests are marked. */
    val banned: ImmutableSet<String> = persistentSetOf(),
    /** The members, owners and admins first. */
    val members: ImmutableList<ClubMemberView> = persistentListOf(),
    /** Whether [members] have been read: until then nothing is claimed about who owns the club. */
    val membersRead: Boolean = true,
    /** Why the last read of [members] failed, said with Retry. */
    val membersError: UiError? = null,
    /**
     * DIDs of [members] approved here who haven't confirmed yet: they can be removed, but not given a role or the club until they confirm
     * (clubs/club-membership).
     */
    val unconfirmed: ImmutableList<String> = persistentListOf(),
    /** The invites this account sent as the club and hasn't revoked, newest first (clubs/club-invites). */
    val invites: ImmutableList<SentClubInvite> = persistentListOf(),
    /** DIDs whose invite's revoke is on its way. */
    val revoking: ImmutableSet<String> = persistentSetOf(),
    /** Narrows the members to names and handles holding it, offered from [MEMBER_FILTER_FROM] members ([offersMemberFilter]). */
    val memberFilter: TextFieldState,
    /** [memberFilter]'s text as the presenter last read it, so a native view redraws as it's typed. */
    val memberQuery: String = "",
    /** The rules, in order, as shown. */
    val rules: ImmutableList<ClubRuleView> = persistentListOf(),
    /** The rule sheet's title and text, for a new rule or the one being edited ([editingRule]). */
    val ruleTitle: TextFieldState,
    val ruleText: TextFieldState,
    /**
     * Whether both rule fields hold text, as the presenter last read them: reading them there publishes a new state as the athlete types,
     * which the native sheet's Save ([canSaveRule]) follows.
     */
    val ruleWritten: Boolean = false,
    /** Whether the rule sheet is up, adding a rule or editing [editingRule] (design D3). */
    val ruleSheetOpen: Boolean = false,
    /** Whether the club has its discussion space; null until known (clubs/club-discussions). */
    val discussionsOn: Boolean? = null,
    /** Why whether the club has discussions couldn't be read, while that isn't known, said with Retry. */
    val discussionsError: UiError? = null,
    /** Whether turning discussions on is running. */
    val turningOnDiscussions: Boolean = false,
    /** Whether this account can write as the club here; without it the page says where it can. */
    val canAct: Boolean = true,
    /** Whether a sign-in as the club is waiting on the browser. */
    val signingIn: Boolean = false,
    /** Whether any save is on its way. */
    val saving: Boolean = false,
    val error: UiError? = null,
    /** Where [error] shows: under the part whose save failed; null for one said at the top (a load, a sign-in). */
    val errorArea: ClubSettingsArea? = null,
    /** The signed-in athlete's DID: their own row offers no role menu. */
    val viewer: String = "",
    /** Whether the hand-over picker (the members it may go to) is up. */
    val choosingHandOver: Boolean = false,
    /** The member picked to hand the club to, while the confirm sheet is up. */
    val handOverTo: ClubMemberView? = null,
    /** The rule being changed in the rule sheet, by URI; null while it adds a new one. */
    val editingRule: String? = null,
    /** Whether Delete club's confirm is up. */
    val confirmingDelete: Boolean = false,
    /** Whether the warning before turning "Show this club in Activity Tracker" off is up (clubs/club-hosting). */
    val confirmingAppAccessOff: Boolean = false,
    /**
     * The Stewardship section (clubs/trail-stewards), in the Club view of an organization club for its owners and admins; null for any
     * other club or viewer.
     */
    val stewardship: StewardshipSection? = null,
    val eventSink: (ClubSettingsEvent) -> Unit = {},
) : CircuitUiState {
    /** The loaded club, typed for Swift. */
    val view: ClubView?
        get() = content.data

    /** Whether the [index]th rule can move earlier or later. */
    fun canMoveUp(index: Int): Boolean = index in 1..rules.lastIndex

    fun canMoveDown(index: Int): Boolean = index in 0 until rules.lastIndex

    private val roles: List<String>
        get() = content.data?.basic?.viewer?.roles.orEmpty()

    /** An owner: everything, plus admins, owners and handing over. */
    val isOwner: Boolean
        get() = ClubRole.OWNER in roles

    /**
     * Whether the view control is offered (design D1): an owner or admin, who has the Club view too; a moderator manages people alone and
     * gets People with no control.
     */
    val offersParts: Boolean
        get() = canEditClub

    /** The view drawn: [part], or People for a viewer offered no other. */
    val shownPart: ClubSettingsPart
        get() = if (offersParts) part else ClubSettingsPart.People

    /** The views in the control's order, as Swift reads them. */
    val parts: ImmutableList<ClubSettingsPartOption>
        get() = ClubSettingsPart.entries.map(::ClubSettingsPartOption).toImmutableList()

    /** Whether the members' filter field is offered: once the club passes [MEMBER_FILTER_FROM] members (design D2). */
    val offersMemberFilter: Boolean
        get() = members.size > MEMBER_FILTER_FROM

    /**
     * The members as listed (design D2): the viewer first, then owners, admins and moderators, then members by name, narrowed to
     * [memberQuery] while [offersMemberFilter].
     */
    val shownMembers: ImmutableList<ClubMemberView>
        get() {
            val query = memberQuery.trim().takeIf { offersMemberFilter }.orEmpty()
            return members
                .filter { query.isEmpty() || it.matches(query) }
                .sortedWith(compareBy<ClubMemberView>({ it.actor.did.value != viewer }, { rank(it) }, { nameOf(it).lowercase() }))
                .toImmutableList()
        }

    /** Whether [did]'s invite's revoke is on its way. */
    fun isRevoking(did: String): Boolean = did in revoking

    /** Whether [invite]'s revoke is on its way. Naming the type here also exports it to Swift, which reads [invites] erased. */
    fun isRevoking(invite: SentClubInvite): Boolean = invite.invitee.did.value in revoking

    /** Whether [invite]'s Revoke is offered: while the viewer may act and it isn't already on its way. */
    fun canRevoke(invite: SentClubInvite): Boolean = canAct && !isRevoking(invite)

    /** Whether [error] shows under [area]. */
    fun errorIn(area: ClubSettingsArea): UiError? = error?.takeIf { errorArea == area }

    /** [error] when it shows at the top of the page rather than under a part. */
    val pageError: UiError?
        get() = error?.takeIf { errorArea == null }

    /** Turning discussions on is offered while they're known to be off; once on they stay on (clubs/club-discussions). */
    val canTurnOnDiscussions: Boolean
        get() = discussionsOn == false && canAct && !turningOnDiscussions

    /**
     * Verified organizations is offered: the club may vouch, and the viewer owns it, since the host lets only owners write its public repo.
     */
    val offersVerifiedOrganizations: Boolean
        get() = vouchScope != null && isOwner

    /** The Verified organizations row's line, what the scope covers. */
    val verifiedOrganizationsLine: AppText?
        get() = vouchScope?.let { VouchTexts.scope(it, own = it.delegateKinds != null) }

    /** An owner or admin: profile and rules, which an admin's `authManageBasic` covers. */
    val canEditClub: Boolean
        get() = isOwner || ClubRole.ADMIN in roles

    /**
     * An owner: the join policy, the member list's visibility and app access. They write `org.atgrp.config` and the spaces' policies, which
     * only the owner role may (clubs/club-hosting); the host refuses an admin.
     */
    val canEditAccess: Boolean
        get() = isOwner

    /**
     * Who can see the club, as offered. Unlisted is marked on the club's profile, so a club without one (made in another app, no sports
     * yet) can't choose it until it has one: it would be listed in search all the same.
     */
    val visibilityOptions: ImmutableList<ChoiceOption>
        get() {
            val hasProfile = content.data?.basic?.sports?.isNotEmpty() ?: true
            if (hasProfile || visibility == ClubVisibility.UNLISTED) return ClubSettingsTexts.visibilityOptions
            return ClubSettingsTexts.visibilityOptions
                .map { if (it.key == ClubVisibility.UNLISTED) it.copy(unavailable = ClubSettingsTexts.unlistedNeedsProfile) else it }
                .toImmutableList()
        }

    /** The owners, counted for the one-owner note, the cap and the last-owner refusal. */
    val ownerCount: Int
        get() = members.count { ClubRole.OWNER in it.roles }

    /** Whether the page leads with the only-owner notice ([ClubSettingsTexts.oneOwnerTitle]), so the viewer hands over before leaving. */
    val onlyOwner: Boolean
        get() = isOwner && membersRead && ownerCount <= 1

    /** Whether People says that no one is waiting to join: only once the requests have been read. */
    val showsNoRequests: Boolean
        get() = requestsRead && requests.isEmpty()

    /** What [request] says to the club, or null. Naming the type here also exports it to Swift, which reads [requests] erased. */
    fun message(request: ClubJoinRequest): String? = request.message?.takeIf { it.isNotBlank() }

    /** Whether People leads with the reports banner. */
    val showsReportsBanner: Boolean
        get() = reportsWaiting > 0

    /** Whether [request] is from someone the club banned: its row is marked Banned. */
    fun isBanned(request: ClubJoinRequest): Boolean = request.requester.did.value in banned

    /** Whether the rule sheet can save: a title and its text. */
    val canSaveRule: Boolean
        get() = !saving && ruleTitle.text.isNotBlank() && ruleText.text.isNotBlank()

    /** Show members to anyone is offered to owners of a Public or Unlisted club; a Private club never shows its members. */
    val offersMembersShown: Boolean
        get() = isOwner && visibility != ClubVisibility.PRIVATE

    /** The visibilities, in the order the picker offers them. */
    val visibilities: ImmutableList<String>
        get() = CreateClubTexts.visibilities

    /**
     * What the viewer's role menu offers for [member]: nothing for themselves, the AppView or anyone above what they may assign, and only
     * Remove for someone yet to confirm.
     */
    fun roleChanges(member: ClubMemberView): ImmutableList<ClubRoleChange> {
        val assignable = assignable()
        // A member holding any role the viewer can't assign is out of their reach (clubs/club-membership), as is the viewer's own row.
        val held = member.roles.filter { it != ClubRole.APP }
        val reachable = member.actor.did.value != viewer && canAct && assignable.containsAll(held)
        // Someone yet to confirm can be removed, but not given a role.
        val confirmed = member.actor.did.value !in unconfirmed
        if (!reachable) return persistentListOf()
        return buildList {
            for ((role, change) in PROMOTIONS.takeIf { confirmed }.orEmpty()) {
                val roomFor = role != ClubRole.OWNER || ownerCount < MAX_OWNERS
                if (role in assignable && role !in held && roomFor) add(change)
            }
            // Back to member, though never the club's last owner.
            val demotable = held.any { it != ClubRole.MEMBER } && (ClubRole.OWNER !in held || ownerCount > 1)
            if (confirmed && demotable) add(ClubRoleChange.MakeMember)
            if (ClubRole.OWNER !in held) add(ClubRoleChange.Remove)
        }
            .toImmutableList()
    }

    /** [roleChanges] for Swift, which can't read a list of enums: each change in a class holding it. */
    fun roleOptions(member: ClubMemberView): ImmutableList<ClubRoleOption> = roleChanges(member).map(::ClubRoleOption).toImmutableList()

    /** The roles the viewer may give or take: an owner's every role, an admin's moderator and member, a moderator's member. */
    private fun assignable(): Set<String> =
        when {
            isOwner -> setOf(ClubRole.OWNER, ClubRole.ADMIN, ClubRole.MODERATOR, ClubRole.MEMBER)
            ClubRole.ADMIN in roles -> setOf(ClubRole.MODERATOR, ClubRole.MEMBER)
            ClubRole.MODERATOR in roles -> setOf(ClubRole.MEMBER)
            else -> emptySet()
        }

    /** Delete club, for owners (task 6.10): the host checks `group.configure` with their own service auth, so no session as the club. */
    val canDelete: Boolean
        get() = isOwner

    /** Whether Hand over is offered: with someone to hand the club to, while nothing is saving. */
    val canHandOver: Boolean
        get() = handOverCandidates.isNotEmpty() && !saving

    /** The members an owner can hand the club to: everyone but themselves, and those yet to confirm. */
    val handOverCandidates: ImmutableList<ClubMemberView>
        get() =
            members
                .filter { it.actor.did.value != viewer && ClubRole.OWNER !in it.roles && it.actor.did.value !in unconfirmed }
                .toImmutableList()

    private fun ClubMemberView.matches(query: String): Boolean =
        nameOf(this).contains(query, ignoreCase = true) || actor.handle.value.contains(query, ignoreCase = true)

    private fun nameOf(member: ClubMemberView): String = member.actor.shownName

    /** A member's place in the list: owners, then admins, then moderators, then everyone else. */
    private fun rank(member: ClubMemberView): Int = ROLE_ORDER.indexOfFirst { it in member.roles }.takeIf { it >= 0 } ?: ROLE_ORDER.size

    companion object {
        /** Past this many members the list gets a filter field (design D2). */
        const val MEMBER_FILTER_FROM = 20

        /** At most three owners (design D2), so a club never has more than a handful who can delete it. */
        const val MAX_OWNERS = 3

        /** Each role a member can be raised to, highest first, and the change that raises them. */
        private val PROMOTIONS =
            listOf(
                ClubRole.OWNER to ClubRoleChange.MakeOwner,
                ClubRole.ADMIN to ClubRoleChange.MakeAdmin,
                ClubRole.MODERATOR to ClubRoleChange.MakeModerator,
            )
    }
}

sealed interface ClubSettingsEvent {
    data object Back : ClubSettingsEvent

    /** The reports banner's Review: opens the club's review (clubs/club-moderation). */
    data object Review : ClubSettingsEvent

    /** Opens the organizations the club verifies (clubs/delegated-verification). */
    data object OpenVerifiedOrganizations : ClubSettingsEvent

    data object Retry : ClubSettingsEvent

    /** Shows [part] (design D1). */
    data class ViewChosen(val part: ClubSettingsPart) : ClubSettingsEvent

    data class JoinPolicyChanged(val policy: String) : ClubSettingsEvent

    /** Takes a [ClubVisibility] value, for owners. */
    data class VisibilityChanged(val visibility: String) : ClubSettingsEvent

    /** Opens Edit profile: sports, home and photos, with the name and description. */
    data object EditProfile : ClubSettingsEvent

    /** Turns Show members to anyone on or off, for owners. */
    data class MembersShownChanged(val shown: Boolean) : ClubSettingsEvent

    /** Turns app access on at once; turning it off first asks, with the warning. */
    data class AppAccessChanged(val on: Boolean) : ClubSettingsEvent

    /** Turns app access off, once the owner read the warning. */
    data object ConfirmAppAccessOff : ClubSettingsEvent

    data object CancelAppAccessOff : ClubSettingsEvent

    data class Approve(val did: String) : ClubSettingsEvent

    data class Deny(val did: String) : ClubSettingsEvent

    /** Revokes the invite this account sent to [did]. */
    data class Revoke(val did: String) : ClubSettingsEvent

    /** Opens Invite people. */
    data object InvitePeople : ClubSettingsEvent

    /** Turns discussions on for a club made before them (clubs/club-discussions). */
    data object TurnOnDiscussions : ClubSettingsEvent

    data class ChangeRole(val did: String, val change: ClubRoleChange) : ClubSettingsEvent

    /** Opens the rule sheet blank, to add a rule. */
    data object NewRule : ClubSettingsEvent

    /** Opens the rule sheet on the rule [uri]'s title and text, to change it in place. */
    data class EditRule(val uri: String) : ClubSettingsEvent

    /** Saves the rule sheet: adds its rule last, or puts the one being edited ([ClubSettingsState.editingRule]) back in its place. */
    data object SaveRule : ClubSettingsEvent

    /** Closes the rule sheet, clearing its fields. */
    data object CancelRuleEdit : ClubSettingsEvent

    data class DeleteRule(val uri: String) : ClubSettingsEvent

    /** Moves a rule one place up (or down, when [up] is false). */
    data class MoveRule(val uri: String, val up: Boolean) : ClubSettingsEvent

    /** Opens the hand-over picker: the members the club may go to. */
    data object AskHandOver : ClubSettingsEvent

    /** Picks [did] to hand the club to, which closes the picker and opens the confirm sheet. */
    data class HandOverTo(val did: String) : ClubSettingsEvent

    /** Hands the club over to the picked member; the viewer stays an admin when [stayAdmin], else leaves. */
    data class ConfirmHandOver(val stayAdmin: Boolean) : ClubSettingsEvent

    /** Closes the hand-over picker or its confirm sheet. */
    data object CancelHandOver : ClubSettingsEvent

    /** Opens Delete club's confirm. */
    data object AskDelete : ClubSettingsEvent

    data object CancelDelete : ClubSettingsEvent

    /** Deletes the club at its host for everyone, then leaves for Clubs. */
    data object ConfirmDelete : ClubSettingsEvent

    /** Signs in as the club at its host, for an owner, admin or moderator with no session as it here. */
    data object SignInAsClub : ClubSettingsEvent

    /** Opens the domain setup sheet from Your domain. */
    data object OpenDomainSetup : ClubSettingsEvent

    /** Opens the organization the club is staff of, from the Organization strip (clubs/organization-accounts). */
    data object OpenOrganization : ClubSettingsEvent

    data object CloseDomainSetup : ClubSettingsEvent

    /** Checks whether the typed domain points at the club yet. */
    data object CheckDomain : ClubSettingsEvent

    /** Makes the checked domain the club's handle. */
    data object UseDomain : ClubSettingsEvent

    /** Opens the stewardship application. */
    data object ApplyToSteward : ClubSettingsEvent

    data object DismissError : ClubSettingsEvent
}

/** The roles members are listed by, highest first. */
private val ROLE_ORDER = listOf(ClubRole.OWNER, ClubRole.ADMIN, ClubRole.MODERATOR)

/** What Manage club says (dev/shared-display-text). */
@Suppress("TooManyFunctions") // One per thing the page says, so both UIs ask the same.
object ClubSettingsTexts {
    /** The rule sheet's title: Edit rule while a rule is being edited, else Add rule. */
    fun ruleSheetTitle(editing: Boolean): AppText =
        AppText.named(if (editing) "club_settings_edit_rule_title" else "club_settings_add_rule")

    /** The view control's labels: People, Club. */
    fun part(part: ClubSettingsPart): AppText =
        AppText.named(
            when (part) {
                ClubSettingsPart.People -> "club_settings_people"
                ClubSettingsPart.Club -> "club_settings_club"
            },
        )

    /** The waiting banner, read aloud as one phrase: "2 waiting to join" (design D2, as the Inbox's). */
    fun waiting(count: Int): AppText = AppText.count("club_settings_waiting", count)

    /** The banner's lead numeral ("2"), set larger than [waitingLabel]. */
    fun waitingNumber(count: Int): AppText = AppText.whole(count)

    /** What follows the numeral: "waiting to join". */
    fun waitingLabel(count: Int): AppText = AppText.Plural("club_settings_waiting_label", count)

    /** "Join requests (2)". */
    fun requestsTitle(count: Int): AppText = AppText.named("club_settings_requests_count", AppText.whole(count))

    /** With none waiting: "No one is waiting to join". */
    val noRequests: AppText = AppText.named("club_settings_requests_none")

    /** A join request card's answers: Decline bordered, Approve filled (design D2). */
    val decline: AppText = AppText.named("club_settings_deny")

    val approve: AppText = AppText.named("club_settings_approve")

    /** "Invites waiting (2)". */
    fun invitesTitle(count: Int): AppText = AppText.named("club_settings_invites_count", AppText.whole(count))

    /** With no invites waiting, under the heading. */
    val noInvites: AppText = AppText.named("club_settings_invites_none")

    /** The heading's trailing link to Invite people. */
    val invitePeople: AppText = AppText.named("club_invite_people")

    val revoke: AppText = AppText.named("club_invite_revoke")

    /** "Members (37)", counting those loaded. */
    fun membersTitle(count: Int): AppText = AppText.named("club_settings_members_count", AppText.whole(count))

    /** The members' filter field's hint. */
    val memberFilterHint: AppText = AppText.named("club_settings_filter_members")

    /** With a filter matching no one. */
    val noMembersMatch: AppText = AppText.named("club_settings_members_none_match")

    /**
     * A member row's badge (design D2): the role as a neutral badge (none for a plain member); the viewer's own row says "You" before it,
     * so it reads as theirs at the top of the list.
     */
    fun memberBadge(member: ClubMemberView, viewer: String): AppText? {
        val role = ClubTexts.role(member.roles)
        if (member.actor.did.value != viewer) return role
        val you = AppText.named("club_settings_you")
        return role?.let { AppText.dotted(you, it) } ?: you
    }

    /** The ⋯ menu's name on a member's row, for a screen reader: "Actions for Kim Marsh" (design D8). */
    fun memberActions(member: ClubMemberView): AppText = AppText.named("club_settings_member_actions", LabelText.name(member.actor))

    /** What a rule's ⋯ menu says it is: "Actions for" its heading, the [index]th from 0. */
    fun ruleActions(rule: ClubRuleView, index: Int): AppText =
        AppText.named("club_settings_member_actions", ClubPageTexts.ruleHeading(index, rule.title))

    /** The page's title, naming the club once loaded: "Manage Lone Peak Riders" (design D1). */
    fun title(club: ClubView?): AppText =
        club?.let { AppText.named("club_manage_named", AppText.written(it.basic.displayName)) } ?: AppText.named("club_manage")

    /** Profile's one row (design D3): the name, then its sports and home under it ("Mountain biking · Draper"). */
    fun profileLine(club: ClubView): AppText? = ClubTexts.summary(club.basic)

    /** The Rules strip's title: "4 rules", or that there are none yet. */
    fun rulesTitle(count: Int): AppText =
        if (count == 0) AppText.named("club_settings_rules_none") else AppText.count("club_settings_rules_count", count)

    /** The Rules strip's line: where the rules are shown. */
    val rulesLine: AppText = AppText.named("club_settings_rules_shown")

    /** The Discussions switch's line: on, off, or not known yet. */
    fun discussionsLine(on: Boolean?): AppText? =
        when (on) {
            true -> AppText.named("club_settings_discussions_on")
            false -> AppText.named("club_settings_discussions_off")
            null -> null
        }

    /** Ownership's Delete club row's line, which says it can't be undone (design D8). */
    val deleteLine: AppText = AppText.named("club_settings_delete_line")

    /** Ownership's Hand over row and its line. */
    val handOver: AppText = AppText.named("club_settings_hand_over")
    val handOverLine: AppText = AppText.named("club_settings_hand_over_help")

    /**
     * Manage club's and Invite people's button without a session as the club on this device (design D6): Sign in as the club, or that it
     * waits for the browser while [signingIn].
     */
    fun signIn(signingIn: Boolean): AppText = ClubTexts.signIn(signingIn)

    /** The only-owner notice: "You're the only owner", then what to do about it. */
    val oneOwnerTitle: AppText = AppText.named("club_settings_one_owner")
    val oneOwnerLine: AppText = AppText.named("club_settings_one_owner_line")

    /** Why Unlisted can't be chosen yet ([ClubSettingsState.visibilityOptions]). */
    val unlistedNeedsProfile: AppText = AppText.named("club_settings_unlisted_needs_profile")

    /** Who can see the club, each with what it means: keyed by a [ClubVisibility] value. */
    val visibilityOptions: ImmutableList<ChoiceOption> =
        CreateClubTexts.visibilities
            .map { ChoiceOption(it, CreateClubTexts.visibility(it), CreateClubTexts.visibilityHelp(it)) }
            .toImmutableList()

    /** Who can join, each with what joining is like: keyed by a [JoinPolicy] value. */
    val joinOptions: ImmutableList<ChoiceOption> =
        CreateClubTexts.joinPolicies
            .map { policy ->
                ChoiceOption(
                    policy,
                    joinPolicy(policy),
                    AppText.named(
                        when (policy) {
                            JoinPolicy.OPEN -> "club_join_open_line"
                            JoinPolicy.APPROVAL -> "club_join_approval_line"
                            else -> "club_join_invite_line"
                        },
                    ),
                )
            }
            .toImmutableList()

    fun joinPolicy(policy: String): AppText =
        AppText.named(
            when (policy) {
                JoinPolicy.OPEN -> "club_join_open"
                JoinPolicy.APPROVAL -> "club_join_approval"
                else -> "club_join_invite"
            },
        )

    fun roleChange(change: ClubRoleChange): AppText =
        AppText.named(
            when (change) {
                ClubRoleChange.MakeOwner -> "club_make_owner"
                ClubRoleChange.MakeAdmin -> "club_make_admin"
                ClubRoleChange.MakeModerator -> "club_make_moderator"
                ClubRoleChange.MakeMember -> "club_make_member"
                ClubRoleChange.Remove -> "club_remove_member"
            },
        )

    /** What a join request's card says under the person (as the Inbox's cards): their message, or "Wants to join" when they wrote none. */
    fun asks(request: ClubJoinRequest): AppText =
        request.message?.takeIf { it.isNotBlank() }?.let(AppText::written) ?: AppText.named("club_settings_wants_to_join")

    /** "Delete Lone Peak Riders?" */
    fun deleteTitle(club: ClubView): AppText = AppText.named("club_delete_title", AppText.written(club.basic.displayName))

    /** "Hand Lone Peak Riders to Bob?" */
    fun handOverTitle(club: ClubView, member: ClubMemberView): AppText =
        AppText.named(
            "club_hand_over_title",
            AppText.written(club.basic.displayName),
            LabelText.name(member.actor),
        )
}
