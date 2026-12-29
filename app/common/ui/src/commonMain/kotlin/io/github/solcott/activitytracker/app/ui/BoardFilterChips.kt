package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.boards.BoardChoice
import io.github.solcott.activitytracker.app.segment.BoardFilterEvent

// The chips a segment's boards and a race's board share (segments/segment-leaderboards, segments/race-boards). Each board lays them in its
// own order within its [BoardChipRow].

/** The board type's chip, when there is one to choose. */
@Composable
fun BoardTypeChip(choice: BoardChoice?, send: (BoardFilterEvent) -> Unit) {
    if (choice != null) BoardChoiceChip(choice, onSelect = { board -> board?.let { send(BoardFilterEvent.BoardChanged(it)) } })
}

/** Everyone or Following. */
@Composable
fun BoardScopeChip(choice: BoardChoice, send: (BoardFilterEvent) -> Unit) {
    BoardChoiceChip(choice, onSelect = { it?.let { scope -> send(BoardFilterEvent.ScopeChanged(scope)) } })
}

/** The age group, weight class and gender chips (segments/leaderboard-brackets). */
@Composable
fun BoardBracketChips(ageGroup: BoardChoice, weightClass: BoardChoice, gender: BoardChoice, send: (BoardFilterEvent) -> Unit) {
    BoardChoiceChip(ageGroup, onSelect = { send(BoardFilterEvent.AgeGroupChanged(it)) })
    BoardChoiceChip(weightClass, onSelect = { send(BoardFilterEvent.WeightClassChanged(it)) })
    BoardChoiceChip(gender, onSelect = { send(BoardFilterEvent.GenderChanged(it)) })
}
