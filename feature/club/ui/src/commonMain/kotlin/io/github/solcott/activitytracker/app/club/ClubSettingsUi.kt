package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.AccountActionRow
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListNote
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.MenuField
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.club_delete
import io.github.solcott.activitytracker.composeApp.resources.club_delete_body
import io.github.solcott.activitytracker.composeApp.resources.club_delete_help
import io.github.solcott.activitytracker.composeApp.resources.club_hand_over_body
import io.github.solcott.activitytracker.composeApp.resources.club_hand_over_leave
import io.github.solcott.activitytracker.composeApp.resources.club_hand_over_stay
import io.github.solcott.activitytracker.composeApp.resources.club_manage
import io.github.solcott.activitytracker.composeApp.resources.club_settings_about
import io.github.solcott.activitytracker.composeApp.resources.club_settings_access
import io.github.solcott.activitytracker.composeApp.resources.club_settings_add_rule
import io.github.solcott.activitytracker.composeApp.resources.club_settings_app_access
import io.github.solcott.activitytracker.composeApp.resources.club_settings_app_access_help
import io.github.solcott.activitytracker.composeApp.resources.club_settings_approve
import io.github.solcott.activitytracker.composeApp.resources.club_settings_delete_rule
import io.github.solcott.activitytracker.composeApp.resources.club_settings_deny
import io.github.solcott.activitytracker.composeApp.resources.club_settings_hand_over
import io.github.solcott.activitytracker.composeApp.resources.club_settings_hand_over_help
import io.github.solcott.activitytracker.composeApp.resources.club_settings_join
import io.github.solcott.activitytracker.composeApp.resources.club_settings_members
import io.github.solcott.activitytracker.composeApp.resources.club_settings_move_down
import io.github.solcott.activitytracker.composeApp.resources.club_settings_move_up
import io.github.solcott.activitytracker.composeApp.resources.club_settings_name
import io.github.solcott.activitytracker.composeApp.resources.club_settings_profile
import io.github.solcott.activitytracker.composeApp.resources.club_settings_requests
import io.github.solcott.activitytracker.composeApp.resources.club_settings_requests_none
import io.github.solcott.activitytracker.composeApp.resources.club_settings_rule_text
import io.github.solcott.activitytracker.composeApp.resources.club_settings_rule_title
import io.github.solcott.activitytracker.composeApp.resources.club_settings_rules
import io.github.solcott.activitytracker.composeApp.resources.club_settings_save
import io.github.solcott.activitytracker.composeApp.resources.create_club_members
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Manage club (clubs/club-page, design D9): Profile, Access, Join requests, Members & roles, Rules, Activity Tracker access and, for
 * owners, Hand over the club, each under its heading and shown only to the roles that can change it. A moderator sees only requests and
 * members.
 */
@CircuitInject(ClubSettingsScreen::class, SessionScope::class)
@Composable
fun ClubSettingsUi(state: ClubSettingsState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(ClubSettingsEvent.Retry) }
    ListScreen(
        title = stringResource(Res.string.club_manage),
        onBack = { state.eventSink(ClubSettingsEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadClub,
        onRetry = retry,
        modifier = modifier,
    ) { _ ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClub, retry, Modifier.padding(horizontal = 16.dp)) }
        if (!state.canAct) {
            item(key = "session") { ClubSignInNote(state.signingIn, { state.eventSink(ClubSettingsEvent.SignInAsClub) }) }
        }
        state.error?.let { error -> item(key = "error") { ErrorText(error, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) } }
        state.oneOwnerNote?.let { note -> item(key = "oneOwner") { ListNote(note.string()) } }
        if (state.canEditClub) {
            profile(state)
            access(state)
        }
        requests(state)
        members(state)
        if (state.canEditClub) {
            rules(state)
            item(key = "appAccess") {
                // A Fill row needs the card padded 16dp at its sides, as AppStripCard is; Section's unpadded card put it on the edges.
                AppStripCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    AppSwitchRow(
                        stringResource(Res.string.club_settings_app_access),
                        summary = stringResource(Res.string.club_settings_app_access_help),
                        checked = state.appAccess,
                        onCheckedChange = { state.eventSink(ClubSettingsEvent.AppAccessChanged(it)) },
                        enabled = state.canAct && !state.saving,
                        placement = HighlightPlacement.Fill,
                    )
                }
            }
        }
        if (state.isOwner) handOver(state)
        if (state.canDelete) deleteClub(state)
    }
    val to = state.handOverTo
    val club = state.view?.basic?.displayName
    if (state.confirmingDelete && club != null) {
        AppAlertDialog(
            title = ClubSettingsTexts.deleteTitle(club).string(),
            message = stringResource(Res.string.club_delete_body),
            actions =
                persistentListOf(
                    AppDialogAction(stringResource(Res.string.club_delete), destructive = true) {
                        state.eventSink(ClubSettingsEvent.ConfirmDelete)
                    },
                ),
            cancelLabel = stringResource(Res.string.action_cancel),
            onDismiss = { state.eventSink(ClubSettingsEvent.CancelDelete) },
        )
    }
    if (to != null && club != null) {
        AppAlertDialog(
            title = ClubSettingsTexts.handOverTitle(club, to).string(),
            message = stringResource(Res.string.club_hand_over_body),
            actions =
                persistentListOf(
                    AppDialogAction(stringResource(Res.string.club_hand_over_stay)) {
                        state.eventSink(ClubSettingsEvent.ConfirmHandOver(stayAdmin = true))
                    },
                    AppDialogAction(stringResource(Res.string.club_hand_over_leave), destructive = true) {
                        state.eventSink(ClubSettingsEvent.ConfirmHandOver(stayAdmin = false))
                    },
                ),
            cancelLabel = stringResource(Res.string.action_cancel),
            onDismiss = { state.eventSink(ClubSettingsEvent.CancelHandOver) },
        )
    }
}

