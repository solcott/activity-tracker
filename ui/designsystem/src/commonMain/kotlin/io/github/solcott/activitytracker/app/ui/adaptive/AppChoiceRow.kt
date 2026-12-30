package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList

/**
 * A choice among two or three short values (ui/card-pages "Choosing a value in a row"): a radio button and its label each, one target at
 * least 48dp tall, the [selected] label bold. [selected] is an index into [labels], or -1 while nothing is chosen, which fills no button.
 * The choices sit in one row while every label fits, and otherwise all stack, one to a line; none is ever cut off. [even] spreads them over
 * the width (an event's answer): equally while every label fits its share, and by what each needs when one doesn't. Longer choices, or ones
 * with a line of explanation, are an [AppChoiceList]. With [pairs], four that don't fit one row stand two to a line, in even columns, while
 * those fit. [spoken] is what a screen reader calls each in place of its label, for one that shortens a unit.
 *
 * By keyboard, Tab reaches each choice and Space or Enter makes it; the arrows move between them without choosing, so passing over one
 * never changes a setting.
 */
@Composable
fun AppChoiceRow(
    labels: ImmutableList<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    even: Boolean = false,
    pairs: Boolean = false,
    spoken: ImmutableList<String>? = null,
) {
    // Each highlight reaches past its content, so the first button lines up with the text above it.
    BoxWithConstraints(modifier.fillMaxWidth().outdent(AppHighlight.Horizontal)) {
        val measurer = rememberTextMeasurer()
        // Measured bold, so choosing one never moves the others.
        val style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
        val density = LocalDensity.current
        val chrome = with(density) { (AppHighlight.Horizontal * 2 + RADIO_SIZE + RADIO_GAP).roundToPx() }
        val needed = remember(labels, style, density) { labels.map { measurer.measure(it, style, maxLines = 1).size.width + chrome } }
        val fits = needed.sum() <= constraints.maxWidth
        val equal = needed.all { it * labels.size <= constraints.maxWidth }
        val columns = if (fits) labels.size else if (pairs && needed.all { it * 2 <= constraints.maxWidth }) 2 else 1
        val focus = remember(labels.size) { List(labels.size) { FocusRequester() } }
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        val choice: @Composable (Int, Modifier) -> Unit = { index, place ->
            Choice(
                labels[index],
                index == selected,
                enabled,
                centered = even && fits,
                spoken = spoken?.get(index),
                onClick = { onSelect(index) },
                place.focusRequester(focus[index]).onPreviewKeyEvent { event ->
                    arrowTo(event, index, labels.size, rtl, stacked = columns < labels.size)?.let { focus[it].requestFocus() } != null
                },
            )
        }
        if (fits) {
            Row(Modifier.selectableGroup()) {
                labels.indices.forEach {
                    choice(
                        it,
                        if (even) Modifier.weight(if (equal) 1f else needed[it].toFloat())
                        else Modifier.widthIn(min = with(density) { needed[it].toDp() }),
                    )
                }
            }
        } else {
            Column(Modifier.selectableGroup()) {
                labels.indices.chunked(columns).forEach { row -> Row { row.forEach { choice(it, Modifier.weight(1f)) } } }
            }
        }
    }
}

@Composable
private fun Choice(
    label: String,
    chosen: Boolean,
    enabled: Boolean,
    centered: Boolean,
    spoken: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .highlight()
            .selectable(chosen, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = MIN_TARGET)
            .highlightInset(clickable = enabled)
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
        horizontalArrangement = Arrangement.spacedBy(RADIO_GAP, if (centered) Alignment.CenterHorizontally else Alignment.Start),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(chosen, onClick = null)
        Text(
            label,
            if (spoken == null) Modifier else Modifier.semantics { contentDescription = spoken },
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (chosen) FontWeight.SemiBold else null,
        )
    }
}

/** A radio button with no click of its own: its 20dp ring and the 2dp round it. */
private val RADIO_SIZE = 24.dp
private val RADIO_GAP = 8.dp
private val MIN_TARGET = 48.dp
