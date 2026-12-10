package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.edgeFades
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Each lap's time, distance, speed and effort, a row per lap, read by a screen reader as one sentence each, with its intensity when the
 * laps record one. A [ski] day's laps are its runs, numbered, with their descent, and its lift rides. Shows the first [maxRows].
 */
@Composable
internal fun LapTable(
    laps: ImmutableList<LapRow>,
    ski: Boolean = false,
    cadence: StreamKind = StreamKind.Cadence,
    maxRows: Int = Int.MAX_VALUE,
) {
    DetailTableRows(LapTableTexts.of(laps, ski, LocalUnitSystem.current, cadence), if (ski) RUN_NAME_WIDTH else LAP_NUMBER_WIDTH, maxRows)
}

/**
 * A header row, then the first [maxRows] of [table]'s rows, each read by a screen reader as one sentence, in a [TableFrame] whose first
 * column is [firstWidth] wide; its wide column (a name) gets [WIDE_SHARE] times the width. The laps', lengths', sets' and legs' tables.
 */
@Composable
internal fun DetailTableRows(table: DetailTable, firstWidth: Dp, maxRows: Int = Int.MAX_VALUE) {
    TableFrame(table.headers.size, firstWidth, table.wideColumn) {
        TableCells(
            table.headers.map { it.string() }.toImmutableList(),
            header = true,
            firstWidth = firstWidth,
            wideColumn = table.wideColumn,
        )
        for (row in table.rows.take(maxRows)) {
            val spoken = row.spoken.string()
            TableCells(
                row.cells.map { it.string() }.toImmutableList(),
                header = false,
                Modifier.clearAndSetSemantics { contentDescription = spoken },
                firstWidth,
                table.wideColumn,
            )
        }
    }
}

/**
 * A table's rows, as wide as their space, or, when [columns] would be narrower than [MIN_CELL_WIDTH] each, at that width and scrolled
 * sideways, so a cell keeps its number on one line rather than breaking a word. A scrolled table keeps its first column (the lap, leg,
 * length or set) in place, each row's other cells scrolling together beside it (feed/activity-page-layout "A wide table keeps its first
 * column"); one whose first column is a wide name (a ski day's lifts) scrolls whole. An edge with more beyond it fades out, so the cut-off
 * column reads as more to scroll to.
 */
@Composable
internal fun TableFrame(columns: Int, firstWidth: Dp, wideColumn: Int, content: @Composable TableScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val shares = (columns - 1) + if (wideColumn > 0) WIDE_SHARE - 1 else 0
        val first = if (wideColumn == 0) MIN_CELL_WIDTH * WIDE_SHARE else firstWidth
        val needed = first + MIN_CELL_WIDTH * shares + CELL_GAP * (columns - 1)
        val scroll = rememberScrollState()
        val fits = maxWidth >= needed
        val scrollsWhole = !fits && wideColumn == 0
        val rows =
            if (scrollsWhole) Modifier.edgeFades(scroll, EDGE_FADE).horizontalScroll(scroll).width(needed) else Modifier.fillMaxWidth()
        val scope = TableScope(if (fits || scrollsWhole) null else scroll, needed - first - CELL_GAP)
        Column(rows, verticalArrangement = Arrangement.spacedBy(TABLE_ROW_GAP)) { scope.content() }
    }
}

/**
 * A [TableFrame]'s rows' shared layout: when it keeps its first column in place, the [scroll] its rows' other cells share, and [restWidth],
 * how wide those cells are together; a null [scroll] when the table fits or scrolls whole.
 */
@Stable internal class TableScope(val scroll: ScrollState?, val restWidth: Dp)

/**
 * A row of a table: its first cell [firstWidth] wide (a number or short name), the rest sharing the width, the [wideColumn] (a name)
 * [WIDE_SHARE] times as much, each wrapping to a second line. A [wideColumn] of 0 makes the first cell that wide share instead of
 * [firstWidth]. In a [TableFrame] that keeps its first column, the first cell stays and the rest scroll with the table's other rows.
 */
@Composable
internal fun TableScope.TableCells(
    cells: ImmutableList<String>,
    header: Boolean,
    modifier: Modifier = Modifier,
    firstWidth: Dp = LAP_NUMBER_WIDTH,
    wideColumn: Int = -1,
) {
    val rest = cells.drop(1)
    @Composable
    fun RowScope.Rest() = rest.forEachIndexed { i, cell ->
        TableCell(cell, header, Modifier.weight(if (i + 1 == wideColumn) WIDE_SHARE.toFloat() else 1f))
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
        val first = cells.firstOrNull()
        val shared = scroll
        if (shared == null) {
            first?.let { TableCell(it, header, if (wideColumn != 0) Modifier.width(firstWidth) else Modifier.weight(WIDE_SHARE.toFloat())) }
            Rest()
        } else {
            first?.let { TableCell(it, header, Modifier.width(firstWidth)) }
            Box(Modifier.weight(1f).edgeFades(shared, EDGE_FADE).horizontalScroll(shared)) {
                Row(Modifier.width(restWidth), horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) { Rest() }
            }
        }
    }
}

/** One cell of a table, wrapping to a second line at most. */
@Composable
private fun TableCell(text: String, header: Boolean, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier,
        style = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyMedium,
        color = if (header) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
    )
}

internal val LAP_NUMBER_WIDTH = 32.dp
internal val ROW_NAME_WIDTH = 88.dp
private val RUN_NAME_WIDTH = 56.dp
private val MIN_CELL_WIDTH = 64.dp
private val CELL_GAP = 8.dp
private val TABLE_ROW_GAP = 6.dp

/** How many shares of the width a table's name column gets, so a lift's or exercise's name fits one line. */
private const val WIDE_SHARE = 3

/** How far a sideways table fades at an edge with more beyond it. */
private val EDGE_FADE = 32.dp