private fun LazyListScope.profile(state: ClubSettingsState) {
    item(key = "profile") {
        Section(stringResource(Res.string.club_settings_profile)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(
                    state.name,
                    Modifier.fillMaxWidth(),
                    label = stringResource(Res.string.club_settings_name),
                    enabled = state.canAct,
                )
                AppTextField(
                    state.about,
                    Modifier.fillMaxWidth(),
                    label = stringResource(Res.string.club_settings_about),
                    enabled = state.canAct,
                )
                AppButton(
                    onClick = { state.eventSink(ClubSettingsEvent.SaveProfile) },
                    Modifier.align(Alignment.End),
                    enabled = state.canAct && state.canSaveProfile,
                ) {
                    Text(stringResource(Res.string.club_settings_save))
                }
            }
        }
    }
}

private fun LazyListScope.access(state: ClubSettingsState) {
    item(key = "access") {
        Section(stringResource(Res.string.club_settings_access)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MenuField(
                    shown = ClubSettingsTexts.joinPolicy(state.joinPolicy).string(),
                    label = stringResource(Res.string.club_settings_join),
                    items =
                        state.joinPolicies
                            .map { policy ->
                                AppMenuItem(ClubSettingsTexts.joinPolicy(policy).string(), checked = policy == state.joinPolicy) {
                                    state.eventSink(ClubSettingsEvent.JoinPolicyChanged(policy))
                                }
                            }
                            .toImmutableList(),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.canAct && !state.saving,
                )
                MenuField(
                    shown = ClubSettingsTexts.membersVisibility(state.membersPublic).string(),
                    label = stringResource(Res.string.create_club_members),
                    items =
                        listOf(true, false)
                            .map { public ->
                                AppMenuItem(ClubSettingsTexts.membersVisibility(public).string(), checked = public == state.membersPublic) {
                                    state.eventSink(ClubSettingsEvent.MembersPublicChanged(public))
                                }
                            }
                            .toImmutableList(),
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.canAct && !state.saving,
                )
            }
        }
    }
}

