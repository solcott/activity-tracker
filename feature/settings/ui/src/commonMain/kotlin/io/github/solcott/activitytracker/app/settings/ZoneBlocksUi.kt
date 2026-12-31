package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solcott.activitytracker.app.ui.chart.zoneColor
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme
import io.github.solcott.activitytracker.data.training.PaceUnit
import io.github.solcott.activitytracker.data.training.Zone
import io.github.solcott.activitytracker.data.training.ZoneKind
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList

/**
 * A closed set of zones as a band of colour blocks, one per zone, each with its number and whole range (DESIGN.md "Zone blocks"). Which
 * zones show, each block's words, the rows and the ink are shared code's ([ZoneSummary.bandKind], [ZoneTexts.bandRange], [ZoneBand]). A
 * screen reader hears the kind of zone it shows; the open set reads the zones one by one.
 */
@Composable
internal fun ZoneBlocks(zones: ImmutableList<Zone>, kind: ZoneKind, paceUnit: PaceUnit, modifier: Modifier = Modifier) {
    val number = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold).tabular()
    val range = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold).tabular()
    val smallRange = range.copy(fontSize = 13.sp)
    val ranges = zones.map { ZoneTexts.bandRange(it, kind, paceUnit).string() }
    val measurer = rememberTextMeasurer()
    fun widest(style: TextStyle): Int =
        maxOf(
            ranges.maxOfOrNull { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width } ?: 0,
            zones.maxOfOrNull { measurer.measure(it.label, number, maxLines = 1, softWrap = false).size.width } ?: 0,
        )
    // The measurer is a new one when the density, text size or font does.
    val widest = remember(measurer, ranges, zones, number, range) { widest(range) }
    val widestSmall = remember(measurer, ranges, zones, number, smallRange) { widest(smallRange) }
    val name = ZoneTexts.heading(kind).string()
    val dark = LocalDarkTheme.current
    SubcomposeLayout(modifier.clearAndSetSemantics { contentDescription = name }) { constraints ->
        val count = zones.size
        val width = constraints.maxWidth
        val gap = ZoneBand.GAP.dp.roundToPx()
        fun rows(textWidth: Int) = ZoneBand.rowCount(count, width.toDp().value.toDouble(), ceil(textWidth.toDp().value).toDouble())
        // Five zones keep one row on a phone by setting their ranges a step smaller, before they wrap.
        val small = count == FIVE && rows(widest) > 1 && rows(widestSmall) == 1
        val rows = if (small) 1 else rows(widest)
        val rangeStyle = if (small) smallRange else range
        val blocks =
            subcompose(Unit) {
                zones.forEachIndexed { index, zone ->
                    val ink = if (ZoneBand.takesLightInk(ZoneBar.tone(index, zones.size), dark)) Color.White else ZONE_INK
                    Column(
                        Modifier.background(zoneColor(index, zones.size)).padding(ZoneBand.INSET.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(zone.label, style = number, color = ink, maxLines = 1, softWrap = false)
                        Text(ranges[index], style = rangeStyle, color = ink, maxLines = 1, softWrap = false)
                    }
                }
            }
        val sizes = List(rows) { ZoneBand.rowSize(count, rows, it) }
        val height = maxOf(ZoneBand.HEIGHT.dp.roundToPx(), blocks.maxOfOrNull { it.minIntrinsicHeight(width / sizes.first()) } ?: 0)
        var next = 0
        val placed = sizes.map { size ->
            val each = (width - (size - 1) * gap).toFloat() / size
            List(size) { column ->
                // Rounded from the row's start, so the blocks fill the width with no pixel left over.
                val start = (column * (each + gap)).roundToInt()
                val end = (column * (each + gap) + each).roundToInt()
                start to blocks[next++].measure(Constraints.fixed(end - start, height))
            }
        }
        layout(width, rows * height + (rows - 1).coerceAtLeast(0) * gap) {
            placed.forEachIndexed { row, blocksInRow -> blocksInRow.forEach { (x, block) -> block.placeRelative(x, row * (height + gap)) } }
        }
    }
}

private fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** The text on a zone's colour in both themes, but for light's purple (DESIGN.md "Zone blocks"). */
internal val ZONE_INK = Color(0xFF1C1C1C)

private const val FIVE = 5
