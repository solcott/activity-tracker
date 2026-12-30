package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.DecisionCard
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.ListNote
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.WaitingBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppRowGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.adaptive.underTabs
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.action_save
import io.github.solcott.activitytracker.composeApp.resources.club_app_access_off
import io.github.solcott.activitytracker.composeApp.resources.club_app_access_off_body
import io.github.solcott.activitytracker.composeApp.resources.club_app_access_off_title
import io.github.solcott.activitytracker.composeApp.resources.club_delete
import io.github.solcott.activitytracker.composeApp.resources.club_delete_body
import io.github.solcott.activitytracker.composeApp.resources.club_hand_over_body
import io.github.solcott.activitytracker.composeApp.resources.club_hand_over_leave
import io.github.solcott.activitytracker.composeApp.resources.club_hand_over_stay
import io.github.solcott.activitytracker.composeApp.resources.club_settings_add_rule
import io.github.solcott.activitytracker.composeApp.resources.club_settings_approve
import io.github.solcott.activitytracker.composeApp.resources.club_settings_delete_rule
import io.github.solcott.activitytracker.composeApp.resources.club_settings_deny
import io.github.solcott.activitytracker.composeApp.resources.club_settings_move_down
import io.github.solcott.activitytracker.composeApp.resources.club_settings_move_up
import io.github.solcott.activitytracker.composeApp.resources.club_settings_rule_text
import io.github.solcott.activitytracker.composeApp.resources.club_settings_rule_title
import io.github.solcott.activitytracker.data.clubs.ClubJoinRequest
import io.github.solcott.activitytracker.lexicon.app.ClubMemberView
import io.github.solcott.activitytracker.lexicon.app.ClubRuleView
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * While requests wait, the lilac banner with their count, then "Join requests (n)" over a decision card per request, as the Inbox's; with
 * none, a muted line (design D2).
 */
