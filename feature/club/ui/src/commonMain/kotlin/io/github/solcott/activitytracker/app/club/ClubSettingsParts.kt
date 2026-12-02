package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.club_app_access_off
import io.github.solcott.activitytracker.composeApp.resources.club_app_access_off_body
import io.github.solcott.activitytracker.composeApp.resources.club_app_access_off_title
import io.github.solcott.activitytracker.composeApp.resources.club_delete
import io.github.solcott.activitytracker.composeApp.resources.club_delete_body
import io.github.solcott.activitytracker.composeApp.resources.club_hand_over_body
import io.github.solcott.activitytracker.composeApp.resources.club_hand_over_leave
import io.github.solcott.activitytracker.composeApp.resources.club_hand_over_stay
import io.github.solcott.activitytracker.composeApp.resources.club_settings_app_access
import io.github.solcott.activitytracker.composeApp.resources.club_settings_app_access_help
import io.github.solcott.activitytracker.composeApp.resources.club_settings_approve
import io.github.solcott.activitytracker.composeApp.resources.club_settings_deny
import io.github.solcott.activitytracker.data.clubs.ClubJoinRequest
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

internal fun LazyListScope.appAccess(state: ClubSettingsState) {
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

/**
 * A join request as a decision card, drawn as the Inbox's are (DESIGN.md "Inbox"): the requester's row, their message (or "Wants to join")
 * on its own lines, then Deny outlined and Approve, the card's one filled action, at the trailing edge.
 */
@Composable
internal fun JoinRequestCard(state: ClubSettingsState, request: ClubJoinRequest, modifier: Modifier = Modifier) {
    val did = request.requester.did.value
    AppCard(modifier) {
        Column(Modifier.padding(horizontal = AppHighlight.CardHorizontal).padding(bottom = 16.dp)) {
            PersonRow(request.requester, onClick = null)
            Text(ClubSettingsTexts.asks(request).string(), style = MaterialTheme.typography.bodyLarge)
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppSecondaryButton(onClick = { state.eventSink(ClubSettingsEvent.Deny(did)) }, enabled = state.canAct) {
                    Text(stringResource(Res.string.club_settings_deny))
                }
                AppButton(onClick = { state.eventSink(ClubSettingsEvent.Approve(did)) }, enabled = state.canAct) {
                    Text(stringResource(Res.string.club_settings_approve))
                }
            }
        }
    }
}

/** The questions Manage club asks before deleting the club, turning app access off or handing the club over. */
@Composable
internal fun ClubSettingsDialogs(state: ClubSettingsState) {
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
    if (state.confirmingAppAccessOff) {
        AppAlertDialog(
            title = stringResource(Res.string.club_app_access_off_title),
            message = stringResource(Res.string.club_app_access_off_body),
            actions =
                persistentListOf(
                    AppDialogAction(stringResource(Res.string.club_app_access_off), destructive = true) {
                        state.eventSink(ClubSettingsEvent.ConfirmAppAccessOff)
                    },
                ),
            cancelLabel = stringResource(Res.string.action_cancel),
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
