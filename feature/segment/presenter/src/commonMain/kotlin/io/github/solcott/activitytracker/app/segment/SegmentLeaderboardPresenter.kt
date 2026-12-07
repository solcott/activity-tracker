package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.rememberRankBoard
import io.github.solcott.activitytracker.app.rememberShownName
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.currentName

@CircuitInject(SegmentLeaderboardScreen::class, SessionScope::class)
@Composable
fun SegmentLeaderboardPresenter(
    screen: SegmentLeaderboardScreen,
    navigator: Navigator,
    segments: SegmentRepository,
): SegmentLeaderboardState {
    val uri = AtUri(screen.uri)
    val filters = rememberBoardFilters(BoardKind.Leaderboard, screen.board)
    // Each board is its own list, and the viewer's own entry, each page's meta, changes with it (rememberRankBoard).
    val board =
        rememberRankBoard(uri, filters.key, viewerOf = { it.viewer }, athleteOf = { entry: LeaderboardEntry -> entry.athlete }) { cursor ->
            segments.leaderboardPage(uri, filters.period, filters.scope, filters.requested, cursor, filters.brackets)
        }
    val entries = board.entries
    val types = rememberBoardTypes(entries.meta, filters.requested)

    return SegmentLeaderboardState(
        name = rememberShownName(screen.name, uri) { segments.segment(uri).currentName },
        filters = filters.fields(types),
        entries = entries,
        viewerEntry = board.viewerEntry,
    ) { event ->
        when (event) {
            SegmentLeaderboardEvent.Back -> navigator.pop()
            SegmentLeaderboardEvent.LoadMore -> board.loadMore()
            SegmentLeaderboardEvent.Retry -> board.retry()
            is SegmentLeaderboardEvent.OpenActivity -> navigator.goTo(ActivityDetailScreen(event.uri.value))
        }
    }
}
