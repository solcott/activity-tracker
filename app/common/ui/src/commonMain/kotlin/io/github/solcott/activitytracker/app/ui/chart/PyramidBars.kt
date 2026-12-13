package io.github.solcott.activitytracker.app.ui.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.chart.PyramidChart
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * An athlete's sends as a pyramid (climbing/route-ticks, DESIGN.md "Pyramid chart"): centred bars, hardest on top, in the chart violet
 * alone, each sized by its count with the grade before it and the count after it. With [onGrade] a bar with a grade opens its routes; the
 * still mini-pyramid on the profile's Climbing card passes none and [compact]. Without a tap the whole chart reads as one sentence.
 */
@Composable
fun PyramidBars(
    chart: PyramidChart,
    modifier: Modifier = Modifier,
    selected: String? = null,
    onGrade: ((String) -> Unit)? = null,
    compact: Boolean = false,
) {
    val description = chart.description.string()
    val colors = MaterialTheme.colorScheme
    val barHeight: Dp = if (compact) 8.dp else 20.dp
    // The grade and count columns are as wide as their widest text, bold included, so every bar starts and ends in line at any text size.
    val labels = chart.bars.map { it.label.string() }.toImmutableList()
    val counts = chart.bars.map { it.countText.string() }.toImmutableList()
    val labelWidth = columnWidth(labels, MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
    val countWidth = columnWidth(counts, MaterialTheme.typography.labelMedium)
    Column(
        modifier.fillMaxWidth().then(if (onGrade == null) Modifier.clearAndSetSemantics { contentDescription = description } else Modifier),
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp),
    ) {
        chart.bars.forEachIndexed { index, bar ->
            val spoken = bar.spoken.string()
            val tap = bar.grade?.takeIf { onGrade != null }
            Row(
                Modifier.fillMaxWidth()
                    .then(if (tap != null) Modifier.clickable { onGrade?.invoke(tap) } else Modifier)
                    .then(if (onGrade != null) Modifier.semantics(mergeDescendants = true) { contentDescription = spoken } else Modifier)
                    .testTag(TestTags.PYRAMID_BAR),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!compact) GradeLabel(labels[index], bold = bar.grade != null && bar.grade == selected, Modifier.width(labelWidth))
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    val alpha = if (selected != null && bar.grade != selected) DIMMED else 1f
                    Box(
                        Modifier.fillMaxWidth(bar.fraction.toFloat().coerceIn(MIN_BAR, 1f))
                            .height(barHeight)
                            .background(colors.primary.copy(alpha = alpha), RoundedCornerShape(3.dp)),
                    )
                }
                if (!compact) CountLabel(counts[index], Modifier.width(countWidth))
            }
        }
    }
}

/** A bar's grade, on one line, before the bar; bold while its routes show. */
@Composable
private fun GradeLabel(text: String, bold: Boolean, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(end = GAP),
        maxLines = 1,
        softWrap = false,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        textAlign = TextAlign.End,
    )
}

/** A bar's route count, on one line, after the bar. */
@Composable
private fun CountLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(start = GAP),
        maxLines = 1,
        softWrap = false,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** The width of the widest of [texts] in [style], with the 8dp gap beside the bar. */
@Composable
private fun columnWidth(texts: ImmutableList<String>, style: TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widest = texts.maxOfOrNull { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width } ?: 0
    return with(density) { widest.toDp() } + GAP
}

private val GAP = 8.dp
private const val MIN_BAR = 0.04f
private const val DIMMED = 0.45f
