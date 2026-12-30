package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solcott.activitytracker.app.record.LengthLine
import io.github.solcott.activitytracker.app.record.LengthsEvent
import io.github.solcott.activitytracker.app.record.LengthsSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.isLargeText
import io.github.solcott.activitytracker.app.ui.adaptive.stripToggle

/**
 * One length or rest of the sheet (feed/length-editor): its number, stroke, time and strokes in columns, read out as one. A length opens to
 * what can be done to it, which a screen reader also has as the row's own actions; while the [sheet] is selecting it is a checkbox.
 */
@Composable
internal fun LengthRow(line: LengthLine, sheet: LengthsSheet, send: (LengthsEvent) -> Unit) {
    Column {
        val selecting = sheet.selecting
        val acts = if (selecting) line.number != null else line.opens
        val spoken = line.spoken.string()
        val actions = if (selecting) emptyList() else line.actions.map { it.name.string() to it.event }
        val row =
            Modifier.fillMaxWidth()
                .testTag(ActivityFormLengthsTags.row(line.index))
                .highlight(selected = selecting && line.selected, placement = HighlightPlacement.Bleed)
        val control =
            when {
                !acts -> row
                selecting -> row.selects(line, sheet, send)
                else -> row.stripToggle(line.opened, onToggle = { send(LengthsEvent.Toggle(line.index)) })
            }
        Row(
            control
                .semantics(mergeDescendants = true) {
                    contentDescription = spoken
                    if (acts && actions.isNotEmpty()) {
                        customActions = actions.map { (name, event) ->
                            CustomAccessibilityAction(name) {
                                send(event)
                                true
                            }
                        }
                    }
                }
                .highlightInset(clickable = acts, placement = HighlightPlacement.Bleed),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A rest's is only held open, so its words stay in the strokes' column.
            if (selecting)
                AppCheckbox(line.selected, onCheckedChange = null, modifier = if (acts) Modifier else Modifier.silent().alpha(0f))
            Figures(line)
        }
        if (line.opened && !selecting) Actions(line, sheet, send)
    }
}

/** The row's columns, which the row says as one sentence. */
@Composable
private fun RowScope.Figures(line: LengthLine) {
    val colors = MaterialTheme.colorScheme
    val body = MaterialTheme.typography.bodyLarge
    val figure = body.merge(TextStyle(fontFeatureSettings = "tnum", textAlign = TextAlign.End))
    val color = if (line.number == null) colors.onSurfaceVariant else colors.onSurface
    // As wide as three digits whatever the text's size, so a rest, with no number, lines up too.
    val numbers = with(LocalDensity.current) { 28.sp.toDp() }
    Text(
        line.numberText.string(),
        Modifier.silent().widthIn(min = numbers),
        style = body.copy(fontFeatureSettings = "tnum"),
        color = colors.onSurfaceVariant,
    )
    // Beside each other, large figures leave a stroke's name no room, so they go under it.
    val under = isLargeText()
    Column(Modifier.silent().weight(1f)) {
        Text(line.name.string(), style = body, color = color)
        if (under) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(line.time.string(), style = figure, color = color)
                line.strokesText?.let { Text(it.string(), style = figure, color = colors.onSurfaceVariant) }
            }
        }
        line.note?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
    }
    if (under) return
    Text(line.time.string(), Modifier.silent(), style = figure, color = color)
    Text(line.strokesText?.string().orEmpty(), Modifier.silent().widthIn(min = 32.dp), style = figure, color = color)
}

/** Drawn, and left to the row to say. */
private fun Modifier.silent(): Modifier = clearAndSetSemantics {}

@Composable
private fun Actions(line: LengthLine, sheet: LengthsSheet, send: (LengthsEvent) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().flushStart()) {
        line.actions.forEach { action -> AppTextButton(onClick = { send(action.event) }) { Text(action.name.string()) } }
        if (line.number != null) ChangeStroke(sheet.strokes, send)
    }
}

/** A checkbox: pressing it selects the length or takes it off, and with Shift all from the last one touched; the arrow keys move along. */
@Composable
private fun Modifier.selects(line: LengthLine, sheet: LengthsSheet, send: (LengthsEvent) -> Unit): Modifier {
    val window = LocalWindowInfo.current
    val focus = LocalFocusManager.current
    return onPreviewKeyEvent { event ->
            if (event.isShiftPressed && event.key == Key.Spacebar) {
                if (event.type == KeyEventType.KeyDown) send(LengthsEvent.Select(line.index, extend = true))
                return@onPreviewKeyEvent true
            }
            val step = event.step() ?: return@onPreviewKeyEvent false
            val next = sheet.next(line.index, step)
            if (event.isShiftPressed && next != null) {
                if (!line.selected) send(LengthsEvent.Select(line.index))
                send(LengthsEvent.Select(next, extend = true))
            }
            next != null && focus.moveFocus(if (step > 0) FocusDirection.Down else FocusDirection.Up)
        }
        .toggleable(line.selected, role = Role.Checkbox) {
            send(LengthsEvent.Select(line.index, extend = window.keyboardModifiers.isShiftPressed))
        }
}

/** The next length [step] rows on, past any rest; null at the list's end. */
private fun LengthsSheet.next(index: Int, step: Int): Int? {
    val from = rows.indexOfFirst { it.index == index }
    val onward = generateSequence(from + step) { it + step }.takeWhile { it in rows.indices }.map { rows[it] }
    return onward.firstOrNull { it.number != null }?.index
}

/** One down or up, for an arrow key pressed. */
private fun KeyEvent.step(): Int? =
    when (key.takeIf { type == KeyEventType.KeyDown }) {
        Key.DirectionDown -> 1
        Key.DirectionUp -> -1
        else -> null
    }
