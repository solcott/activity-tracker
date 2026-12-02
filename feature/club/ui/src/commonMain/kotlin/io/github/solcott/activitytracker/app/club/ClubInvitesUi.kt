package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ClubRow
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.signInAgainItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_invite_accept
import io.github.solcott.activitytracker.composeApp.resources.club_invite_decline
import io.github.solcott.activitytracker.composeApp.resources.clubs_invites_empty
import io.github.solcott.activitytracker.composeApp.resources.clubs_invites_title
import io.github.solcott.activitytracker.data.clubs.ClubInvite
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/**
 * The athlete's club invites (clubs/club-invites, design D9): each the club's row, its message and expiry, with Accept, the primary, and
 * Decline. An invite doesn't name who sent it, so the row names the club only.
 */
@CircuitInject(ClubInvitesScreen::class, SessionScope::class)
@Composable
fun ClubInvitesUi(state: ClubInvitesState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(ClubInvitesEvent.Retry) }
    ListScreen(
        title = stringResource(Res.string.clubs_invites_title),
        onBack = { state.eventSink(ClubInvitesEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadClubInvites,
        onRetry = retry,
        modifier = modifier,
    ) { _ ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClubInvites, retry, Modifier.padding(horizontal = 16.dp)) }
        signInAgainItem(state.error, state.needsSignIn, UiError.Kind.ClubSignInAgain) { state.eventSink(ClubInvitesEvent.SignInAgain) }
        if (state.invites.isEmpty()) {
            item(key = "empty") { EmptyListText(stringResource(Res.string.clubs_invites_empty)) }
        }
        items(state.invites, key = { it.uri }) { invite ->
            InviteRow(invite, busy = state.answering != null, canAccept = state.canAccept, state.eventSink)
        }
    }
}

@Composable
private fun InviteRow(invite: ClubInvite, busy: Boolean, canAccept: Boolean, eventSink: (ClubInvitesEvent) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        ClubRow(invite.club, onClick = { eventSink(ClubInvitesEvent.Open(invite.club.did.value)) }, trailing = {})
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ClubInvitesTexts.message(invite)?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium) }
            ClubInvitesTexts.expiry(invite, LocalTimeZone.current)?.let {
                Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                AppTextButton(onClick = { eventSink(ClubInvitesEvent.Decline(invite.uri)) }, enabled = !busy) {
                    Text(stringResource(Res.string.club_invite_decline))
                }
                if (canAccept) {
                    AppButton(onClick = { eventSink(ClubInvitesEvent.Accept(invite.uri)) }, enabled = !busy) {
                        Text(stringResource(Res.string.club_invite_accept))
                    }
                }
            }
        }
    }
}
