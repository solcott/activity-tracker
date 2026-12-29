package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import io.github.solcott.activitytracker.app.ui.BoardBracketChips
import io.github.solcott.activitytracker.app.ui.BoardChipRow
import io.github.solcott.activitytracker.app.ui.BoardChoiceChip
import io.github.solcott.activitytracker.app.ui.BoardScopeChip
import io.github.solcott.activitytracker.app.ui.BoardTypeChip
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem

/**
 * A segment board's choices as one row of chips under the bar (segments/segment-leaderboards, segments/segment-mayors): the date range, the
 * scope, the type when there are several to choose, then the age group, weight class and gender, then race efforts on a raced segment, each
 * its own chip naming its choice and marked while it narrows the board. While race efforts are hidden their chip leads the row instead, so
 * a phone's narrow row never scrolls the cause of a thinner board out of sight; the row starts over at its leading edge when the chip
 * moves. What each offers and says is `SegmentBoardTexts`' and [fields]', and each choice goes to [fields]' sink.
 */
@Composable
internal fun SegmentBoardChipRow(fields: BoardFilterFields) {
    val send = fields.eventSink
    val raceEfforts = fields.raceEffortsChoice
    val raceEffortsLead = raceEfforts?.narrows == true
    key(raceEffortsLead) {
        BoardChipRow {
            val raceEffortsChip: @Composable () -> Unit = {
                if (raceEfforts != null) BoardChoiceChip(raceEfforts, onSelect = { send(fields.raceEffortsEvent(it)) })
            }
            // A raced segment's leaderboard only: first while it hides race efforts, last otherwise (segments/segment-leaderboards).
            if (raceEffortsLead) raceEffortsChip()
            BoardChoiceChip(fields.periodChoice, onSelect = { it?.let { period -> send(BoardFilterEvent.PeriodChanged(period)) } })
            BoardScopeChip(fields.scopeChoice, send)
            BoardTypeChip(fields.typeChoice, send)
            BoardBracketChips(fields.ageGroupChoice, fields.weightClassChoice(LocalUnitSystem.current), fields.genderChoice, send)
            if (!raceEffortsLead) raceEffortsChip()
        }
    }
}
