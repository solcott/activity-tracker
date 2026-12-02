package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd
import io.github.solcott.activitytracker.app.ui.PeopleCard
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.toImmutableList

@CircuitInject(BlockListScreen::class, SessionScope::class)
@Composable
fun BlockListUi(state: BlockListState, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    LoadMoreAtEnd(listState, state.accounts.canLoadMore) { state.eventSink(BlockListEvent.LoadMore) }

    ListScreen(
        title = BlockListTexts.title(state.kind).string(),
        onBack = { state.eventSink(BlockListEvent.Back) },
        modifier = modifier,
        listState = listState,
        edgeToEdge = true,
    ) {
        errorItem(state.actionError, key = "action-error")
        // One card of person rows, with no activity line and no relationship badge (graph/people-lists, Blocked and muted lists).
        pagedRefreshStatus(state.accounts, state.loadErrorKind, onRetry = { state.eventSink(BlockListEvent.Retry) })
        if (state.accounts.items.isNotEmpty()) {
            item(key = "accounts") {
                val byDid = state.accounts.items.associateBy { it.profile.did }
                PeopleCard(null, state.accounts.items.map { it.profile }.toImmutableList()) { profile ->
                    val account = byDid.getValue(profile.did)
                    PersonRow(
                        profile,
                        onClick = { state.eventSink(BlockListEvent.Open(profile.did)) },
                        activity = BlockListTexts.note(account),
                    ) {
                        if (account.removable) {
                            AppSecondaryButton(
                                onClick = { state.eventSink(BlockListEvent.Remove(profile.did)) },
                                enabled = !state.isRemoving(account),
                            ) {
                                Text(BlockListTexts.remove(state.kind).string())
                            }
                        }
                    }
                }
            }
        }
        pagedFooter(state.accounts, state.loadErrorKind, onRetry = { state.eventSink(BlockListEvent.Retry) }) {
            EmptyListText(BlockListTexts.empty(state.kind).string())
        }
    }
}
