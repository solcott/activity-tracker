package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.data.clubs.ClubJoinRequest
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.ContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Manage club (clubs/club-page "Managing a club"), for its owners, admins and moderators: each section shows only what the viewer's roles
 * can change. Every change is saved to the club's host at once; a failure leaves the earlier value shown and says what failed. [club] is
 * its DID or handle.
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

/** One of a member's role menu choices, as Swift reads them (`ClubSettingsState.roleOptions`). */
@Immutable data class ClubRoleOption(val change: ClubRoleChange)

@Immutable
data class ClubSettingsState(
    /** The club as the AppView serves it to the viewer, loaded (ui/content-loading). */
    val content: ContentState<ClubView?> = ContentState(null),
    /** The club's name, for Profile. */
    val name: TextFieldState,
    /** What the club says about itself, for Profile. */
    val about: TextFieldState,
    /** The join policy shown: the saved one, or the one being saved. */
    val joinPolicy: String = JoinPolicy.APPROVAL,
    /** A [ClubVisibility] value, as shown: the saved one, or the one being saved. */
    val visibility: String = ClubVisibility.PUBLIC,
    /** Whether anyone may see the members, as shown. */
    val membersPublic: Boolean = false,
    /** Whether the AppView may read the club ("Show this club in Activity Tracker"), as shown. */
    val appAccess: Boolean = true,
    /** Pending join requests, read live from the host; empty until loaded. */
    val requests: ImmutableList<ClubJoinRequest> = persistentListOf(),
    /** The members, owners and admins first. */
    val members: ImmutableList<ClubMemberView> = persistentListOf(),
    /**
     * DIDs of [members] approved here who haven't confirmed yet: they can be removed, but not given a role or the club until they confirm
     * (clubs/club-membership).
     */
    val unconfirmed: ImmutableList<String> = persistentListOf(),
    /** The rules, in order, as shown. */
    val rules: ImmutableList<ClubRuleView> = persistentListOf(),
    /** A new rule's title and text. */
    val ruleTitle: TextFieldState,
    val ruleText: TextFieldState,
    /** Whether this account can write as the club here; without it the page says where it can. */
    val canAct: Boolean = true,
    /** Whether a sign-in as the club is waiting on the browser. */
    val signingIn: Boolean = false,
    /** Whether any save is on its way. */
    val saving: Boolean = false,
    val error: UiError? = null,
    /** The signed-in athlete's DID: their own row offers no role menu. */
    val viewer: String = "",
    /** The member picked to hand the club to, while the confirm sheet is up. */
    val handOverTo: ClubMemberView? = null,
    /** The rule being changed in the rule fields, by URI; null while they add a new one. */
    val editingRule: String? = null,
    /** Whether Delete club's confirm is up. */
    val confirmingDelete: Boolean = false,
    /** Whether the warning before turning "Show this club in Activity Tracker" off is up (clubs/club-hosting). */
    val confirmingAppAccessOff: Boolean = false,
    val eventSink: (ClubSettingsEvent) -> Unit = {},
) : CircuitUiState {
    /** The loaded club, typed for Swift. */
    val view: ClubView?
        get() = content.data

    private val roles: List<String>
        get() = content.data?.basic?.viewer?.roles.orEmpty()

    /** An owner: everything, plus admins, owners and handing over. */
    val isOwner: Boolean
        get() = ClubRole.OWNER in roles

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
        get() = isOwner && ownerCount <= 1

    /** Whether Profile can save: a name, and something changed. */
    val canSaveProfile: Boolean
        get() {
            val club = content.data ?: return false
            val nameNow = name.text.toString().trim()
            return !saving &&
                nameNow.isNotEmpty() &&
                (nameNow != club.basic.displayName || about.text.toString().trim() != club.description.orEmpty())
        }

    /** What [request] says to the club, or null. Naming the type here also exports it to Swift, which reads [requests] erased. */
    fun message(request: ClubJoinRequest): String? = request.message?.takeIf { it.isNotBlank() }

    /** Whether a new rule can be added, or the one being edited saved: a title and its text. */
    val canAddRule: Boolean
        get() = !saving && ruleTitle.text.isNotBlank() && ruleText.text.isNotBlank()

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

    /** The members an owner can hand the club to: everyone but themselves, and those yet to confirm. */
    val handOverCandidates: ImmutableList<ClubMemberView>
        get() =
            members
                .filter { it.actor.did.value != viewer && ClubRole.OWNER !in it.roles && it.actor.did.value !in unconfirmed }
                .toImmutableList()

    /** Whether the members list is shown to anyone, as its picker names it. */
    val membersPublicValue: String
        get() = if (membersPublic) ClubMemberListVisibility.ANYONE else ClubMemberListVisibility.MEMBERS

    /** What choosing [key], one of [ClubSettingsTexts.membersOptions], sends. */
    fun membersChosen(key: String): ClubSettingsEvent = ClubSettingsEvent.MembersPublicChanged(key == ClubMemberListVisibility.ANYONE)

    companion object {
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

    data object Retry : ClubSettingsEvent

    data object SaveProfile : ClubSettingsEvent

    data class JoinPolicyChanged(val policy: String) : ClubSettingsEvent

    /** Takes a [ClubVisibility] value, for owners. */
    data class VisibilityChanged(val visibility: String) : ClubSettingsEvent

    /** Opens Edit profile: sports, home and photos, with the name and description. */
    data object EditProfile : ClubSettingsEvent

    data class MembersPublicChanged(val public: Boolean) : ClubSettingsEvent

    /** Turns app access on at once; turning it off first asks, with the warning. */
    data class AppAccessChanged(val on: Boolean) : ClubSettingsEvent

    /** Turns app access off, once the owner read the warning. */
    data object ConfirmAppAccessOff : ClubSettingsEvent

    data object CancelAppAccessOff : ClubSettingsEvent

    data class Approve(val did: String) : ClubSettingsEvent

    data class Deny(val did: String) : ClubSettingsEvent

    data class ChangeRole(val did: String, val change: ClubRoleChange) : ClubSettingsEvent

    /** Adds the rule typed in, or saves the one being edited ([ClubSettingsState.editingRule]) in its place. */
    data object AddRule : ClubSettingsEvent

    /** Puts the rule [uri]'s title and text in the rule fields, to change it in place. */
    data class EditRule(val uri: String) : ClubSettingsEvent

    /** Stops editing a rule, clearing the fields. */
    data object CancelRuleEdit : ClubSettingsEvent

    data class DeleteRule(val uri: String) : ClubSettingsEvent

    /** Moves a rule one place up (or down, when [up] is false). */
    data class MoveRule(val uri: String, val up: Boolean) : ClubSettingsEvent

    /** Picks [did] to hand the club to, which opens the confirm sheet. */
    data class HandOverTo(val did: String) : ClubSettingsEvent

    /** Hands the club over to the picked member; the viewer stays an admin when [stayAdmin], else leaves. */
    data class ConfirmHandOver(val stayAdmin: Boolean) : ClubSettingsEvent

    data object CancelHandOver : ClubSettingsEvent

    /** Opens Delete club's confirm. */
    data object AskDelete : ClubSettingsEvent

    data object CancelDelete : ClubSettingsEvent

    /** Deletes the club at its host for everyone, then leaves for Clubs. */
    data object ConfirmDelete : ClubSettingsEvent

    /** Signs in as the club at its host, for an owner, admin or moderator with no session as it here. */
    data object SignInAsClub : ClubSettingsEvent

    data object DismissError : ClubSettingsEvent
}

/** What Manage club says (dev/shared-display-text). */
object ClubSettingsTexts {
    /** The rule form's button: Save rule while a rule is being edited, else Add rule. */
    fun ruleAction(editing: Boolean): AppText = AppText.named(if (editing) "club_settings_save_rule" else "club_settings_add_rule")

    /**
     * Manage club's and Invite people's button without a session as the club on this device (design D6): Sign in as the club, or that it
     * waits for the browser while [signingIn].
     */
    fun signIn(signingIn: Boolean): AppText = AppText.named(if (signingIn) "club_signing_in" else "club_sign_in_as")

    /** The Profile card's strip, which opens to the name and description fields and Save. */
    val nameAndDescription: AppText = AppText.named("club_settings_name_description")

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

    /**
     * Who can see the members, each with what it means: keyed by a [ClubMemberListVisibility] value, as
     * [ClubSettingsState.membersPublicValue].
     */
    val membersOptions: ImmutableList<ChoiceOption> =
        persistentListOf(
            ChoiceOption(ClubMemberListVisibility.MEMBERS, membersVisibility(false), AppText.named("club_members_only_line")),
            ChoiceOption(ClubMemberListVisibility.ANYONE, membersVisibility(true), AppText.named("club_members_anyone_line")),
        )

    fun joinPolicy(policy: String): AppText =
        AppText.named(
            when (policy) {
                JoinPolicy.OPEN -> "club_join_open"
                JoinPolicy.APPROVAL -> "club_join_approval"
                else -> "club_join_invite"
            },
        )

    fun membersVisibility(public: Boolean): AppText =
        AppText.named(if (public) "create_club_members_anyone" else "create_club_members_only")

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

    /** What a join request's card says under the person: their message, or "Wants to join" when they wrote none. */
    fun asks(request: ClubJoinRequest): AppText =
        request.message?.takeIf { it.isNotBlank() }?.let(AppText::written) ?: AppText.named("club_settings_wants_to_join")

    /** "Delete Lone Peak Riders?" */
    fun deleteTitle(club: String): AppText = AppText.named("club_delete_title", AppText.written(club))

    /** "Hand Lone Peak Riders to Bob?" */
    fun handOverTitle(club: String, member: ClubMemberView): AppText =
        AppText.named("club_hand_over_title", AppText.written(club), AppText.written(member.actor.displayName ?: member.actor.handle.value))
}
