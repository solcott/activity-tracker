package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ClubRow
import io.github.solcott.activitytracker.app.ui.ListNote
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.signInAgainItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_pending
import io.github.solcott.activitytracker.composeApp.resources.clubs_create
import io.github.solcott.activitytracker.composeApp.resources.clubs_empty
import io.github.solcott.activitytracker.composeApp.resources.clubs_find
import io.github.solcott.activitytracker.composeApp.resources.clubs_invites_title
import io.github.solcott.activitytracker.composeApp.resources.clubs_near
import io.github.solcott.activitytracker.composeApp.resources.clubs_search_hint
import io.github.solcott.activitytracker.composeApp.resources.clubs_title
import io.github.solcott.activitytracker.composeApp.resources.clubs_yours
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The Clubs tab (clubs/club-page, design D9): an Invites row while any wait, the athlete's clubs, Find clubs, the clubs near them, and
 * Create club, the tab's one primary button. With no clubs and no invites, one line on what clubs are leads, then search and Create.
 */
@CircuitInject(ClubsHomeScreen::class, SessionScope::class)
@Composable
fun ClubsHomeUi(state: ClubsHomeState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(ClubsHomeEvent.Retry) }
    val open = { club: ClubViewBasic -> state.eventSink(ClubsHomeEvent.Open(club.did.value)) }
    ListScreen(
        title = stringResource(Res.string.clubs_title),
        onBack = {},
        content = state.content,
        errorKind = UiError.Kind.LoadClubs,
        onRetry = retry,
        modifier = modifier,
        edgeToEdge = true,
    ) { _ ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClubs, retry, Modifier.padding(horizontal = 16.dp)) }
        signInAgainItem(null, state.needsSignIn, UiError.Kind.ClubSignInAgain) { state.eventSink(ClubsHomeEvent.SignInAgain) }
        state.invitesText?.let { count ->
            // A plain row with its count, as iOS draws it: not selected, which would tint it and tell a screen reader it is chosen.
            item(key = "invites") {
                AppListRow(
                    stringResource(Res.string.clubs_invites_title),
                    summary = count.string(),
                    modifier = Modifier.padding(bottom = 8.dp),
                    onClick = { state.eventSink(ClubsHomeEvent.OpenInvites) },
                    trailing = { PlatformIcon(AppIcon.Chevron, null) },
                )
            }
        }
        if (state.isNew) {
            // Left-aligned and inset like the sections under it, which a centred EmptyListText isn't.
            item(key = "empty") { ListNote(stringResource(Res.string.clubs_empty)) }
        } else {
            clubs("yours", Res.string.clubs_yours, state.clubs, open)
            if (state.clubs.isEmpty() && state.requested.isNotEmpty())
                item(key = "yours") { AppSectionHeader(stringResource(Res.string.clubs_yours)) }
            items(state.requested, key = { "requested/${it.did.value}" }) { club ->
                ClubRow(club, onClick = { open(club) }, trailing = { MarkBadge(stringResource(Res.string.club_pending)) })
            }
        }
        item(key = "find") { AppSectionHeader(stringResource(Res.string.clubs_find)) }
        item(key = "search") {
            AppListRow(
                stringResource(Res.string.clubs_search_hint),
                onClick = { state.eventSink(ClubsHomeEvent.Search) },
                trailing = { PlatformIcon(AppIcon.Search, null) },
            )
        }
        // A new athlete's first viewport is search and Create; with clubs, Create follows what's near.
        if (state.isNew) create(state)
        clubs("near", Res.string.clubs_near, state.nearby, open)
        if (!state.isNew) create(state)
    }
}

/** Create club, the tab's one primary button. */
private fun LazyListScope.create(state: ClubsHomeState) {
    if (!state.canCreate) return
    item(key = "create") {
        AppButton(onClick = { state.eventSink(ClubsHomeEvent.Create) }, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(stringResource(Res.string.clubs_create))
        }
    }
}

/** A titled run of club rows, or nothing for none. */
private fun LazyListScope.clubs(
    key: String,
    title: StringResource,
    clubs: ImmutableList<ClubViewBasic>,
    open: (ClubViewBasic) -> Unit,
) {
    if (clubs.isEmpty()) return
    item(key = key) { AppSectionHeader(stringResource(title)) }
    items(clubs, key = { "$key/${it.did.value}" }) { club -> ClubRow(club, onClick = { open(club) }) }
}
