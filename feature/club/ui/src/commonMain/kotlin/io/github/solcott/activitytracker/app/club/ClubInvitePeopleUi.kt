package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_invite_message
import io.github.solcott.activitytracker.composeApp.resources.club_invite_people
import io.github.solcott.activitytracker.composeApp.resources.club_invite_revoke
import io.github.solcott.activitytracker.composeApp.resources.club_invite_search_hint
import io.github.solcott.activitytracker.composeApp.resources.club_invite_send
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/**
 * Invite people (clubs/club-invites, design D9): the search and the message on top, athletes found with Invite, then the invites sent with
 * Revoke. Without a session as the club, the page says where it can invite instead.
 */
@CircuitInject(ClubInvitePeopleScreen::class, SessionScope::class)
@Composable
fun ClubInvitePeopleUi(state: ClubInvitePeopleState, modifier: Modifier = Modifier) {
    ListScreen(
        title = stringResource(Res.string.club_invite_people),
        onBack = { state.eventSink(ClubInvitePeopleEvent.Back) },
        modifier = modifier,
        canLoadMore = state.canInvite && state.results.canLoadMore,
        onLoadMore = { state.eventSink(ClubInvitePeopleEvent.LoadMore) },
    ) {
        if (!state.canInvite) {
            item(key = "session") { ClubSignInNote(state.signingIn, { state.eventSink(ClubInvitePeopleEvent.SignInAsClub) }) }
            return@ListScreen
        }
        item(key = "fields") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(state.query, Modifier.fillMaxWidth(), placeholder = stringResource(Res.string.club_invite_search_hint))
                AppTextField(state.message, Modifier.fillMaxWidth(), label = stringResource(Res.string.club_invite_message))
            }
        }
        state.error?.let { error -> item(key = "error") { ErrorText(error, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) } }
        val retry = { state.eventSink(ClubInvitePeopleEvent.Retry) }
        pagedRefreshStatus(state.results, UiError.Kind.SearchAthletes, retry)
        items(state.results.items, key = { "found/${it.did.value}" }) { athlete ->
            PersonRow(athlete, onClick = null, placement = HighlightPlacement.Gutter) {
                AppSecondaryButton(
                    onClick = { state.eventSink(ClubInvitePeopleEvent.Invite(athlete.did.value)) },
                    enabled = athlete.did.value !in state.busy,
                ) {
                    Text(stringResource(Res.string.club_invite_send))
                }
            }
        }
        pagedFooter(state.results, UiError.Kind.SearchAthletes, retry) { state.emptyText?.let { EmptyListText(it.string()) } }
        state.sentTitle?.let { title -> item(key = "sentTitle") { AppSectionHeader(title.string()) } }
        items(state.sent, key = { "sent/${it.rkey}" }) { sent ->
            PersonRow(sent.invitee, onClick = null, placement = HighlightPlacement.Gutter) {
                AppTextButton(
                    onClick = { state.eventSink(ClubInvitePeopleEvent.Revoke(sent.invitee.did.value)) },
                    enabled = sent.invitee.did.value !in state.busy,
                ) {
                    Text(stringResource(Res.string.club_invite_revoke))
                }
            }
        }
    }
}
