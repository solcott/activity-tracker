package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.EntryEvent
import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.EntryFigure
import io.github.solcott.activitytracker.app.record.EntryTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.isLargeText
import io.github.solcott.activitytracker.textfield.TextFieldState

/** Under a corrected distance, what the device recorded; nothing while it's as recorded. */
@Composable
private fun RecordedDistance(fields: EntryFields, enabled: Boolean) {
    EntryTexts.recordedDistance(fields)?.let {
        RecordedLine(it, EntryTexts.restoreSpoken, EntryTags.RESTORE, enabled) { fields.eventSink(EntryEvent.RestoreDistance) }
    }
}

/**
 * What the device [recorded], and the button that puts it back, [spoken] to a screen reader: at the end of its line, or where they don't
 * fit on one, under it with its label starting where the line does.
 */
@Composable
internal fun RecordedLine(recorded: AppText, spoken: AppText, tag: String, enabled: Boolean, inset: Dp = 16.dp, onRestore: () -> Unit) {
    val description = spoken.string()
    Layout(
        content = {
            QuietLine(recorded)
            AppTextButton(
                onClick = onRestore,
                Modifier.testTag(tag).semantics { contentDescription = description },
                enabled = enabled,
            ) {
                Text(EntryTexts.restore.string())
            }
        },
        // Under a field, inset as its own supporting text is.
        modifier = Modifier.fillMaxWidth().padding(start = inset),
    ) { (line, button), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val restore = button.measure(loose)
        val beside = line.maxIntrinsicWidth(constraints.maxHeight) + restore.width <= constraints.maxWidth
        val text = line.measure(if (beside) loose.copy(maxWidth = constraints.maxWidth - restore.width) else loose)
        val height = if (beside) maxOf(text.height, restore.height) else text.height + restore.height
        layout(constraints.maxWidth, height) {
            if (beside) {
                text.placeRelative(0, (height - text.height) / 2)
                restore.placeRelative(constraints.maxWidth - restore.width, (height - restore.height) / 2)
            } else {
                text.placeRelative(0, 0)
                restore.placeRelative(-AppHighlight.Horizontal.roundToPx(), text.height)
            }
        }
    }
}

internal fun whenCells(fields: EntryFields, enabled: Boolean): List<EntryCell> =
    listOf(EntryCell { DateField(fields, enabled, it) }, EntryCell { StartField(fields, enabled, it) })

/** Hours, minutes and seconds, side by side unless the text is large, with what's wrong with them under all three. */
internal fun durationCell(fields: EntryFields, enabled: Boolean): List<EntryCell> =
    listOf(
        EntryCell(span = 2, wideSpan = 3) { modifier ->
            Column(modifier) {
                val parts =
                    listOf(
                        Triple(EntryTexts.hours, fields.hours, EntryTags.HOURS),
                        Triple(EntryTexts.minutes, fields.minutes, EntryTags.MINUTES),
                        Triple(EntryTexts.seconds, fields.seconds, EntryTags.SECONDS),
                    )
                val part =
                    @Composable { (label, state, tag): Triple<AppText, TextFieldState, String>, field: Modifier ->
                        EntryTextField(
                            state,
                            label,
                            label,
                            fields.durationProblem,
                            ENTRY_DIGITS,
                            "0",
                            enabled,
                            field.testTag(tag),
                            saysProblem = false,
                        )
                    }
                if (isLargeText()) {
                    Column(verticalArrangement = Arrangement.spacedBy(ENTRY_GAP)) { parts.forEach { part(it, Modifier.fillMaxWidth()) } }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { parts.forEach { part(it, Modifier.weight(1f)) } }
                }
                fields.durationProblem?.let { ProblemText(it) }
            }
        },
    )

internal fun figureCell(figure: EntryFigure, fields: EntryFields, enabled: Boolean): EntryCell =
    if (figure == EntryFigure.Distance && !fields.offersTimes) {
        // Its own row on a phone whether or not it's corrected yet, so typing never moves the field out from under the keyboard.
        EntryCell(span = 2) { modifier ->
            Column(modifier) {
                FigureField(figure, fields, enabled, Modifier.fillMaxWidth())
                RecordedDistance(fields, enabled)
            }
        }
    } else if (figure == EntryFigure.Distance && fields.locksDistance) {
        EntryCell { LockedDistance(fields, it) }
    } else {
        EntryCell(startsRow = figure == EntryFigure.AvgHeartRate) { FigureField(figure, fields, enabled, it) }
    }

/** The distance a swim's lengths give, in its field's place: read out with where it's from, and passed over by Tab. */
@Composable
private fun LockedDistance(fields: EntryFields, modifier: Modifier = Modifier) {
    val spoken = EntryTexts.spokenLabel(EntryFigure.Distance, fields).string()
    AppTextField(
        rememberReadOnlyTextFieldState(EntryTexts.distanceValue(fields).string()),
        modifier.testTag(EntryTags.figure(EntryFigure.Distance)).semantics { contentDescription = spoken },
        label = EntryTexts.label(EntryFigure.Distance, fields.units).string(),
        lineLimits = TextFieldLineLimits.SingleLine,
        derived = true,
    )
}

@Composable
private fun FigureField(figure: EntryFigure, fields: EntryFields, enabled: Boolean, modifier: Modifier = Modifier) {
    val field = fields.field(figure)
    EntryTextField(
        field.text,
        EntryTexts.label(figure, fields.units),
        EntryTexts.spokenLabel(figure, fields),
        field.problem,
        when (figure) {
            EntryFigure.Distance -> ENTRY_DECIMAL
            // Not Decimal: some numeric keyboards have no minus key.
            EntryFigure.Temperature -> ENTRY_TEXT
            else -> ENTRY_DIGITS
        },
        EntryTexts.hint(figure, fields)?.string().orEmpty(),
        enabled,
        modifier.testTag(EntryTags.figure(figure)),
    )
}

/** One typed field: [label] over it, [spoken] to a screen reader, and [problem] under it and read out with it. */
@Composable
internal fun EntryTextField(
    state: TextFieldState,
    label: AppText,
    spoken: AppText,
    problem: AppText?,
    keyboard: KeyboardOptions,
    placeholder: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    saysProblem: Boolean = true,
) {
    val description = spoken.string()
    val wrong = problem?.string()
    AppTextField(
        state,
        modifier.semantics {
            contentDescription = description
            if (wrong != null) error(wrong)
        },
        label = label.string(),
        placeholder = placeholder,
        enabled = enabled,
        isError = wrong != null,
        supportingText = wrong.takeIf { saysProblem },
        keyboardOptions = keyboard,
        lineLimits = TextFieldLineLimits.SingleLine,
    )
}

@Composable
internal fun ProblemText(problem: AppText, modifier: Modifier = Modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp)) {
    // Inset as a field's own supporting text is, unless it's under something else.
    Text(
        problem.string(),
        modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
    )
}

internal val ENTRY_DIGITS = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
internal val ENTRY_DECIMAL = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next)
internal val ENTRY_TEXT = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next)
