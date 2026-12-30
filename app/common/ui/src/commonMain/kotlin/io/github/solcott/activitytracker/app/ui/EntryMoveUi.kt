package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.EntryEvent
import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.EntryTexts
import io.github.solcott.activitytracker.app.record.StartMove
import io.github.solcott.activitytracker.app.record.StartMoveTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * The When strip of a recording (feed/time-correction): its date and start, or how far off its clock was, with what was recorded to
 * restore; its time zone, and which was right once a zone changes the clock; and what the correction does.
 */
@Composable
internal fun ColumnScope.MoveFields(fields: EntryFields, move: StartMove, enabled: Boolean) {
    val send = fields.eventSink
    if (move.byAmount) AmountFields(fields, move, enabled) else EntryGrid(whenCells(fields, enabled).toImmutableList())
    StartMoveTexts.recorded(fields)?.let {
        RecordedLine(it, StartMoveTexts.restoreSpoken, EntryTags.RESTORE_START, enabled) { send(EntryEvent.RestoreStart) }
    }
    TimeZoneField(
        StartMoveTexts.zone(move).string(),
        move.zones,
        { send(EntryEvent.ZonePicked(it)) },
        enabled,
        Modifier.fillMaxWidth().testTag(EntryTags.ZONE),
    )
    move.question?.let { question ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(StartMoveTexts.question.string(), style = MaterialTheme.typography.titleSmall)
            AppChoiceRow(
                persistentListOf(StartMoveTexts.moment(question).string(), StartMoveTexts.clock(question).string()),
                selected = if (question.keepsClock) 1 else 0,
                onSelect = { send(EntryEvent.KeepsClockChanged(it == 1)) },
                Modifier.testTag(EntryTags.ZONE_QUESTION),
                enabled = enabled,
            )
        }
    }
    AppTextButton(
        onClick = { send(EntryEvent.ByAmountChanged(!move.byAmount)) },
        Modifier.flushStart().testTag(EntryTags.BY_AMOUNT),
        enabled = enabled,
    ) {
        Text((if (move.byAmount) StartMoveTexts.byTime else StartMoveTexts.byAmount).string())
    }
    StartMoveTexts.line(fields)?.let { QuietLine(it) }
}

/** Earlier or later than recorded, by how many hours and minutes, and the start that gives. */
@Composable
private fun ColumnScope.AmountFields(fields: EntryFields, move: StartMove, enabled: Boolean) {
    AppChoiceRow(
        persistentListOf(StartMoveTexts.earlier.string(), StartMoveTexts.later.string()),
        selected = if (move.later) 1 else 0,
        onSelect = { fields.eventSink(EntryEvent.LaterChanged(it == 1)) },
        Modifier.testTag(EntryTags.DIRECTION),
        enabled = enabled,
    )
    Column {
        EntryGrid(
            listOf(
                    Triple(EntryTexts.hours, move.hours, EntryTags.MOVE_HOURS),
                    Triple(EntryTexts.minutes, move.minutes, EntryTags.MOVE_MINUTES),
                )
                .map { (label, state, tag) ->
                    EntryCell {
                        EntryTextField(
                            state,
                            label,
                            label,
                            fields.startProblem,
                            ENTRY_DIGITS,
                            "0",
                            enabled,
                            it.testTag(tag),
                            saysProblem = false,
                        )
                    }
                }
                .toImmutableList(),
        )
        fields.startProblem?.let { ProblemText(it) }
    }
    StartMoveTexts.result(fields)?.let { Box(Modifier.padding(start = 16.dp)) { QuietLine(it) } }
}
