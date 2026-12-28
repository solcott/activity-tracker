package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.isLargeText
import kotlinx.collections.immutable.ImmutableList

/**
 * A field, or fields kept together, taking [span] of the grid's columns ([wideSpan] of four); [startsRow] keeps it off the end of a phone's
 * row, beside a figure it has nothing to do with.
 */
@Immutable
internal class EntryCell(
    val span: Int = 1,
    val wideSpan: Int = span,
    val startsRow: Boolean = false,
    val content: @Composable (Modifier) -> Unit,
)

/** [cells] in rows, in reading order: four columns in a wide card, two on a phone (one alone takes both), one in large text. */
@Composable
internal fun EntryGrid(cells: ImmutableList<EntryCell>) {
    val large = isLargeText()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = !large && maxWidth >= WIDE
        val columns = if (large) 1 else if (wide) WIDE_COLUMNS else 2
        fun span(cell: EntryCell) = if (wide) cell.wideSpan else cell.span.coerceAtMost(columns)
        val rows = rowsOf(cells, columns, wide, ::span)
        Column(verticalArrangement = Arrangement.spacedBy(ENTRY_GAP)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(ENTRY_GAP)) {
                    row.forEach { it.content(Modifier.weight(span(it).toFloat())) }
                    val left = columns - row.sumOf(::span)
                    if (wide && left > 0) Spacer(Modifier.weight(left.toFloat()))
                }
            }
        }
    }
}

/** [cells] in rows of [columns], each cell as wide as [span] says; unless [wide], one that starts a row never follows another. */
private fun rowsOf(cells: List<EntryCell>, columns: Int, wide: Boolean, span: (EntryCell) -> Int): List<List<EntryCell>> {
    val rows = mutableListOf<MutableList<EntryCell>>()
    cells.forEach { cell ->
        val row = rows.lastOrNull()
        val fits = row != null && row.sumOf(span) + span(cell) <= columns && (wide || !cell.startsRow)
        if (row != null && fits) row += cell else rows += mutableListOf(cell)
    }
    return rows
}

/** Between an entry's fields. */
internal val ENTRY_GAP = 12.dp

/** The card's width from which four fields go across. */
private val WIDE = 560.dp
private const val WIDE_COLUMNS = 4
