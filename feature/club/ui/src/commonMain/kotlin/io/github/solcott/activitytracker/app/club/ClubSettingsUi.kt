package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.input.TextFieldLineLimits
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
import io.github.solcott.activitytracker.app.ui.ChoiceOptions
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppDestructiveButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.club_delete
import io.github.solcott.activitytracker.composeApp.resources.club_delete_help
import io.github.solcott.activitytracker.composeApp.resources.club_edit_profile
import io.github.solcott.activitytracker.composeApp.resources.club_edit_profile_summary
import io.github.solcott.activitytracker.composeApp.resources.club_manage
import io.github.solcott.activitytracker.composeApp.resources.club_settings_about
import io.github.solcott.activitytracker.composeApp.resources.club_settings_access
import io.github.solcott.activitytracker.composeApp.resources.club_settings_add_rule
import io.github.solcott.activitytracker.composeApp.resources.club_settings_delete_rule
import io.github.solcott.activitytracker.composeApp.resources.club_settings_edit_rule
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
import io.github.solcott.activitytracker.composeApp.resources.club_settings_save_rule
import io.github.solcott.activitytracker.composeApp.resources.club_settings_visibility
import io.github.solcott.activitytracker.composeApp.resources.create_club_members
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Manage club (clubs/club-page, design D9): Profile, Access, Join requests, Members & roles, Rules, Activity Tracker access and, for
 * owners, Hand over the club, each under its heading and shown only to the roles that can change it. A moderator sees only requests and
 * members. Profile and Access are cards of strips, one open at a time on the page; each request is a decision card, as the Inbox's.
 */
