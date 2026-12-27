package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd

/** Asks for the next page of the shown tab's list once its end is near. */
@Composable
internal fun LoadMoreOfTab(listState: LazyListState, state: ProfileState) {
    LoadMoreAtEnd(listState, state.shownTab == ProfileTab.Posts && state.posts.canLoadMore) { state.eventSink(ProfileEvent.LoadMorePosts) }
    LoadMoreAtEnd(listState, state.shownTab == ProfileTab.Members && state.members.canLoadMore) {
        state.eventSink(ProfileEvent.LoadMoreMembers)
    }
    LoadMoreAtEnd(listState, state.shownTab == ProfileTab.Races && state.races.canLoadMore) { state.eventSink(ProfileEvent.LoadMoreRaces) }
}
