package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A thing in a list (a person, a club, a gear item, a place), laid out one way everywhere, as iOS's `AppItemRow` is: its [leading] picture
 * or mark, its [title] with [lines] under it [lineSpacing] apart, taking the room left, then [trailing] (a summary figure, a control that
 * takes its own taps), centred on the row 12dp apart.
 *
 * The row opens what it shows on [onClick] (null: it opens nothing). It draws its own highlight at [placement] ([HighlightPlacement.Fill]
 * in a card of rows, [HighlightPlacement.Gutter] across a list), [modifier] outside it; with a null [placement] the caller gives the
 * highlight, click and inset through [modifier] (a browse row's selection and hover).
 */
@Composable
fun AppItemRow(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    placement: HighlightPlacement? = HighlightPlacement.Fill,
    lineSpacing: Dp = 2.dp,
    leading: (@Composable RowScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    lines: @Composable ColumnScope.() -> Unit = {},
) {
    val row =
        when {
            placement == null ->
                modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            onClick == null ->
                modifier.fillMaxWidth().highlight(placement = placement).highlightInset(clickable = false, placement = placement)
            else ->
                modifier
                    .fillMaxWidth()
                    .highlight(placement = placement)
                    .clickable(role = Role.Button, onClick = onClick)
                    .highlightInset(placement = placement)
        }
    Row(row, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        leading?.invoke(this)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(lineSpacing)) {
            title()
            lines()
        }
        trailing?.invoke(this)
    }
}