@CircuitInject(ClubSettingsScreen::class, SessionScope::class)
@Composable
fun ClubSettingsUi(state: ClubSettingsState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(ClubSettingsEvent.Retry) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val toggle = { strip: String -> open = if (open == strip) null else strip }
    // Edge to edge: every item pads itself to the 16dp gutter, as the club page's do, so a card isn't inset twice.
    ListScreen(
        title = stringResource(Res.string.club_manage),
        onBack = { state.eventSink(ClubSettingsEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadClub,
        onRetry = retry,
        modifier = modifier,
        edgeToEdge = true,
    ) { _ ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClub, retry, Modifier.padding(horizontal = 16.dp)) }
        if (!state.canAct) {
            item(key = "session") { ClubSignInNote(state.signingIn, { state.eventSink(ClubSettingsEvent.SignInAsClub) }) }
        }
        state.error?.let { error -> item(key = "error") { ErrorText(error, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) } }
        if (state.onlyOwner) {
            item(key = "oneOwner") {
                AppNotice(
                    ClubSettingsTexts.oneOwnerTitle.string(),
                    ClubSettingsTexts.oneOwnerLine.string(),
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }
        if (state.canEditClub) profile(state, open, toggle)
        if (state.canEditAccess) access(state, open, toggle)
        requests(state)
        members(state)
        if (state.canEditClub) rules(state)
        if (state.canEditAccess) appAccess(state)
        if (state.isOwner) handOver(state)
        if (state.canDelete) deleteClub(state)
    }
    ClubSettingsDialogs(state)
}

private const val PROFILE = "profile"
private const val VISIBILITY = "visibility"
private const val JOIN = "join"
private const val MEMBERS = "members"

/** Name and description as a strip opening to their fields and Save, then Edit profile for sports, home and photos. */
private fun LazyListScope.profile(state: ClubSettingsState, open: String?, toggle: (String) -> Unit) {
    item(key = "profile") {
        Section(stringResource(Res.string.club_settings_profile)) {
            AppStripCard {
                AppSummaryStrip(
                    ClubSettingsTexts.nameAndDescription.string(),
                    state.name.text.toString(),
                    open == PROFILE,
                    { toggle(PROFILE) },
                ) {
                    AppTextField(
                        state.name,
                        Modifier.fillMaxWidth(),
                        label = stringResource(Res.string.club_settings_name),
                        enabled = state.canAct,
                        lineLimits = TextFieldLineLimits.SingleLine,
                    )
                    AppTextField(
                        state.about,
                        Modifier.fillMaxWidth(),
                        label = stringResource(Res.string.club_settings_about),
                        enabled = state.canAct,
                        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3),
                    )
                    AppButton(
                        onClick = { state.eventSink(ClubSettingsEvent.SaveProfile) },
                        Modifier.align(Alignment.End),
                        enabled = state.canAct && state.canSaveProfile,
                    ) {
                        Text(stringResource(Res.string.club_settings_save))
                    }
                }
                AppStripDivider()
                AppListRow(
                    stringResource(Res.string.club_edit_profile),
                    summary = stringResource(Res.string.club_edit_profile_summary),
                    onClick = { state.eventSink(ClubSettingsEvent.EditProfile) },
                    enabled = state.canAct,
                    placement = HighlightPlacement.Fill,
                    trailing = { PlatformIcon(AppIcon.Chevron, null) },
                )
            }
        }
    }
}

/** Who can see the club, who can join and who can see members: each a strip naming the choice, opening to every choice and its meaning. */
private fun LazyListScope.access(state: ClubSettingsState, open: String?, toggle: (String) -> Unit) {
    item(key = "access") {
        val enabled = state.canAct && !state.saving
        Section(stringResource(Res.string.club_settings_access)) {
            AppStripCard {
                AppSummaryStrip(
                    stringResource(Res.string.club_settings_visibility),
                    CreateClubTexts.visibility(state.visibility).string(),
                    open == VISIBILITY,
                    { toggle(VISIBILITY) },
                ) {
                    ChoiceOptions(
                        ClubSettingsTexts.visibilityOptions,
                        state.visibility,
                        enabled = enabled,
                        onSelect = { state.eventSink(ClubSettingsEvent.VisibilityChanged(it)) },
                    )
                }
                AppStripDivider()
                AppSummaryStrip(
                    stringResource(Res.string.club_settings_join),
                    ClubSettingsTexts.joinPolicy(state.joinPolicy).string(),
                    open == JOIN,
                    { toggle(JOIN) },
                ) {
                    ChoiceOptions(
                        ClubSettingsTexts.joinOptions,
                        state.joinPolicy,
                        enabled = enabled,
                        onSelect = { state.eventSink(ClubSettingsEvent.JoinPolicyChanged(it)) },
                    )
                }
                AppStripDivider()
                AppSummaryStrip(
                    stringResource(Res.string.create_club_members),
                    ClubSettingsTexts.membersVisibility(state.membersPublic).string(),
                    open == MEMBERS,
                    { toggle(MEMBERS) },
                ) {
                    ChoiceOptions(
                        ClubSettingsTexts.membersOptions,
                        state.membersPublicValue,
                        enabled = enabled,
                        onSelect = { state.eventSink(state.membersChosen(it)) },
                    )
                }
            }
        }
    }
}

/** The heading, then each request as its own decision card, 12dp apart. */
private fun LazyListScope.requests(state: ClubSettingsState) {
    item(key = "requestsHeader") {
        Section(stringResource(Res.string.club_settings_requests)) {
            if (state.requests.isEmpty()) {
                AppCard(Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(Res.string.club_settings_requests_none),
                        Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    state.requests.forEach { request ->
        item(key = "request:${request.requester.did.value}") {
            JoinRequestCard(state, request, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp))
        }
    }
}

private fun LazyListScope.members(state: ClubSettingsState) {
    if (state.members.isEmpty()) return
    item(key = "members") {
        Section(stringResource(Res.string.club_settings_members)) {
            // Person rows fill a strip card's width, split by hairlines (DESIGN.md "Person row").
            AppStripCard(Modifier.fillMaxWidth()) {
                state.members.forEachIndexed { index, member ->
                    if (index > 0) AppStripDivider()
                    MemberRow(state, member)
                }
            }
        }
    }
}

/** A member with their role's badge and, when the viewer can change them, a menu of what they can assign. */
@Composable
private fun MemberRow(state: ClubSettingsState, member: ClubMemberView) {
    val changes = state.roleChanges(member)
    var open by rememberSaveable { mutableStateOf(false) }
    PersonRow(member.actor, onClick = null, badge = ClubTexts.role(member.roles)) {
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
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    state.rules.forEachIndexed { index, rule ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${index + 1}. ${rule.title}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    rule.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            RuleMenu(state, rule.uri, first = index == 0, last = index == state.rules.lastIndex)
                        }
                    }
                    AppTextField(state.ruleTitle, Modifier.fillMaxWidth(), label = stringResource(Res.string.club_settings_rule_title))
                    AppTextField(state.ruleText, Modifier.fillMaxWidth(), label = stringResource(Res.string.club_settings_rule_text))
                    Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.editingRule != null) {
                            AppTextButton(onClick = { state.eventSink(ClubSettingsEvent.CancelRuleEdit) }) {
                                Text(stringResource(Res.string.action_cancel))
                            }
                        }
                        AppButton(onClick = { state.eventSink(ClubSettingsEvent.AddRule) }, enabled = state.canAct && state.canAddRule) {
                            Text(
                                stringResource(
                                    if (state.editingRule != null) Res.string.club_settings_save_rule
                                    else Res.string.club_settings_add_rule,
                                ),
                            )
                        }
                    }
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
    val edit = stringResource(Res.string.club_settings_edit_rule)
    Box {
        AppIconButton(AppIcon.More, null, onClick = { open = true }, enabled = state.canAct && !state.saving)
        AppMenu(
            expanded = open,
            onDismiss = { open = false },
            items = buildList {
                    add(AppMenuItem(edit) { state.eventSink(ClubSettingsEvent.EditRule(uri)) })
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
        Section(stringResource(Res.string.club_settings_hand_over)) {
            AppStripCard(Modifier.fillMaxWidth()) {
                candidates.forEachIndexed { index, member ->
                    if (index > 0) AppStripDivider()
                    PersonRow(member.actor, onClick = { state.eventSink(ClubSettingsEvent.HandOverTo(member.actor.did.value)) })
                }
            }
            AppSectionFooter(stringResource(Res.string.club_settings_hand_over_help))
        }
    }
}

/** Delete club, for owners, at the foot of the page: the destructive outlined pill, what it deletes under it in full. */
private fun LazyListScope.deleteClub(state: ClubSettingsState) {
    item(key = "delete") {
        Section(null) {
            AppDestructiveButton(onClick = { state.eventSink(ClubSettingsEvent.AskDelete) }, enabled = !state.saving) {
                Text(stringResource(Res.string.club_delete))
            }
            AppSectionFooter(stringResource(Res.string.club_delete_help))
        }
    }
}

/** A group under its heading, at the page's 16dp gutter and 12dp from the next. */
@Composable
private fun Section(title: String?, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        title?.let { AppSectionHeader(it) }
        content()
    }
}
