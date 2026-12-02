package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.calendar.GridCell
import io.github.solcott.activitytracker.app.calendar.MonthGrid
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import kotlinx.collections.immutable.ImmutableList
import kotlinx.datetime.LocalDate

/**
 * A month grid over a dated list (DESIGN.md "Month grid"), in a card: the month's [title] between previous and next (each null at its end),
 * the weekday initials, then each day with its marks, a dot for an ordinary item and a diamond for one that needs a decision, never by
 * colour alone; a tapped range's ends filled violet and the days between in the secondary container. Every day with an item is a control
 * ([onDayTap]); the legend under it names the marks, the diamond's only when [showsDiamond].
 */
@Composable
fun MonthGridCard(
    title: AppText,
    cells: ImmutableList<GridCell>,
    onDayTap: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    showsDiamond: Boolean = true,
    enabled: Boolean = true,
) {
    AppCard(modifier.widthIn(max = MAX_WIDTH).testTag(MonthGridTags.GRID)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title.string(),
                    Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                )
                AppIconButton(
                    AppIcon.ChevronBack,
                    MonthGrid.previousMonth.string(),
                    onClick = { onPrevious?.invoke() },
                    enabled = onPrevious != null,
                )
                AppIconButton(AppIcon.Chevron, MonthGrid.nextMonth.string(), onClick = { onNext?.invoke() }, enabled = onNext != null)
            }
            Row {
                MonthGrid.weekdays.forEach {
                    Text(
                        it.string(),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            cells.chunked(DAYS_PER_WEEK).forEach { week -> Row { week.forEach { DayCell(it, onDayTap, enabled, Modifier.weight(1f)) } } }
            Legend(showsDiamond)
        }
    }
}

@Composable
private fun DayCell(cell: GridCell, onTap: (LocalDate) -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    val date = cell.date
    val colors = MaterialTheme.colorScheme
    val background =
        when {
            cell.rangeEnd -> colors.primary
            cell.inRange -> colors.secondaryContainer
            else -> Color.Transparent
        }
    val ink = if (cell.rangeEnd) colors.onPrimary else colors.onSurface
    val spoken = MonthGrid.spoken(cell)?.string()
    Box(modifier.aspectRatio(CELL_RATIO).padding(1.dp), contentAlignment = Alignment.Center) {
        if (date == null) return@Box
        Column(
            Modifier.fillMaxWidth()
                .clip(CircleShape)
                .background(background)
                .testTag(MonthGridTags.day(date))
                .then(
                    if (cell.marks != null && enabled) Modifier.clickable(role = Role.Button) { onTap(date) } else Modifier,
                )
                .semantics(mergeDescendants = true) { spoken?.let { contentDescription = it } }
                .padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                cell.label,
                style = MaterialTheme.typography.bodySmall,
                color = ink,
                fontWeight = if (cell.marks != null) FontWeight.SemiBold else FontWeight.Normal,
            )
            Row(
                Modifier.size(width = MARK_ROW, height = MARK),
                horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
            ) {
                val marks = cell.marks
                val markColor = if (cell.rangeEnd) colors.onPrimary else colors.primary
                if (marks?.dot == true) Mark(diamond = false, markColor)
                if (marks?.diamond == true) Mark(diamond = true, if (cell.rangeEnd) colors.onPrimary else colors.onSurface)
            }
        }
    }
}

@Composable
private fun Mark(diamond: Boolean, color: Color) {
    Canvas(Modifier.size(MARK)) { if (diamond) drawDiamond(color) else drawCircle(color, size.minDimension / 2) }
}

private fun DrawScope.drawDiamond(color: Color) {
    val path =
        Path().apply {
            moveTo(size.width / 2, 0f)
            lineTo(size.width, size.height / 2)
            lineTo(size.width / 2, size.height)
            lineTo(0f, size.height / 2)
            close()
        }
    drawPath(path, color)
}

/** The marks named under the grid. */
@Composable
private fun Legend(showsDiamond: Boolean) {
    Row(Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LegendItem(diamond = false, MonthGrid.dotLegend.string(), MaterialTheme.colorScheme.primary)
        if (showsDiamond) LegendItem(diamond = true, MonthGrid.diamondLegend.string(), MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun LegendItem(diamond: Boolean, label: String, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Mark(diamond, color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private const val DAYS_PER_WEEK = 7

/** Cells a little wider than tall, so a month stays short over its list. */
private const val CELL_RATIO = 1.25f

/** The grid keeps a phone's width in a wide window or pane, so its days stay a tap apart and its height stays small. */
private val MAX_WIDTH = 420.dp
private val MARK = 6.dp
private val MARK_ROW = 20.dp
