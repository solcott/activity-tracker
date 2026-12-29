package io.github.solcott.activitytracker.app.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.EntryEvent
import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.EntryFigure
import io.github.solcott.activitytracker.app.record.EntryTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.StripMotion
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.app.ui.adaptive.isLargeText
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.toImmutableList

/** Add activity's figures card: when, how long and how far lie open, with the rest under More figures (DESIGN.md "Activity form"). */
@Composable
fun EntryFigures(fields: EntryFields, enabled: Boolean, modifier: Modifier = Modifier) {
    val send = fields.eventSink
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ENTRY_GAP)) {
        UnitSystemPicker(fields.units, { send(EntryEvent.UnitsChanged(it)) }, Modifier.fillMaxWidth(), enabled)
        EntryGrid(
            (whenCells(fields, enabled) + durationCell(fields, enabled) + MAIN.map { figureCell(it, fields, enabled) }).toImmutableList(),
        )
        EndsLine(fields)
        AppTextButton(
            onClick = { send(EntryEvent.MoreChanged(!fields.moreOpen)) },
            Modifier.flushStart().testTag(EntryTags.MORE),
            enabled = enabled,
        ) {
            Text((if (fields.moreOpen) EntryTexts.less else EntryTexts.more).string())
        }
        AnimatedVisibility(visible = fields.moreOpen, enter = StripMotion.enter, exit = StripMotion.exit) {
            EntryGrid(MORE.map { figureCell(it, fields, enabled) }.toImmutableList())
        }
    }
}

/** Edit activity's strips of a manual entry, each under a divider, the one [open] names lying open; nothing when [fields] is null. */
@Composable
fun EntryStrips(fields: EntryFields?, open: String?, enabled: Boolean, toggle: (String) -> Unit, modifier: Modifier = Modifier) {
    if (fields == null) return
    Column(modifier) {
        AppStripDivider()
        EntryWhenStrip(fields, open == EntryTags.WHEN, enabled, onToggle = { toggle(EntryTags.WHEN) })
        AppStripDivider()
        EntryFiguresStrip(fields, open == EntryTags.FIGURES, enabled, onToggle = { toggle(EntryTags.FIGURES) })
    }
}

/** Edit activity's When strip: a manual entry's date and start. */
@Composable
fun EntryWhenStrip(fields: EntryFields, isOpen: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    EntryStrip(EntryTexts.whenTitle, EntryTexts.whenSummary(fields), fields, isOpen, onToggle, EntryTags.WHEN, modifier) {
        EntryGrid(whenCells(fields, enabled).toImmutableList())
        EndsLine(fields)
    }
}

/** Edit activity's Figures strip: every figure of a manual entry. */
@Composable
fun EntryFiguresStrip(fields: EntryFields, isOpen: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    EntryStrip(EntryTexts.figuresTitle, EntryTexts.figuresSummary(fields), fields, isOpen, onToggle, EntryTags.FIGURES, modifier) {
        UnitSystemPicker(fields.units, { fields.eventSink(EntryEvent.UnitsChanged(it)) }, Modifier.fillMaxWidth(), enabled)
        EntryGrid((durationCell(fields, enabled) + (MAIN + MORE).map { figureCell(it, fields, enabled) }).toImmutableList())
        EndsLine(fields)
    }
}

@Composable
private fun EntryStrip(
    title: AppText,
    summary: AppText,
    fields: EntryFields,
    isOpen: Boolean,
    onToggle: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    AppSummaryStrip(
        title.string(),
        summary.string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
        rowModifier = Modifier.testTag(tag),
        opens = !fields.unreadable,
        summaryMaxLines = if (fields.unreadable) Int.MAX_VALUE else 2,
    ) {
        content()
    }
}

/** When it ends, and its pace or speed. */
@Composable
private fun EndsLine(fields: EntryFields) {
    EntryTexts.endsLine(fields)?.let {
        Text(
            it.string(),
            Modifier.testTag(EntryTags.LINE),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun whenCells(fields: EntryFields, enabled: Boolean): List<EntryCell> =
    listOf(EntryCell { DateField(fields, enabled, it) }, EntryCell { StartField(fields, enabled, it) })

/** Hours, minutes and seconds, side by side unless the text is large, with what's wrong with them under all three. */
private fun durationCell(fields: EntryFields, enabled: Boolean): List<EntryCell> =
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
                            DIGITS,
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

private fun figureCell(figure: EntryFigure, fields: EntryFields, enabled: Boolean): EntryCell =
    EntryCell(startsRow = figure == EntryFigure.AvgHeartRate) { modifier ->
        val field = fields.field(figure)
        EntryTextField(
            field.text,
            EntryTexts.label(figure, fields.units),
            EntryTexts.spokenLabel(figure, fields.units),
            field.problem,
            when (figure) {
                EntryFigure.Distance -> DECIMAL
                // Not Decimal: some numeric keyboards have no minus key.
                EntryFigure.Temperature -> TEXT
                else -> DIGITS
            },
            EntryTexts.optional.string(),
            enabled,
            modifier.testTag(EntryTags.figure(figure)),
        )
    }

/** One typed field: [label] over it, [spoken] to a screen reader, and [problem] under it and read out with it. */
@Composable
private fun EntryTextField(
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
private fun ProblemText(problem: AppText) {
    // Inset as a field's own supporting text is.
    Text(
        problem.string(),
        Modifier.padding(start = 16.dp, top = 4.dp, end = 16.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
    )
}

private val MAIN = listOf(EntryFigure.Distance, EntryFigure.ElevationGain, EntryFigure.Temperature)
private val MORE = listOf(EntryFigure.AvgHeartRate, EntryFigure.MaxHeartRate, EntryFigure.AvgPower, EntryFigure.Calories)

private val DIGITS = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
private val DECIMAL = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next)
private val TEXT = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next)
