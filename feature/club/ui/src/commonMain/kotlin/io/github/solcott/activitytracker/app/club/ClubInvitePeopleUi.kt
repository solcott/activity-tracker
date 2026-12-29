package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.pagedPeople
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_invite_message
import io.github.solcott.activitytracker.composeApp.resources.club_invite_search_hint
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import org.jetbrains.compose.resources.stringResource

/**
 * Invite people (clubs/club-invites, redesign-club-management D6): the search and the message on top, then the people the athlete follows,
 * or the search's matches, in relationship sections, each with an outlined Invite that turns to Invited, or why they can't be invited in
 * its place. Without a session as the club, the page says where it can invite instead.
 */
@CircuitInject(ClubInvitePeopleScreen::class, SessionScope::class)
@Composable
fun ClubInvitePeopleUi(state: ClubInvitePeopleState, modifier: Modifier = Modifier) {
    ListScreen(
        title = ClubInvitePeopleTexts.title(state.clubName).string(),
        onBack = { state.eventSink(ClubInvitePeopleEvent.Back) },
        modifier = modifier,
        edgeToEdge = true,
        canLoadMore = state.canInvite && state.results.canLoadMore,
        onLoadMore = { state.eventSink(ClubInvitePeopleEvent.LoadMore) },
    ) {
        if (!state.canInvite) {
            item(key = "session") { ClubSignInNote(state.signingIn, { state.eventSink(ClubInvitePeopleEvent.SignInAsClub) }) }
            return@ListScreen
        }
        item(key = "fields") {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchField(state.query, stringResource(Res.string.club_invite_search_hint), Modifier.fillMaxWidth())
                AppTextField(state.message, Modifier.fillMaxWidth(), label = stringResource(Res.string.club_invite_message))
            }
        }
        errorItem(state.error)
        pagedPeople(
            state.results,
            state.sections,
            UiError.Kind.SearchAthletes,
            onRetry = { state.eventSink(ClubInvitePeopleEvent.Retry) },
            empty = { EmptyListText(state.emptyText.string()) },
            firstTop = PageRhythm.SectionGap,
        ) { athlete ->
            PersonRow(athlete, onClick = null) { InviteAction(state, athlete) }
        }
    }
}

/** Invite while it can be sent; Invited, Member or Needs to open Clubs first in its place otherwise. */
@Composable
private fun InviteAction(state: ClubInvitePeopleState, athlete: ProfileViewBasic) {
    val action = state.action(athlete)
    val label = ClubInvitePeopleTexts.action(action).string()
    if (action == ClubInviteAction.Invite) {
        AppSecondaryButton(
            onClick = { state.eventSink(ClubInvitePeopleEvent.Invite(athlete.did.value)) },
            enabled = !state.isBusy(athlete.did.value),
        ) {
            Text(label)
        }
    } else {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
        )
    }
}
