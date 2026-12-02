package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.people.PeopleTexts
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.PersonFollowButton
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.pagedPeople
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope

@CircuitInject(FollowListScreen::class, SessionScope::class)
@Composable
fun FollowListUi(state: FollowListState, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    LoadMoreAtEnd(listState, state.accounts.canLoadMore) { state.eventSink(FollowListEvent.LoadMore) }

    ListScreen(
        title = FollowListTexts.title(state.kind).string(),
        onBack = { state.eventSink(FollowListEvent.Back) },
        modifier = modifier,
        listState = listState,
        subtitle = FollowListTexts.subtitle(state.subject)?.string(),
        edgeToEdge = true,
    ) {
        errorItem(state.actionError, key = "action-error")
        pagedPeople(
            state.accounts,
            state.sections,
            state.loadErrorKind,
            onRetry = { state.eventSink(FollowListEvent.Retry) },
            empty = { EmptyListText(FollowListTexts.empty(state.kind).string()) },
        ) { account ->
            PersonRow(
                account,
                onClick = { state.eventSink(FollowListEvent.Open(account.did)) },
                activity = PeopleTexts.latestActivity(account, LocalClock.current.now(), LocalUnitSystem.current),
            ) {
                PersonFollowButton(account, state.follows)
                if (state.canRemove) {
                    AppIconButton(
                        AppIcon.Close,
                        FollowListTexts.remove(account).string(),
                        onClick = { state.eventSink(FollowListEvent.Remove(account.did)) },
                        enabled = !state.isRemoving(account),
                    )
                }
            }
        }
    }
}
