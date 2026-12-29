package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.popUntil
import io.github.solcott.activitytracker.app.OptimisticSetting
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.rememberOptimisticSetting
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.settings.VerifiedOrganizationsScreen
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubDiscussionRepository
import io.github.solcott.activitytracker.data.clubs.ClubDiscussionScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubDomainNotPointingException
import io.github.solcott.activitytracker.data.clubs.ClubJoinRequest
import io.github.solcott.activitytracker.data.clubs.ClubModerationRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubRuleWrite
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.SentClubInvite
import io.github.solcott.activitytracker.data.clubs.VouchRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubMemberListVisibility
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import io.github.solcott.activitytracker.lexicon.app.ClubView
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.lexicon.app.actsForOrganization
import io.github.solcott.activitytracker.lexicon.app.viewerOwnsOrAdmins
import io.github.solcott.activitytracker.lexicon.atgrp.RuleRecord
import io.github.solcott.activitytracker.textfield.clearText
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
    moderation: ClubModerationRepository,
    signIn: ClubSignIn,
    vouches: VouchRepository,
): ClubSettingsState {
    val reload = rememberReload()
    val content = produceRetainedContentState<ClubView?>(null, reload.key) { clubs.clubOutcome(screen.club) }
    val club = content.data
    val memberFilter = rememberTextFieldState()
    // Stewardship (clubs/trail-stewards): the domain setup sheet's field, and the domain its last check answered for.
    val domainField = rememberTextFieldState()
    var domainSetupOpen by rememberRetained { mutableStateOf(false) }
    var checkedDomain by rememberRetained { mutableStateOf<Pair<String, Boolean>?>(null) }
    var domainError by rememberRetained { mutableStateOf<UiError?>(null) }
    val ruleTitle = rememberTextFieldState()
    val ruleText = rememberTextFieldState()
    var part by rememberRetained { mutableStateOf(ClubSettingsPart.People) }
    var editingRule by rememberRetained { mutableStateOf<String?>(null) }
    var ruleSheetOpen by rememberRetained { mutableStateOf(false) }
    var invites by rememberRetained { mutableStateOf(emptyList<SentClubInvite>()) }
    var discussionsOn by rememberRetained { mutableStateOf<Boolean?>(null) }
    var choosingHandOver by rememberRetained { mutableStateOf(false) }
    var errorArea by rememberRetained { mutableStateOf<ClubSettingsArea?>(null) }
    var vouchScope by rememberRetained { mutableStateOf<VouchScope?>(null) }
    // The requests and members are null until read; why a read failed is kept apart from [error], which a save clears.
    var requests by rememberRetained { mutableStateOf<List<ClubJoinRequest>?>(null) }
    var requestsError by rememberRetained { mutableStateOf<UiError?>(null) }
    var membersError by rememberRetained { mutableStateOf<UiError?>(null) }
    var discussionsError by rememberRetained { mutableStateOf<UiError?>(null) }
    var reportsWaiting by rememberRetained { mutableIntStateOf(0) }
    var banned by rememberRetained { mutableStateOf(emptySet<String>()) }
    var members by rememberRetained { mutableStateOf<List<ClubMemberView>?>(null) }
    var unconfirmed by rememberRetained { mutableStateOf(emptyList<String>()) }
    var rules by rememberRetained { mutableStateOf<List<ClubRuleView>?>(null) }
    var canAct by rememberRetained { mutableStateOf(true) }
    var handOverTo by rememberRetained { mutableStateOf<ClubMemberView?>(null) }
    var confirmingDelete by rememberRetained { mutableStateOf(false) }
    var confirmingAppAccessOff by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    // The access choices, saved one at a time between them (one key), each showing what it saved: the AppView's club catches up only when
    // it's read again.
    val policySetting = rememberOptimisticSetting<String>(flights, SAVE, keepSaved = true)
    val visibilitySetting = rememberOptimisticSetting<String>(flights, SAVE, keepSaved = true)
    val membersShownSetting = rememberOptimisticSetting<Boolean>(flights, SAVE, keepSaved = true)
    val appAccessSetting = rememberOptimisticSetting<Boolean>(flights, SAVE, keepSaved = true)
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
        membersError = null
        runSuspendCatching { clubs.members(did, MEMBERS_LISTED) }
            .onSuccess { members = it }
            .onFailure { membersError = uiErrorOf(UiError.Kind.LoadClub, it) }
        // A club of an organization kind may vouch (clubs/delegated-verification); the AppView answers only its owners and admins.
        if (loaded.basic.kind != ClubKind.CLUB) runSuspendCatching { vouches.own(did).scope }.onSuccess { vouchScope = it }
        if (canAct) {
            requestsError = null
            runSuspendCatching { clubs.joinRequestViews(did) }
                .onSuccess { requests = it }
                .onFailure { requestsError = uiErrorOf(UiError.Kind.LoadJoinRequests, it) }
            // A club whose steward role is from before stewards could add photos gets it here, best effort.
            runSuspendCatching { clubs.letStewardsUpload(did) }
        }
        // Owners, admins and moderators see what waits for review and whom the club banned (clubs/club-moderation).
        if (loaded.basic.viewer?.roles.orEmpty().any { it in MODERATING_ROLES }) {
            runSuspendCatching { clubs.bannedMembers(did) }.onSuccess { found -> banned = found.mapTo(mutableSetOf()) { it.value } }
            if (moderation.canReview(did)) runSuspendCatching { moderation.openReports(did).size }.onSuccess { reportsWaiting = it }
        }
        // Owners and admins turn discussions on from Club's Features; whether the club has them is asked once a load.
        if (loaded.basic.viewerOwnsOrAdmins) {
            discussionsError = null
            runSuspendCatching { discussions.hasDiscussions(did) }
                .onSuccess { discussionsOn = it }
                // A reread that fails leaves what's known.
                .onFailure { if (discussionsOn == null) discussionsError = uiErrorOf(UiError.Kind.LoadClubThreads, it) }
        }
    }

    val shownPolicy = policySetting.shown(club?.basic?.joinPolicy).orEmpty()
    val shownVisibility = visibilitySetting.shown(club?.basic?.visibility) ?: ClubVisibility.PUBLIC
    // A Private club never shows its members, so going Private shows the switch off at once, and back again if that save fails.
    val shownMembersShown =
        shownVisibility != ClubVisibility.PRIVATE &&
            membersShownSetting.shown(club?.memberListVisibility == ClubMemberListVisibility.ANYONE) == true
    val shownAppAccess = appAccessSetting.shown(club?.basic?.access != ClubAccess.UNAVAILABLE) ?: true
    val shownRules = rules ?: club?.rules.orEmpty()

    /** Says [it] under [area]. */
    fun failed(area: ClubSettingsArea, it: UiError) {
        error = it
        errorArea = area
        // The host refused the session for good (a revoked grant, or no role left that acts as the club): it's dropped, so the page says
        // where Manage club can be done instead of offering controls that can't save.
        if (it.kind == UiError.Kind.ClubSessionMissing) canAct = false
    }

    /** Saves under [key] with [kind] for its failure, said under [area], running [undo] first when it fails. */
    fun save(key: Any, kind: UiError.Kind, area: ClubSettingsArea, undo: () -> Unit = {}, block: suspend (Did) -> Unit) {
        val did = club?.basic?.did ?: return
        error = null
        flights.launchAction(
            key,
            kind,
            {
                undo()
                failed(area, it)
            },
        ) {
            block(did)
        }
    }

    /** Shows [value] in [setting] and saves it with [write]; a failure puts the earlier value back and says why under Access. */
    fun <T : Any> saveAccess(setting: OptimisticSetting<T>, value: T, write: suspend (Did) -> Unit) {
        val did = club?.basic?.did ?: return
        error = null
        setting.save(value, UiError.Kind.SaveClub, { failed(ClubSettingsArea.Access, it) }) { write(did) }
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
                        ClubRuleWrite(rule.uri.substringAfterLast('/').ifEmpty { null }, RuleRecord(rule.title, text = rule.text))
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

    /** Closes the rule sheet and empties its fields. */
    fun closeRuleSheet() {
        editingRule = null
        ruleSheetOpen = false
        ruleTitle.clearText()
        ruleText.clearText()
    }

    val memberQuery = memberFilter.text.toString()

    // Manage club's Stewardship section, for the owners and admins of an organization, or of a club with a stewardship to report (one that
    // was an organization's staff reads "Lapsed: no linked club" after the organization unlinks it; clubs/trail-stewards).
    val typedDomain = domainField.text.toString().trim().lowercase()
    val managesOrganization = club?.let { it.basic.viewerOwnsOrAdmins && (it.basic.actsForOrganization || it.stewardship != null) } == true
    val stewardship =
        club
            ?.takeIf { managesOrganization }
            ?.let { loaded ->
                StewardshipSection(
                    domain = loaded.basic.domain?.value,
                    handle = loaded.basic.handle.value,
                    stewardship = loaded.stewardship,
                    staffOf = loaded.basic.staffOf,
                    setup =
                        if (domainSetupOpen) {
                            DomainSetup(
                                club = loaded.basic.did.value,
                                domain = domainField,
                                typed = typedDomain,
                                checking = flights.isRunning(DomainCheck),
                                ready = checkedDomain?.takeIf { it.first == typedDomain }?.second,
                                saving = flights.isRunning(DomainUse),
                                error = domainError,
                            )
                        } else null,
                )
            }

    fun checkDomain() {
        val did = club?.basic?.did ?: return
        val domain = typedDomain
        domainError = null
        flights.launchAction(DomainCheck, UiError.Kind.CheckDomain, { domainError = it }) {
            checkedDomain = domain to clubs.domainReady(did, domain)
        }
    }

    fun useDomain() {
        val did = club?.basic?.did ?: return
        val domain = typedDomain
        domainError = null
        flights.launch(DomainUse) {
            runSuspendCatching { clubs.useDomain(did, domain) }
                .onSuccess {
                    domainSetupOpen = false
                    domainField.clearText()
                    checkedDomain = null
                    reload.retry()
                }
                .onFailure {
                    if (it is ClubDomainNotPointingException) checkedDomain = domain to false
                    else domainError = uiErrorOf(UiError.Kind.UseDomain, it)
                }
        }
    }

    return ClubSettingsState(
        content = content,
        vouchScope = vouchScope,
        part = part,
        joinPolicy = shownPolicy,
        visibility = shownVisibility,
        membersShown = shownMembersShown,
        appAccess = shownAppAccess,
        requests = requests.orEmpty().toImmutableList(),
        requestsRead = requests != null,
        requestsError = requestsError,
        reportsWaiting = reportsWaiting,
        banned = banned.toImmutableSet(),
        members = members.orEmpty().toImmutableList(),
        membersRead = members != null,
        membersError = membersError,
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
        discussionsError = discussionsError,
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
        stewardship = stewardship,
    ) { event ->
        when (event) {
            ClubSettingsEvent.OpenOrganization -> stewardship?.staffOf?.let { navigator.goTo(ProfileScreen(it.did.value)) }
            ClubSettingsEvent.OpenDomainSetup -> {
                domainSetupOpen = true
                domainError = null
            }
            ClubSettingsEvent.CloseDomainSetup -> {
                domainSetupOpen = false
                domainError = null
            }
            ClubSettingsEvent.CheckDomain -> if (stewardship?.setup?.canCheck == true) checkDomain()
            ClubSettingsEvent.UseDomain -> if (stewardship?.setup?.canUse == true) useDomain()
            ClubSettingsEvent.ApplyToSteward ->
                if (stewardship?.canApply == true) navigator.goTo(StewardshipApplicationScreen(club.basic.did.value))
            ClubSettingsEvent.Back -> navigator.pop()
            ClubSettingsEvent.Review -> navigator.goTo(ClubReviewScreen(screen.club))
            ClubSettingsEvent.OpenVerifiedOrganizations -> club?.basic?.did?.let { navigator.goTo(VerifiedOrganizationsScreen(it.value)) }
            ClubSettingsEvent.Retry -> reload.retry()
            is ClubSettingsEvent.ViewChosen -> part = event.part
            is ClubSettingsEvent.JoinPolicyChanged ->
                saveAccess(policySetting, event.policy) { did -> clubs.saveJoinPolicy(did, event.policy) }
            is ClubSettingsEvent.VisibilityChanged ->
                saveAccess(visibilitySetting, event.visibility) { did ->
                    clubs.saveVisibility(did, event.visibility)
                    // A Private club stops showing its members (ClubRepository.saveVisibility), so they stay hidden if it goes back.
                    if (event.visibility == ClubVisibility.PRIVATE) membersShownSetting.savedElsewhere(false)
                }
            is ClubSettingsEvent.MembersShownChanged ->
                saveAccess(membersShownSetting, event.shown) { did -> clubs.saveMembersShown(did, event.shown) }
            ClubSettingsEvent.EditProfile -> club?.let { navigator.goTo(EditClubProfileScreen(it.basic.did.value)) }
            is ClubSettingsEvent.AppAccessChanged ->
                if (event.on) {
                    saveAccess(appAccessSetting, true) { did -> clubs.saveAppAccess(did, true, shownPolicy) }
                } else {
                    confirmingAppAccessOff = true
                }
            ClubSettingsEvent.ConfirmAppAccessOff -> {
                confirmingAppAccessOff = false
                saveAccess(appAccessSetting, false) { did -> clubs.saveAppAccess(did, false, shownPolicy) }
            }
            ClubSettingsEvent.CancelAppAccessOff -> confirmingAppAccessOff = false
            is ClubSettingsEvent.Approve -> {
                val request = requests?.firstOrNull { it.requester.did.value == event.did } ?: return@ClubSettingsState
                save(event.did, UiError.Kind.AnswerJoinRequest, ClubSettingsArea.Requests) { did ->
                    clubs.approve(did, request.requester.did)
                    requests = requests?.minus(request)
                    members = members?.plus(ClubMemberView(request.requester, roles = listOf(ClubRole.MEMBER)))
                    unconfirmed = unconfirmed + request.requester.did.value
                }
            }
            is ClubSettingsEvent.Deny -> {
                val request = requests?.firstOrNull { it.requester.did.value == event.did } ?: return@ClubSettingsState
                save(event.did, UiError.Kind.AnswerJoinRequest, ClubSettingsArea.Requests) { did ->
                    clubs.denyJoinRequest(did, request.requester.did)
                    requests = requests?.minus(request)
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
                val member = members?.firstOrNull { it.actor.did.value == event.did } ?: return@ClubSettingsState
                if (event.did in unconfirmed && event.change != ClubRoleChange.Remove) return@ClubSettingsState
                save(event.did, UiError.Kind.ChangeClubRole, ClubSettingsArea.Members) { did ->
                    if (event.change == ClubRoleChange.Remove) {
                        clubs.remove(did, member.actor.did)
                        members = members?.minus(member)
                        unconfirmed = unconfirmed - member.actor.did.value
                    } else {
                        val roles = rolesAfter(event.change)
                        clubs.saveRoles(did, member.actor.did, roles)
                        members = members?.map { if (it == member) it.copy(roles = roles + ClubRole.MEMBER) else it }
                    }
                }
            }
            ClubSettingsEvent.NewRule -> {
                closeRuleSheet()
                ruleSheetOpen = true
            }
            ClubSettingsEvent.SaveRule -> {
                if (ruleTitle.text.isBlank() || ruleText.text.isBlank()) return@ClubSettingsState
                val typed =
                    ClubRuleView(editingRule.orEmpty(), title = ruleTitle.text.toString().trim(), text = ruleText.text.toString().trim())
                val editing = editingRule?.let { uri -> shownRules.indexOfFirst { it.uri == uri } }?.takeIf { it >= 0 }
                closeRuleSheet()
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
            ClubSettingsEvent.CancelRuleEdit -> closeRuleSheet()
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
                handOverTo = members?.firstOrNull { it.actor.did.value == event.did && event.did !in unconfirmed }
            }
            ClubSettingsEvent.CancelHandOver -> {
                choosingHandOver = false
                handOverTo = null
            }
            is ClubSettingsEvent.ConfirmHandOver -> {
                val to = handOverTo ?: return@ClubSettingsState
                val owners = members.orEmpty().count { ClubRole.OWNER in it.roles }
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

/** An access or app-access save, one at a time between them. */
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

/** Checking the typed domain, in flight. */
private object DomainCheck

/** Making the checked domain the club's handle, in flight. */
private object DomainUse

/** The roles that review a club's reports. */
private val MODERATING_ROLES = setOf(ClubRole.OWNER, ClubRole.ADMIN, ClubRole.MODERATOR)
