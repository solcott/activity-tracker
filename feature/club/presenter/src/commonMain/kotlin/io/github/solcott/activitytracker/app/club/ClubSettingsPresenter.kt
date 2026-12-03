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
import io.github.solcott.activitytracker.data.clubs.ClubJoinRequest
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubRuleWrite
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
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

/**
 * Manage club (clubs/club-page "Managing a club"): the club from the AppView, its join requests read live from the host, and its members.
 * Each change is written to the host at once, one at a time; the page shows the new value while it saves and goes back to the earlier one,
 * with the reason, when it fails. Handing over (owners only) makes the new owner first and steps the caller down after, then leaves the
 * page, since the caller no longer manages it as an owner.
 */
@CircuitInject(ClubSettingsScreen::class, SessionScope::class)
@Composable
@Suppress("LongMethod", "CyclomaticComplexMethod") // One event per setting, each a save with its rollback.
fun ClubSettingsPresenter(
    screen: ClubSettingsScreen,
    navigator: Navigator,
    clubs: ClubRepository,
    signIn: ClubSignIn,
): ClubSettingsState {
    val reload = rememberReload()
    val content = produceRetainedContentState<ClubView?>(null, reload.key) { clubs.clubOutcome(screen.club) }
    val club = content.data
    val name = rememberTextFieldState()
    val about = rememberTextFieldState()
    val ruleTitle = rememberTextFieldState()
    val ruleText = rememberTextFieldState()
    var joinPolicy by rememberRetained { mutableStateOf<String?>(null) }
    var visibility by rememberRetained { mutableStateOf<String?>(null) }
    var editingRule by rememberRetained { mutableStateOf<String?>(null) }
    var membersPublic by rememberRetained { mutableStateOf<Boolean?>(null) }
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
            onError = { error = it },
        )

    LaunchedEffect(club?.basic?.did, reload.key) {
        val loaded = club ?: return@LaunchedEffect
        val did = loaded.basic.did
        name.setTextAndPlaceCursorAtEnd(loaded.basic.displayName)
        about.setTextAndPlaceCursorAtEnd(loaded.description.orEmpty())
        canAct = clubs.canActAs(did)
        runSuspendCatching { clubs.members(did, MEMBERS_LISTED) }.onSuccess { members = it }
        if (canAct) {
            runSuspendCatching { clubs.joinRequestViews(did) }
                .onSuccess { requests = it }
                .onFailure { error = uiErrorOf(UiError.Kind.LoadJoinRequests, it) }
        }
    }

    val shownPolicy = joinPolicy ?: club?.basic?.joinPolicy.orEmpty()
    val shownVisibility = visibility ?: club?.basic?.visibility ?: ClubVisibility.PUBLIC
    val shownMembersPublic = membersPublic ?: (club?.memberListVisibility == ClubMemberListVisibility.ANYONE)
    val shownAppAccess = appAccess ?: (club?.basic?.access != ClubAccess.UNAVAILABLE)
    val shownRules = rules ?: club?.rules.orEmpty()

    /** Saves under [key] with [kind] for its failure, running [undo] first when it fails. */
    fun save(key: Any, kind: UiError.Kind, undo: () -> Unit = {}, block: suspend (Did) -> Unit) {
        val did = club?.basic?.did ?: return
        error = null
        flights.launchAction(
            key,
            kind,
            {
                undo()
                error = it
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
        save(RULES, UiError.Kind.SaveClub, { rules = before }) { did ->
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

    return ClubSettingsState(
        content = content,
        name = name,
        about = about,
        joinPolicy = shownPolicy,
        visibility = shownVisibility,
        membersPublic = shownMembersPublic,
        appAccess = shownAppAccess,
        requests = requests.toImmutableList(),
        members = members.toImmutableList(),
        unconfirmed = unconfirmed.toImmutableList(),
        rules = shownRules.toImmutableList(),
        ruleTitle = ruleTitle,
        ruleText = ruleText,
        canAct = canAct,
        signingIn = clubSignIn.signingIn,
        saving = flights.isRunning(SAVE) || flights.isRunning(RULES) || flights.isRunning(HANDOVER) || flights.isRunning(DELETE),
        error = error,
        viewer = clubs.athlete.value,
        handOverTo = handOverTo,
        confirmingDelete = confirmingDelete,
        confirmingAppAccessOff = confirmingAppAccessOff,
        editingRule = editingRule,
    ) { event ->
        when (event) {
            ClubSettingsEvent.Back -> navigator.pop()
            ClubSettingsEvent.Retry -> reload.retry()
            ClubSettingsEvent.SaveProfile -> {
                val current = club ?: return@ClubSettingsState
                save(SAVE, UiError.Kind.SaveClub) { did -> clubs.saveAbout(did, current, name.text.toString(), about.text.toString()) }
            }
            is ClubSettingsEvent.JoinPolicyChanged -> {
                val before = joinPolicy
                joinPolicy = event.policy
                save(SAVE, UiError.Kind.SaveClub, { joinPolicy = before }) { did -> clubs.saveJoinPolicy(did, event.policy) }
            }
            is ClubSettingsEvent.VisibilityChanged -> {
                val before = visibility
                val membersBefore = membersPublic
                visibility = event.visibility
                // A Private club closes its members list too (ClubRepository.saveVisibility).
                if (event.visibility == ClubVisibility.PRIVATE) membersPublic = false
                save(
                    SAVE,
                    UiError.Kind.SaveClub,
                    {
                        visibility = before
                        membersPublic = membersBefore
                    },
                ) { did ->
                    clubs.saveVisibility(did, event.visibility)
                }
            }
            ClubSettingsEvent.EditProfile -> club?.let { navigator.goTo(EditClubProfileScreen(it.basic.did.value)) }
            is ClubSettingsEvent.MembersPublicChanged -> {
                val before = membersPublic
                membersPublic = event.public
                save(SAVE, UiError.Kind.SaveClub, { membersPublic = before }) { did -> clubs.saveMembersPublic(did, event.public) }
            }
            is ClubSettingsEvent.AppAccessChanged ->
                if (event.on) {
                    val before = appAccess
                    appAccess = true
                    save(SAVE, UiError.Kind.SaveClub, { appAccess = before }) { did -> clubs.saveAppAccess(did, true, shownPolicy) }
                } else {
                    confirmingAppAccessOff = true
                }
            ClubSettingsEvent.ConfirmAppAccessOff -> {
                confirmingAppAccessOff = false
                val before = appAccess
                appAccess = false
                save(SAVE, UiError.Kind.SaveClub, { appAccess = before }) { did -> clubs.saveAppAccess(did, false, shownPolicy) }
            }
            ClubSettingsEvent.CancelAppAccessOff -> confirmingAppAccessOff = false
            is ClubSettingsEvent.Approve -> {
                val request = requests.firstOrNull { it.requester.did.value == event.did } ?: return@ClubSettingsState
                save(event.did, UiError.Kind.AnswerJoinRequest) { did ->
                    clubs.approve(did, request.requester.did)
                    requests = requests - request
                    members = members + ClubMemberView(request.requester, listOf(ClubRole.MEMBER))
                    unconfirmed = unconfirmed + request.requester.did.value
                }
            }
            is ClubSettingsEvent.Deny -> {
                val request = requests.firstOrNull { it.requester.did.value == event.did } ?: return@ClubSettingsState
                save(event.did, UiError.Kind.AnswerJoinRequest) { did ->
                    clubs.denyJoinRequest(did, request.requester.did)
                    requests = requests - request
                }
            }
            is ClubSettingsEvent.ChangeRole -> {
                val member = members.firstOrNull { it.actor.did.value == event.did } ?: return@ClubSettingsState
                if (event.did in unconfirmed && event.change != ClubRoleChange.Remove) return@ClubSettingsState
                save(event.did, UiError.Kind.ChangeClubRole) { did ->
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
            ClubSettingsEvent.AddRule -> {
                val typed = ClubRuleView(editingRule.orEmpty(), ruleTitle.text.toString().trim(), ruleText.text.toString().trim())
                val editing = editingRule?.let { uri -> shownRules.indexOfFirst { it.uri == uri } }?.takeIf { it >= 0 }
                ruleTitle.setTextAndPlaceCursorAtEnd("")
                ruleText.setTextAndPlaceCursorAtEnd("")
                editingRule = null
                // An edited rule keeps its place and rkey; a new one goes last.
                saveRules(if (editing != null) shownRules.toMutableList().apply { set(editing, typed) } else shownRules + typed)
            }
            is ClubSettingsEvent.EditRule -> {
                val rule = shownRules.firstOrNull { it.uri == event.uri } ?: return@ClubSettingsState
                editingRule = rule.uri
                ruleTitle.setTextAndPlaceCursorAtEnd(rule.title)
                ruleText.setTextAndPlaceCursorAtEnd(rule.text)
            }
            ClubSettingsEvent.CancelRuleEdit -> {
                editingRule = null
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
            is ClubSettingsEvent.HandOverTo -> handOverTo = members.firstOrNull {
                    it.actor.did.value == event.did && event.did !in unconfirmed
                }
            ClubSettingsEvent.CancelHandOver -> handOverTo = null
            is ClubSettingsEvent.ConfirmHandOver -> {
                val to = handOverTo ?: return@ClubSettingsState
                val owners = members.count { ClubRole.OWNER in it.roles }
                save(HANDOVER, UiError.Kind.HandOverClub) { did ->
                    clubs.handOver(did, to, event.stayAdmin, owners)
                    handOverTo = null
                    navigator.pop()
                }
            }
            ClubSettingsEvent.AskDelete -> confirmingDelete = true
            ClubSettingsEvent.CancelDelete -> confirmingDelete = false
            ClubSettingsEvent.ConfirmDelete -> {
                confirmingDelete = false
                save(DELETE, UiError.Kind.DeleteClub) { did ->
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

/** A profile, access or app-access save. */
private object SAVE

/** A rules change. */
private object RULES

private object HANDOVER

/** Deleting the club. */
private object DELETE