internal fun LazyListScope.requests(state: ClubSettingsState) {
    // Open reports lead People for those who review them (clubs/club-moderation).
    if (state.showsReportsBanner) {
        item(key = "reports") {
            val count = state.reportsWaiting
            WaitingBanner(
                number = ClubModerationTexts.toReviewNumber(count).string(),
                label = ClubModerationTexts.toReviewLabel(count).string(),
                spoken = ClubModerationTexts.toReview(count).string(),
                modifier = Modifier.padding(vertical = 6.dp),
                action = {
                    AppSecondaryButton(onClick = { state.eventSink(ClubSettingsEvent.Review) }) {
                        Text(ClubModerationTexts.review.string())
                    }
                },
            )
        }
    }
    if (state.showsNoRequests) {
        item(key = "requestsNone") { ListNote(ClubSettingsTexts.noRequests.string()) }
    } else if (state.requests.isNotEmpty()) {
        val count = state.requests.size
        item(key = "waiting") {
            WaitingBanner(
                number = ClubSettingsTexts.waitingNumber(count).string(),
                label = ClubSettingsTexts.waitingLabel(count).string(),
                spoken = ClubSettingsTexts.waiting(count).string(),
                modifier = Modifier.padding(vertical = 6.dp),
            )
        }
        item(key = "requestsHeader") {
            AppGroupHeader(ClubSettingsTexts.requestsTitle(count).string(), top = PageRhythm.GroupGap)
        }
        state.requests.forEachIndexed { index, request ->
            item(key = "request:${request.requester.did.value}") {
                JoinRequestCard(state, request, divider = index > 0, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            }
        }
    }
    readErrorItem(state, state.requestsError, key = "requestsReadError")
    errorItem(state.errorIn(ClubSettingsArea.Requests), key = "requestsError")
}

/** A join request as a decision card (DESIGN.md "Inbox"): the requester, what they ask, then Decline outlined and Approve filled. */
@Composable
private fun JoinRequestCard(state: ClubSettingsState, request: ClubJoinRequest, divider: Boolean, modifier: Modifier = Modifier) {
    val did = request.requester.did.value
    DecisionCard(
        lead = {
            PersonRow(request.requester, onClick = null, status = ClubModerationTexts.bannedBadge.takeIf { state.isBanned(request) })
        },
        asks = ClubSettingsTexts.asks(request).string(),
        enabled = state.canAct,
        declineLabel = stringResource(Res.string.club_settings_deny),
        onDecline = { state.eventSink(ClubSettingsEvent.Deny(did)) },
        primary = stringResource(Res.string.club_settings_approve),
        onPrimary = { state.eventSink(ClubSettingsEvent.Approve(did)) },
        modifier = modifier,
        divider = divider,
    )
}

/** Why a part of the page couldn't be read, with Retry, as an item inset like its rows. Nothing when there's no [error]. */
private fun LazyListScope.readErrorItem(state: ClubSettingsState, error: UiError?, key: String) {
    if (error == null) return
    item(key = key) {
        ErrorRetryRow(error, { state.eventSink(ClubSettingsEvent.Retry) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp))
    }
}

/** "Invites waiting (n)" with Invite people as its trailing link, then each invite as a person row with Revoke (design D2). */
internal fun LazyListScope.invites(state: ClubSettingsState, first: Boolean) {
    item(key = "invites") {
        AppRowGroup(
            state.invites,
            title = ClubSettingsTexts.invitesTitle(state.invites.size).string(),
            // Its link is the taller of the two.
            top = if (first) underTabs(PageRhythm.heading) else PageRhythm.SectionGap,
            trailing = {
                AppGroupAction(
                    ClubSettingsTexts.invitePeople.string(),
                    onClick = { state.eventSink(ClubSettingsEvent.InvitePeople) },
                    enabled = state.canAct,
                )
            },
        ) { _, invite ->
            PersonRow(invite.invitee, onClick = null) {
                AppSecondaryButton(
                    onClick = { state.eventSink(ClubSettingsEvent.Revoke(invite.invitee.did.value)) },
                    enabled = state.canRevoke(invite),
                ) {
                    Text(ClubSettingsTexts.revoke.string())
                }
            }
        }
    }
    if (state.invites.isEmpty()) item(key = "invitesNone") { ListNote(ClubSettingsTexts.noInvites.string()) }
    errorItem(state.errorIn(ClubSettingsArea.Invites), key = "invitesError")
}

/** "Members (n)", a filter field once the club passes 20, then the members as person rows (design D2). */
internal fun LazyListScope.members(state: ClubSettingsState) {
    readErrorItem(state, state.membersError, key = "membersReadError")
    if (state.members.isEmpty()) return
    item(key = "members") {
        AppGroup(title = ClubSettingsTexts.membersTitle(state.members.size).string()) {
            if (state.offersMemberFilter) {
                SearchField(state.memberFilter, ClubSettingsTexts.memberFilterHint.string(), Modifier.fillMaxWidth().padding(bottom = 8.dp))
            }
            AppStripRows(state.shownMembers) { _, member -> MemberRow(state, member) }
        }
    }
    if (state.shownMembers.isEmpty()) item(key = "membersNone") { ListNote(ClubSettingsTexts.noMembersMatch.string()) }
    errorItem(state.errorIn(ClubSettingsArea.Members), key = "membersError")
}

/** A member with their role's neutral badge and, when the viewer can change them, a ⋯ menu of only what they may do (design D2, D8). */
@Composable
private fun MemberRow(state: ClubSettingsState, member: ClubMemberView) {
    val changes = state.roleChanges(member)
    PersonRow(member.actor, onClick = null, badge = ClubSettingsTexts.memberBadge(member, state.viewer)) {
        if (changes.isNotEmpty()) {
            val items =
                changes
                    .map { change ->
                        AppMenuItem(ClubSettingsTexts.roleChange(change).string(), destructive = change == ClubRoleChange.Remove) {
                            state.eventSink(ClubSettingsEvent.ChangeRole(member.actor.did.value, change))
                        }
                    }
                    .toImmutableList()
            AppMoreMenu(ClubSettingsTexts.memberActions(member).string(), items)
        }
    }
}

/** The rules inside their open strip: each opening its sheet, with a menu to move or delete it, then Add rule. */
@Composable
internal fun ColumnScope.RuleRows(state: ClubSettingsState) {
    val enabled = state.canAct && !state.saving
    state.rules.forEachIndexed { index, rule ->
        AppItemRow(
            title = {
                Text(
                    ClubPageTexts.ruleHeading(index, rule.title).string(),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            },
            onClick = { state.eventSink(ClubSettingsEvent.EditRule(rule.uri)) }.takeIf { enabled },
            placement = HighlightPlacement.Bleed,
            trailing = { RuleMenu(state, rule, index) },
        ) {
            Text(rule.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    AppTextButton(onClick = { state.eventSink(ClubSettingsEvent.NewRule) }, Modifier.flushStart(), enabled = enabled) {
        Text(stringResource(Res.string.club_settings_add_rule))
    }
}

@Composable
private fun RuleMenu(state: ClubSettingsState, rule: ClubRuleView, index: Int) {
    val up = stringResource(Res.string.club_settings_move_up)
    val down = stringResource(Res.string.club_settings_move_down)
    val delete = stringResource(Res.string.club_settings_delete_rule)
    val items = buildList {
        if (state.canMoveUp(index)) add(AppMenuItem(up) { state.eventSink(ClubSettingsEvent.MoveRule(rule.uri, up = true)) })
        if (state.canMoveDown(index)) add(AppMenuItem(down) { state.eventSink(ClubSettingsEvent.MoveRule(rule.uri, up = false)) })
        add(AppMenuItem(delete, destructive = true) { state.eventSink(ClubSettingsEvent.DeleteRule(rule.uri)) })
    }
        .toImmutableList()
    AppMoreMenu(ClubSettingsTexts.ruleActions(rule, index).string(), items, enabled = state.canAct && !state.saving)
}

/** The rule sheet: a rule's title and text, with Cancel and Save in its header (design D3). */
@Composable
private fun RuleSheet(state: ClubSettingsState) {
    AppBottomSheet(onDismiss = { state.eventSink(ClubSettingsEvent.CancelRuleEdit) }, sheetState = rememberAppSheetState()) {
        AppSheetHeader(
            title = ClubSettingsTexts.ruleSheetTitle(editing = state.editingRule != null).string(),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = { state.eventSink(ClubSettingsEvent.CancelRuleEdit) },
            confirmLabel = stringResource(Res.string.action_save),
            onConfirm = { state.eventSink(ClubSettingsEvent.SaveRule) },
            confirmEnabled = state.canAct && state.canSaveRule,
        )
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppTextField(
                state.ruleTitle,
                Modifier.fillMaxWidth(),
                label = stringResource(Res.string.club_settings_rule_title),
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            AppTextField(
                state.ruleText,
                Modifier.fillMaxWidth(),
                label = stringResource(Res.string.club_settings_rule_text),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3),
            )
        }
    }
}

/** The hand-over picker: the members the club may go to, each opening the confirmation. */
@Composable
private fun HandOverSheet(state: ClubSettingsState) {
    AppBottomSheet(onDismiss = { state.eventSink(ClubSettingsEvent.CancelHandOver) }, sheetState = rememberAppSheetState()) {
        AppSectionHeader(
            ClubSettingsTexts.handOver.string(),
            inset = 16.dp,
            help = ClubSettingsTexts.handOverLine.string(),
        )
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            AppRowGroup(state.handOverCandidates, top = 0.dp, inset = 0.dp) { _, member ->
                PersonRow(member.actor, onClick = { state.eventSink(ClubSettingsEvent.HandOverTo(member.actor.did.value)) })
            }
        }
    }
}

/** The sheets and questions Manage club opens: a rule, the hand-over picker, deleting the club, app access off, handing over. */
@Composable
internal fun ClubSettingsDialogs(state: ClubSettingsState) {
    val to = state.handOverTo
    val club = state.view
    if (state.ruleSheetOpen) RuleSheet(state)
    if (state.choosingHandOver) HandOverSheet(state)
    if (state.confirmingDelete && club != null) {
        AppConfirmDialog(
            title = ClubSettingsTexts.deleteTitle(club).string(),
            message = stringResource(Res.string.club_delete_body),
            confirmLabel = stringResource(Res.string.club_delete),
            destructive = true,
            onConfirm = { state.eventSink(ClubSettingsEvent.ConfirmDelete) },
            onDismiss = { state.eventSink(ClubSettingsEvent.CancelDelete) },
        )
    }
    if (state.confirmingAppAccessOff) {
        AppConfirmDialog(
            title = stringResource(Res.string.club_app_access_off_title),
            message = stringResource(Res.string.club_app_access_off_body),
            confirmLabel = stringResource(Res.string.club_app_access_off),
            destructive = true,
            onConfirm = { state.eventSink(ClubSettingsEvent.ConfirmAppAccessOff) },
            onDismiss = { state.eventSink(ClubSettingsEvent.CancelAppAccessOff) },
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
