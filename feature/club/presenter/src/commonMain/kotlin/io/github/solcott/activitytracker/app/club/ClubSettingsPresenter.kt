package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.popUntil
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubDiscussionRepository
import io.github.solcott.activitytracker.data.clubs.ClubDiscussionScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubJoinRequest
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubRuleWrite
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.SentClubInvite
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.atgrp.RuleRecord
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet

/**
 * Manage club (clubs/club-page "Managing a club"): the club from the AppView, its join requests read live from the host, the invites this
 * account sent, its members, and whether it has discussions, in a People and a Club view (redesign-club-management D1). Each change is
 * written to the host at once, one at a time; the page shows the new value while it saves and goes back to the earlier one, with the reason
 * under the part it was made in, when it fails. Handing over (owners only) makes the new owner first and steps the caller down after, then
 * leaves the page, since the caller no longer manages it as an owner.
 */
@CircuitInject(ClubSettingsScreen::class, SessionScope::class)
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod") // One event per setting, each a save with its rollback.
fun ClubSettingsPresenter(
    screen: ClubSettingsScreen,
    navigator: Navigator,
    clubs: ClubRepository,
    discussions: ClubDiscussionRepository,
    signIn: ClubSignIn,
): ClubSettingsState {
    val reload = rememberReload()
    val content = produceRetainedContentState<ClubView?>(null, reload.key) { clubs.clubOutcome(screen.club) }
    val club = content.data
    val memberFilter = rememberTextFieldState()
    val ruleTitle = rememberTextFieldState()
    val ruleText = rememberTextFieldState()
    var joinPolicy by rememberRetained { mutableStateOf<String?>(null) }
    var visibility by rememberRetained { mutableStateOf<String?>(null) }
    var part by rememberRetained { mutableStateOf(ClubSettingsPart.People) }
    var editingRule by rememberRetained { mutableStateOf<String?>(null) }
    var ruleSheetOpen by rememberRetained { mutableStateOf(false) }
    var invites by rememberRetained { mutableStateOf(emptyList<SentClubInvite>()) }
    var discussionsOn by rememberRetained { mutableStateOf<Boolean?>(null) }
    var choosingHandOver by rememberRetained { mutableStateOf(false) }
    var errorArea by rememberRetained { mutableStateOf<ClubSettingsArea?>(null) }
    var membersShown by rememberRetained { mutableStateOf<Boolean?>(null) }
    var appAccess by rememberRetained { mutableStateOf<Boolean?>(null) }
    var requests by rememberRetained { mutableStateOf(emptyList<ClubJoinRequest>()) }
    var members by rememberRetained { mutableStateOf(emptyList<ClubMemberView>()) }
    var unconfirmed by rememberRetained { mutableStateOf(emptyList<String>()) }
    var rules by rememberRetained { mutableStateOf<List<ClubRuleView>?>(null) }
    var canAct by rememberRetained { mutableStateOf(true) }
    var handOverTo by rememberRetained { mutableStateOf<ClubMemberView?>(null) }
    var confirmingDelete by rememberRetained { mutableStateOf(false) }
    var confirmingAppAccessOff by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val clubSignIn =
        rememberClubSignInFlow(
            club?.basic?.did,
            signIn,
            flights,
            onSignedIn = {
                canAct = true
                error = null
                reload.retry()
            },
            onError = {
                error = it
                errorArea = null
            },
        )

    LaunchedEffect(club?.basic?.did, reload.key) {
        val loaded = club ?: return@LaunchedEffect
        val did = loaded.basic.did
        canAct = clubs.canActAs(did)
        invites = runSuspendCatching { clubs.sentInvites(did) }.getOrDefault(invites)
        runSuspendCatching { clubs.members(did, MEMBERS_LISTED) }.onSuccess { members = it }
        if (canAct) {
            runSuspendCatching { clubs.joinRequestViews(did) }
                .onSuccess { requests = it }
                .onFailure {
                    error = uiErrorOf(UiError.Kind.LoadJoinRequests, it)
                    errorArea = ClubSettingsArea.Requests
                }
        }
        // Owners and admins turn discussions on from Club's Features; whether the club has them is asked once a load.
        if (ClubRole.OWNER in loaded.basic.viewer?.roles.orEmpty() || ClubRole.ADMIN in loaded.basic.viewer?.roles.orEmpty()) {
            runSuspendCatching { discussions.hasDiscussions(did) }.onSuccess { discussionsOn = it }
        }
    }

    val shownPolicy = joinPolicy ?: club?.basic?.joinPolicy.orEmpty()
    val shownVisibility = visibility ?: club?.basic?.visibility ?: ClubVisibility.PUBLIC
    val shownMembersShown = membersShown ?: (club?.memberListVisibility == ClubMemberListVisibility.ANYONE)
    val shownAppAccess = appAccess ?: (club?.basic?.access != ClubAccess.UNAVAILABLE)
    val shownRules = rules ?: club?.rules.orEmpty()

    /** Saves under [key] with [kind] for its failure, said under [area], running [undo] first when it fails. */
    fun save(key: Any, kind: UiError.Kind, area: ClubSettingsArea, undo: () -> Unit = {}, block: suspend (Did) -> Unit) {
        val did = club?.basic?.did ?: return
        error = null
        flights.launchAction(
            key,
            kind,
            {
                undo()
                error = it
                errorArea = area
                // The host refused the session for good (a revoked grant, or no role left that acts as the club): it's dropped, so the
                // page says where Manage club can be done instead of offering controls that can't save.
                if (it.kind == UiError.Kind.ClubSessionMissing) canAct = false
            },
        ) {
            block(did)
        }
    }

    fun saveRules(next: List<ClubRuleView>, deleted: ClubRuleView? = null) {
        val before = rules
        rules = next
        save(RULES, UiError.Kind.SaveClub, ClubSettingsArea.Rules, { rules = before }) { did ->
            deleted?.let { clubs.deleteRule(did, it.uri.substringAfterLast('/')) }
            val written =
                clubs.saveRules(
                    did,
                    next.map { rule ->
                        ClubRuleWrite(rule.uri.substringAfterLast('/').ifEmpty { null }, RuleRecord(rule.title, rule.text))
                    },
                )
            rules =
                next.zip(written) { rule, rkey ->
                    rule.copy(uri = "at:space/$did/${Nsid.ATGRP_MEMBERS}/self/$did/${Nsid.ATGRP_RULE}/$rkey")
                }
        }
    }

    /** Turns discussions on as the club; a session as it from before discussions signs in as it again first. */
    fun turnOnDiscussions() {
        val did = club?.basic?.did ?: return
        error = null
        flights.launch(DISCUSSIONS) {
            runSuspendCatching { clubs.turnOnDiscussions(did) }
                .onSuccess { discussionsOn = true }
                .onFailure { e ->
                    if (e is ClubDiscussionScopeMissingException) {
                        clubSignIn.start()
                    } else {
                        error = uiErrorOf(UiError.Kind.TurnOnDiscussions, e)
                        errorArea = ClubSettingsArea.Features
                    }
                }
        }
    }

    val memberQuery = memberFilter.text.toString()

    return ClubSettingsState(
        content = content,
        part = part,
        joinPolicy = shownPolicy,
        visibility = shownVisibility,
        membersShown = shownMembersShown,
        appAccess = shownAppAccess,
        requests = requests.toImmutableList(),
        members = members.toImmutableList(),
        unconfirmed = unconfirmed.toImmutableList(),
        invites = invites.toImmutableList(),
        revoking = flights.runningAmong(invites.map { REVOKE + it.invitee.did.value }).map { it.removePrefix(REVOKE) }.toImmutableSet(),
        memberFilter = memberFilter,
        memberQuery = memberQuery,
        ruleWritten = ruleTitle.text.isNotBlank() && ruleText.text.isNotBlank(),
        rules = shownRules.toImmutableList(),
        ruleTitle = ruleTitle,
        ruleText = ruleText,
        ruleSheetOpen = ruleSheetOpen,
        discussionsOn = discussionsOn,
        turningOnDiscussions = flights.isRunning(DISCUSSIONS),
        canAct = canAct,
        signingIn = clubSignIn.signingIn,
        saving = flights.isRunning(SAVE) || flights.isRunning(RULES) || flights.isRunning(HANDOVER) || flights.isRunning(DELETE),
        error = error,
        errorArea = errorArea.takeIf { error != null },
        viewer = clubs.athlete.value,
        choosingHandOver = choosingHandOver,
        handOverTo = handOverTo,
        confirmingDelete = confirmingDelete,
        confirmingAppAccessOff = confirmingAppAccessOff,
        editingRule = editingRule,
    ) { event ->
        when (event) {
            ClubSettingsEvent.Back -> navigator.pop()
            ClubSettingsEvent.Retry -> reload.retry()
            is ClubSettingsEvent.ViewChosen -> part = event.part
            is ClubSettingsEvent.JoinPolicyChanged -> {
                val before = joinPolicy
                joinPolicy = event.policy
                save(SAVE, UiError.Kind.SaveClub, ClubSettingsArea.Access, { joinPolicy = before }) { did ->
                    clubs.saveJoinPolicy(did, event.policy)
                }
            }
            is ClubSettingsEvent.VisibilityChanged -> {
                val before = visibility
                val shownBefore = membersShown
                visibility = event.visibility
                // A Private club stops showing its members (ClubRepository.saveVisibility).
                if (event.visibility == ClubVisibility.PRIVATE) membersShown = false
                save(
                    SAVE,
                    UiError.Kind.SaveClub,
                    ClubSettingsArea.Access,
                    {
                        visibility = before
                        membersShown = shownBefore
                    },
                ) { did ->
                    clubs.saveVisibility(did, event.visibility)
                }
            }
            is ClubSettingsEvent.MembersShownChanged -> {
                val before = membersShown
                membersShown = event.shown
                save(SAVE, UiError.Kind.SaveClub, ClubSettingsArea.Access, { membersShown = before }) { did ->
                    clubs.saveMembersShown(did, event.shown)
                }
            }
            ClubSettingsEvent.EditProfile -> club?.let { navigator.goTo(EditClubProfileScreen(it.basic.did.value)) }
            is ClubSettingsEvent.AppAccessChanged ->
                if (event.on) {
                    val before = appAccess
                    appAccess = true
                    save(SAVE, UiError.Kind.SaveClub, ClubSettingsArea.Access, { appAccess = before }) { did ->
                        clubs.saveAppAccess(did, true, shownPolicy)
                    }
                } else {
                    confirmingAppAccessOff = true
                }
            ClubSettingsEvent.ConfirmAppAccessOff -> {
                confirmingAppAccessOff = false
                val before = appAccess
                appAccess = false
                save(SAVE, UiError.Kind.SaveClub, ClubSettingsArea.Access, { appAccess = before }) { did ->
                    clubs.saveAppAccess(did, false, shownPolicy)
                }
            }
            ClubSettingsEvent.CancelAppAccessOff -> confirmingAppAccessOff = false
            is ClubSettingsEvent.Approve -> {
                val request = requests.firstOrNull { it.requester.did.value == event.did } ?: return@ClubSettingsState
                save(event.did, UiError.Kind.AnswerJoinRequest, ClubSettingsArea.Requests) { did ->
                    clubs.approve(did, request.requester.did)
                    requests = requests - request
                    members = members + ClubMemberView(request.requester, listOf(ClubRole.MEMBER))
                    unconfirmed = unconfirmed + request.requester.did.value
                }
            }
            is ClubSettingsEvent.Deny -> {
                val request = requests.firstOrNull { it.requester.did.value == event.did } ?: return@ClubSettingsState
                save(event.did, UiError.Kind.AnswerJoinRequest, ClubSettingsArea.Requests) { did ->
                    clubs.denyJoinRequest(did, request.requester.did)
                    requests = requests - request
                }
            }
            is ClubSettingsEvent.Revoke -> {
                val invite = invites.firstOrNull { it.invitee.did.value == event.did } ?: return@ClubSettingsState
                save(REVOKE + event.did, UiError.Kind.RevokeClubInvite, ClubSettingsArea.Invites) { did ->
                    clubs.revokeInvite(did, invite)
                    invites = invites - invite
                }
            }
            ClubSettingsEvent.InvitePeople -> club?.let { navigator.goTo(ClubInvitePeopleScreen(it.basic.did.value)) }
            ClubSettingsEvent.TurnOnDiscussions -> turnOnDiscussions()
            is ClubSettingsEvent.ChangeRole -> {
                val member = members.firstOrNull { it.actor.did.value == event.did } ?: return@ClubSettingsState
                if (event.did in unconfirmed && event.change != ClubRoleChange.Remove) return@ClubSettingsState
                save(event.did, UiError.Kind.ChangeClubRole, ClubSettingsArea.Members) { did ->
                    if (event.change == ClubRoleChange.Remove) {
                        clubs.remove(did, member.actor.did)
                        members = members - member
                        unconfirmed = unconfirmed - member.actor.did.value
                    } else {
                        val roles = rolesAfter(event.change)
                        clubs.saveRoles(did, member.actor.did, roles)
                        members = members.map { if (it == member) it.copy(roles = roles + ClubRole.MEMBER) else it }
                    }
                }
            }
            ClubSettingsEvent.NewRule -> {
                editingRule = null
                ruleTitle.setTextAndPlaceCursorAtEnd("")
                ruleText.setTextAndPlaceCursorAtEnd("")
                ruleSheetOpen = true
            }
            ClubSettingsEvent.SaveRule -> {
                if (ruleTitle.text.isBlank() || ruleText.text.isBlank()) return@ClubSettingsState
                val typed = ClubRuleView(editingRule.orEmpty(), ruleTitle.text.toString().trim(), ruleText.text.toString().trim())
                val editing = editingRule?.let { uri -> shownRules.indexOfFirst { it.uri == uri } }?.takeIf { it >= 0 }
                ruleTitle.setTextAndPlaceCursorAtEnd("")
                ruleText.setTextAndPlaceCursorAtEnd("")
                editingRule = null
                ruleSheetOpen = false
                // An edited rule keeps its place and rkey; a new one goes last.
                saveRules(if (editing != null) shownRules.toMutableList().apply { set(editing, typed) } else shownRules + typed)
            }
            is ClubSettingsEvent.EditRule -> {
                val rule = shownRules.firstOrNull { it.uri == event.uri } ?: return@ClubSettingsState
                editingRule = rule.uri
                ruleTitle.setTextAndPlaceCursorAtEnd(rule.title)
                ruleText.setTextAndPlaceCursorAtEnd(rule.text)
                ruleSheetOpen = true
            }
            ClubSettingsEvent.CancelRuleEdit -> {
                editingRule = null
                ruleSheetOpen = false
                ruleTitle.setTextAndPlaceCursorAtEnd("")
                ruleText.setTextAndPlaceCursorAtEnd("")
            }
            is ClubSettingsEvent.DeleteRule -> {
                val rule = shownRules.firstOrNull { it.uri == event.uri } ?: return@ClubSettingsState
                saveRules(shownRules - rule, deleted = rule)
            }
            is ClubSettingsEvent.MoveRule -> {
                val index = shownRules.indexOfFirst { it.uri == event.uri }
                val target = if (event.up) index - 1 else index + 1
                if (index < 0 || target !in shownRules.indices) return@ClubSettingsState
                saveRules(shownRules.toMutableList().apply { add(target, removeAt(index)) })
            }
            ClubSettingsEvent.AskHandOver -> choosingHandOver = true
            is ClubSettingsEvent.HandOverTo -> {
                choosingHandOver = false
                handOverTo = members.firstOrNull { it.actor.did.value == event.did && event.did !in unconfirmed }
            }
            ClubSettingsEvent.CancelHandOver -> {
                choosingHandOver = false
                handOverTo = null
            }
            is ClubSettingsEvent.ConfirmHandOver -> {
                val to = handOverTo ?: return@ClubSettingsState
                val owners = members.count { ClubRole.OWNER in it.roles }
                save(HANDOVER, UiError.Kind.HandOverClub, ClubSettingsArea.Ownership) { did ->
                    clubs.handOver(did, to, event.stayAdmin, owners)
                    handOverTo = null
                    navigator.pop()
                }
            }
            ClubSettingsEvent.AskDelete -> confirmingDelete = true
            ClubSettingsEvent.CancelDelete -> confirmingDelete = false
            ClubSettingsEvent.ConfirmDelete -> {
                confirmingDelete = false
                save(DELETE, UiError.Kind.DeleteClub, ClubSettingsArea.Ownership) { did ->
                    clubs.delete(did)
                    navigator.popUntil { it is ClubsHomeScreen }
                }
            }
            ClubSettingsEvent.SignInAsClub -> clubSignIn.start()
            ClubSettingsEvent.DismissError -> error = null
        }
    }
}

/** A member's roles after [change], without `member`, which every membership holds. */
private fun rolesAfter(change: ClubRoleChange): List<String> =
    when (change) {
        ClubRoleChange.MakeOwner -> listOf(ClubRole.OWNER)
        ClubRoleChange.MakeAdmin -> listOf(ClubRole.ADMIN)
        ClubRoleChange.MakeModerator -> listOf(ClubRole.MODERATOR)
        ClubRoleChange.MakeMember,
        ClubRoleChange.Remove -> emptyList()
    }

private const val MEMBERS_LISTED = 100

/** An access or app-access save. */
private object SAVE

/** Turning discussions on. */
private object DISCUSSIONS

/** A revoke's flight key, before the invitee's DID: apart from a request or role change of the same person. */
private const val REVOKE = "revoke:"

/** A rules change. */
private object RULES

private object HANDOVER

/** Deleting the club. */
private object DELETE
