package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.boards.RankBoardTexts
import io.github.solcott.activitytracker.app.boards.RowGap
import io.github.solcott.activitytracker.app.ui.RankBoardScreen
import io.github.solcott.activitytracker.app.ui.RankRow
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.leaderboard_empty
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import org.jetbrains.compose.resources.stringResource

/**
 * A segment's leaderboard: the period, then the scope, the e-bike board for a ride segment, and the age, weight and gender brackets as
 * chips above the entries, each with its rank, athlete, time and date, the viewer's own marked; the viewer's own place pinned under the
 * list, with their gap to first, when it isn't among those loaded. A ranked lap track's is titled Best laps (segments/lap-tracks), each
 * best lap, its laps after the day ("May 31 · 24 laps"). Tapping an entry opens its activity. What it offers and says is
 * `SegmentBoardTexts`' and the state's.
 */
@CircuitInject(SegmentLeaderboardScreen::class, SessionScope::class)
@Composable
fun SegmentLeaderboardUi(state: SegmentLeaderboardState, modifier: Modifier = Modifier) {
    RankBoardScreen(
        title = state.title.string(),
        entries = state.entries,
        errorKind = UiError.Kind.LoadLeaderboard,
        emptyText = stringResource(Res.string.leaderboard_empty),
        onBack = { state.eventSink(SegmentLeaderboardEvent.Back) },
        onLoadMore = { state.eventSink(SegmentLeaderboardEvent.LoadMore) },
        onRetry = { state.eventSink(SegmentLeaderboardEvent.Retry) },
        key = { it.athlete.did.value },
        leader = state.leader,
        onOpen = { state.eventSink(SegmentLeaderboardEvent.OpenActivity(it.effort.activity)) },
        ownPlace =
            state.viewerEntry?.let { own ->
                {
                    EntryRow(
                        state,
                        own,
                        note = state.gap?.string(),
                        // The pinned line says it already.
                        gap = null,
                        onClick = { state.eventSink(SegmentLeaderboardEvent.OpenActivity(own.effort.activity)) },
                    )
                }
            },
        modifier = modifier,
        header = { SegmentBoardChipRow(state.filters) },
    ) { entry ->
        EntryRow(state, entry, onClick = { state.eventSink(SegmentLeaderboardEvent.OpenActivity(entry.effort.activity)) })
    }
}

/** One athlete's place: rank, avatar and name, their time (or best lap) and the day they rode it, and [note] under that. */
@Composable
private fun EntryRow(
    state: SegmentLeaderboardState,
    entry: LeaderboardEntry,
    onClick: () -> Unit,
    note: String? = null,
    gap: RowGap? = state.rowGap(entry),
) {
    RankRow(
        RankBoardTexts.rank(entry.rank).string(),
        accented = state.accents(entry),
        entry.athlete,
        detail = state.day(entry).string(),
        value = SegmentBoardTexts.time(entry).string(),
        onClick = onClick,
        own = state.isOwn(entry),
        note = note,
        gap = gap,
        badge = SegmentBoardTexts.raceMark(entry)?.string(),
    )
}
