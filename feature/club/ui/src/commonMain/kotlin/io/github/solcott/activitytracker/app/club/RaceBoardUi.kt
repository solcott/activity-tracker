package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.BoardBracketChips
import io.github.solcott.activitytracker.app.ui.BoardChipRow
import io.github.solcott.activitytracker.app.ui.BoardScopeChip
import io.github.solcott.activitytracker.app.ui.BoardTypeChip
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.RankBoardScreen
import io.github.solcott.activitytracker.app.ui.RankRow
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.RaceEntry

/**
 * A race's board (segments/race-boards, design 2A), drawn as the segment leaderboard is: the type, Following and the age, weight and gender
 * brackets as one row of chips; for a viewer with a finish who isn't shown, the notice "You're not on the results" naming their time with
 * Show me; each racer's rank, avatar and name, the day and the time, opening their activity; the muted footnote after them; and the
 * viewer's own place pinned under the list with its gap to first ("+16:12") while it isn't among the rows loaded.
 */
@CircuitInject(RaceBoardScreen::class, SessionScope::class)
@Composable
fun RaceBoardUi(state: RaceBoardState, modifier: Modifier = Modifier) {
    val pad = Modifier.padding(vertical = 6.dp)
    // More under a notice, clear of the winner's band.
    val notice = Modifier.padding(top = 6.dp, bottom = 14.dp)
    RankBoardScreen(
        title = state.title.string(),
        entries = state.entries,
        errorKind = UiError.Kind.LoadRaceBoard,
        emptyText = RaceTexts.boardEmpty.string(),
        onBack = { state.eventSink(RaceBoardEvent.Back) },
        onLoadMore = { state.eventSink(RaceBoardEvent.LoadMore) },
        onRetry = { state.eventSink(RaceBoardEvent.Retry) },
        key = { it.athlete.did.value },
        leader = state.leader,
        onOpen = { state.eventSink(RaceBoardEvent.OpenActivity(it.finish.activity)) },
        ownPlace =
            state.ownPlace?.let { own ->
                val finish = own.finish ?: return@let null
                {
                    OwnFinishRow(state.viewerDid, own.rank ?: 0, finish, state.ownDay?.string(), gap = state.gap?.string()) {
                        state.eventSink(RaceBoardEvent.OpenActivity(finish.activity))
                    }
                }
            },
        modifier = modifier,
        header = { RaceBoardChipRow(state.filters) },
        top = {
            state.sharedDay?.let { day ->
                item(key = "day") {
                    Text(day.string(), pad, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            state.noticeLine?.let { line ->
                item(key = "not-shown") { NotShownNotice(state, line.string(), notice) }
            }
            if (state.showsMoved) {
                item(key = "moved") {
                    AppNotice(RaceTexts.moved.string(), RaceTexts.movedLine.string(), notice)
                }
            }
            errorItem(state.error, key = "choice-error")
        },
        bottom = {
            item(key = "footnote") {
                Text(
                    RaceTexts.footnote.string(),
                    pad,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    ) { entry ->
        EntryRow(state, entry)
    }
}

/** "You're not on the results", their time and that only racers who choose to be shown are listed, with Show me, or the sign-in note. */
@Composable
private fun NotShownNotice(state: RaceBoardState, line: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        state.signInNotice?.let { SignInAgainNoticeUi(it, onSignInAgain = { state.eventSink(RaceBoardEvent.SignInAgain) }) }
        AppNotice(
            RaceTexts.notShown.string(),
            line,
            action = {
                AppButton(onClick = { state.eventSink(RaceBoardEvent.ShowMe) }, enabled = state.canShowMe) {
                    Text(RaceTexts.showMeAction.string())
                }
            },
        )
    }
}

/** The board's choices as the segment board's row of chips, without a date range. */
@Composable
private fun RaceBoardChipRow(fields: RaceBoardFilterFields) {
    val send = fields.eventSink
    BoardChipRow {
        BoardTypeChip(fields.typeChoice, send)
        BoardScopeChip(fields.scopeChoice, send)
        BoardBracketChips(fields.ageGroupChoice, fields.weightClassChoice(LocalUnitSystem.current), fields.genderChoice, send)
    }
}

@Composable
private fun EntryRow(state: RaceBoardState, entry: RaceEntry) {
    RankRow(
        state.rank(entry).string(),
        accented = state.accents(entry),
        entry.athlete,
        detail = state.rowDay(entry)?.string(),
        value = state.time(entry).string(),
        onClick = { state.eventSink(RaceBoardEvent.OpenActivity(entry.finish.activity)) },
        own = state.isOwn(entry),
        gap = state.rowGap(entry),
    )
}
