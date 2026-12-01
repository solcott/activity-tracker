package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.clubs_empty
import io.github.solcott.activitytracker.composeApp.resources.clubs_title
import io.github.solcott.activitytracker.composeApp.resources.clubs_yours
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/** The Clubs tab (clubs/club-page): the athlete's clubs, or one line on what clubs are when they have none. */
@CircuitInject(ClubsHomeScreen::class, SessionScope::class)
@Composable
fun ClubsHomeUi(state: ClubsHomeState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(ClubsHomeEvent.Retry) }
    ListScreen(
        title = stringResource(Res.string.clubs_title),
        onBack = {},
        content = state.content,
        errorKind = UiError.Kind.LoadClubs,
        onRetry = retry,
        modifier = modifier,
        edgeToEdge = true,
    ) { content ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClubs, retry, Modifier.padding(horizontal = 16.dp)) }
        if (content.clubs.isEmpty()) {
            item(key = "empty") { EmptyListText(stringResource(Res.string.clubs_empty)) }
        } else {
            item(key = "yours") { AppSectionHeader(stringResource(Res.string.clubs_yours)) }
            items(content.clubs, key = { it.did.value }) { club ->
                ClubRow(club, onClick = { state.eventSink(ClubsHomeEvent.Open(club.did.value)) })
            }
        }
    }
}
