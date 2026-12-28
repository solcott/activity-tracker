package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solcott.activitytracker.app.record.SetEntry
import io.github.solcott.activitytracker.app.record.SetSheet
import io.github.solcott.activitytracker.app.record.SetsEvent
import io.github.solcott.activitytracker.app.record.SetsTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField

/** Where focus stops in one set's row. */
@Stable
private class SetFocus {
    val first = FocusRequester()
    val weight = FocusRequester()
    val remove = FocusRequester()
}

/** How focus moves through one set's row, on each of its stops. */
@Immutable private class RowFocus(val first: Modifier, val weight: Modifier, val remove: Modifier)

/**
 * The sheet's sets, one row each under the columns' names. Tab goes along the fields, a set's reps, its weight, then the next set's reps,
 * and reaches the remove buttons after the last field, so typing a workout never stops on one. A new exercise starts in its first field.
 */
@Composable
internal fun SetFields(sheet: SetSheet, wide: Boolean, send: (SetsEvent) -> Unit) {
    if (sheet.sets.isEmpty()) return
    val recordedColumn = wide && !sheet.timed && sheet.hasRecordedTimes
    val stops = sheet.sets.map { set -> key(set.id) { remember { SetFocus() } } }
    // A recorded set's time isn't a field, so on Time its row starts at the weight.
    val starts = sheet.sets.mapIndexed { i, set -> if (sheet.timed && set.recordedTime != null) stops[i].weight else stops[i].first }
    if (sheet.isNew) SideEffect(Unit) { starts.first().requestFocus() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Headings(sheet, recordedColumn)
        sheet.sets.forEachIndexed { i, set ->
            key(set.id) {
                SetRow(
                    set,
                    sheet,
                    recordedColumn,
                    onRemove = { send(SetsEvent.RemoveSet(set.id)) },
                    focus =
                        RowFocus(
                            first =
                                Modifier.focusRequester(stops[i].first).focusProperties {
                                    next = stops[i].weight
                                    if (i > 0) previous = stops[i - 1].weight
                                },
                            weight =
                                Modifier.focusRequester(stops[i].weight).focusProperties {
                                    next = starts.getOrNull(i + 1) ?: stops.first().remove
                                },
                            remove =
                                Modifier.focusRequester(stops[i].remove).focusProperties {
                                    stops.getOrNull(i + 1)?.let { next = it.remove }
                                    previous = if (i > 0) stops[i - 1].remove else stops.last().weight
                                },
                        ),
                    last = i == sheet.sets.lastIndex,
                )
            }
        }
    }
}

/** The columns' names, which each field says itself to a screen reader. */
@Composable
private fun Headings(sheet: SetSheet, recordedColumn: Boolean) {
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Heading(SetsTexts.setNumber, Modifier.widthIn(min = numberWidth))
        Heading(if (sheet.timed) SetsTexts.time else SetsTexts.reps, Modifier.weight(1f))
        Heading(SetsTexts.weight(sheet.units), Modifier.weight(1f))
        if (recordedColumn) Heading(SetsTexts.recorded, Modifier.width(RECORDED_WIDTH))
        Spacer(Modifier.width(REMOVE_WIDTH))
    }
}

@Composable
private fun Heading(text: AppText, modifier: Modifier = Modifier) {
    Text(text.string(), modifier, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SetRow(
    set: SetEntry,
    sheet: SetSheet,
    recordedColumn: Boolean,
    onRemove: () -> Unit,
    focus: RowFocus,
    last: Boolean,
) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(set.numberText.string(), Modifier.widthIn(min = numberWidth), style = MaterialTheme.typography.bodyLarge)
            RepsOrTime(set, sheet.timed, focus.first)
            val weightLabel = set.weightLabel(sheet.units).string()
            AppTextField(
                set.weight,
                modifier = focus.weight.weight(1f).semantics { contentDescription = weightLabel },
                isError = set.weightWrong,
                keyboardOptions =
                    KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = if (last) ImeAction.Done else ImeAction.Next),
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            if (recordedColumn) Recorded(set, set.recordedTime, Modifier.width(RECORDED_WIDTH))
            AppIconButton(AppIcon.Close, set.removeLabel.string(), onClick = onRemove, modifier = focus.remove)
        }
        // On Time the recorded time is in the time's own column, and a wide sheet has a column for it.
        if (!recordedColumn && !sheet.timed) {
            set.recordedLine?.let {
                Recorded(set, it, Modifier.padding(start = numberWidth + 8.dp, top = 4.dp))
            }
        }
    }
}

/** The set's reps, or its time: typed as a field, or as recorded, which can't be edited. */
@Composable
private fun RowScope.RepsOrTime(set: SetEntry, timed: Boolean, modifier: Modifier = Modifier) {
    if (timed && set.recordedTime != null) {
        Recorded(set, set.recordedTime, Modifier.weight(1f))
        return
    }
    val label = (if (timed) set.timeLabel else set.repsLabel).string()
    // One field per kind, so switching doesn't hand one's cursor to the other.
    key(timed) {
        AppTextField(
            if (timed) set.time else set.reps,
            modifier = modifier.weight(1f).semantics { contentDescription = label },
            placeholder = if (timed) SetsTexts.timeHint.string() else null,
            isError = if (timed) set.timeWrong else set.repsWrong,
            // Text for a time: the number keyboards have no colon.
            keyboardOptions =
                KeyboardOptions(keyboardType = if (timed) KeyboardType.Text else KeyboardType.Number, imeAction = ImeAction.Next),
            lineLimits = TextFieldLineLimits.SingleLine,
        )
    }
}

@Composable
private fun Recorded(set: SetEntry, text: AppText?, modifier: Modifier = Modifier) {
    val label = set.recordedLabel?.string()
    Text(
        text?.string().orEmpty(),
        if (label == null) modifier else modifier.semantics { contentDescription = label },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The set numbers' column, as wide as its heading at any text size. */
private val numberWidth: Dp
    @Composable @ReadOnlyComposable get() = with(LocalDensity.current) { 28.sp.toDp() }

private val RECORDED_WIDTH = 80.dp
private val REMOVE_WIDTH = 48.dp