private fun LazyListScope.requests(state: ClubSettingsState) {
    item(key = "requests") {
        Section(stringResource(Res.string.club_settings_requests), padded = false) {
            if (state.requests.isEmpty()) {
                EmptyListText(stringResource(Res.string.club_settings_requests_none))
            }
            state.requests.forEach { request ->
                AccountActionRow(
                    request.requester,
                    onClick = {},
                    supporting =
                        request.message?.let { message ->
                            {
                                Text(
                                    message,
                                    Modifier.padding(start = 68.dp, bottom = 8.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        },
                ) {
                    val did = request.requester.did.value
                    AppTextButton(onClick = { state.eventSink(ClubSettingsEvent.Deny(did)) }, enabled = state.canAct) {
                        Text(stringResource(Res.string.club_settings_deny))
                    }
                    AppButton(onClick = { state.eventSink(ClubSettingsEvent.Approve(did)) }, enabled = state.canAct) {
                        Text(stringResource(Res.string.club_settings_approve))
                    }
                }
            }
        }
    }
}

private fun LazyListScope.members(state: ClubSettingsState) {
    if (state.members.isEmpty()) return
    item(key = "members") {
        Section(stringResource(Res.string.club_settings_members), padded = false) {
            state.members.forEach { member -> MemberRow(state, member) }
        }
    }
}

/** A member with their role's badge and, when the viewer can change them, a menu of what they can assign. */
@Composable
private fun MemberRow(state: ClubSettingsState, member: ClubMemberView) {
    val changes = state.roleChanges(member)
    var open by rememberSaveable { mutableStateOf(false) }
    AccountActionRow(member.actor, onClick = {}) {
        ClubTexts.role(member.roles)?.let { MarkBadge(it.string()) }
        if (changes.isNotEmpty()) {
            Box {
                AppIconButton(AppIcon.More, null, onClick = { open = true })
                AppMenu(
                    expanded = open,
                    onDismiss = { open = false },
                    items =
                        changes
                            .map { change ->
                                AppMenuItem(ClubSettingsTexts.roleChange(change).string(), destructive = change == ClubRoleChange.Remove) {
                                    state.eventSink(ClubSettingsEvent.ChangeRole(member.actor.did.value, change))
                                }
                            }
                            .toImmutableList(),
                )
            }
        }
    }
}

private fun LazyListScope.rules(state: ClubSettingsState) {
    item(key = "rules") {
        Section(stringResource(Res.string.club_settings_rules)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                state.rules.forEachIndexed { index, rule ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${index + 1}. ${rule.title}", style = MaterialTheme.typography.titleSmall)
                            Text(rule.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RuleMenu(state, rule.uri, first = index == 0, last = index == state.rules.lastIndex)
                    }
                }
                AppTextField(state.ruleTitle, Modifier.fillMaxWidth(), label = stringResource(Res.string.club_settings_rule_title))
                AppTextField(state.ruleText, Modifier.fillMaxWidth(), label = stringResource(Res.string.club_settings_rule_text))
                AppButton(
                    onClick = { state.eventSink(ClubSettingsEvent.AddRule) },
                    Modifier.align(Alignment.End),
                    enabled = state.canAct && state.canAddRule,
                ) {
                    Text(stringResource(Res.string.club_settings_add_rule))
                }
            }
        }
    }
}

@Composable
private fun RuleMenu(state: ClubSettingsState, uri: String, first: Boolean, last: Boolean) {
    var open by rememberSaveable { mutableStateOf(false) }
    val up = stringResource(Res.string.club_settings_move_up)
    val down = stringResource(Res.string.club_settings_move_down)
    val delete = stringResource(Res.string.club_settings_delete_rule)
    Box {
        AppIconButton(AppIcon.More, null, onClick = { open = true }, enabled = state.canAct && !state.saving)
        AppMenu(
            expanded = open,
            onDismiss = { open = false },
            items = buildList {
                    if (!first) add(AppMenuItem(up) { state.eventSink(ClubSettingsEvent.MoveRule(uri, up = true)) })
                    if (!last) add(AppMenuItem(down) { state.eventSink(ClubSettingsEvent.MoveRule(uri, up = false)) })
                    add(AppMenuItem(delete, destructive = true) { state.eventSink(ClubSettingsEvent.DeleteRule(uri)) })
                }
                    .toImmutableList(),
        )
    }
}

private fun LazyListScope.handOver(state: ClubSettingsState) {
    val candidates = state.handOverCandidates
    if (candidates.isEmpty()) return
    item(key = "handOver") {
        Section(stringResource(Res.string.club_settings_hand_over), padded = false) {
            candidates.forEach { member ->
                AccountActionRow(member.actor, onClick = { state.eventSink(ClubSettingsEvent.HandOverTo(member.actor.did.value)) }) {}
            }
        }
        AppSectionFooter(stringResource(Res.string.club_settings_hand_over_help))
    }
}

/** Delete club, for owners, at the foot of the page: a red action whose confirm names the club. */
private fun LazyListScope.deleteClub(state: ClubSettingsState) {
    item(key = "delete") {
        Section(null) {
            AppTextButton(onClick = { state.eventSink(ClubSettingsEvent.AskDelete) }, enabled = !state.saving) {
                Text(stringResource(Res.string.club_delete), color = MaterialTheme.colorScheme.error)
            }
        }
        AppSectionFooter(stringResource(Res.string.club_delete_help))
    }
}

/** A titled card, its heading 8dp above it; [padded] false lets a card of rows span it. */
@Composable
private fun Section(title: String?, padded: Boolean = false, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        title?.let { AppSectionHeader(it) }
        AppCard { Column(if (padded) Modifier.padding(16.dp) else Modifier) { content() } }
    }
}
