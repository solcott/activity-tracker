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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.chart.PyramidChart
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.string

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
    Column(
        modifier.fillMaxWidth().then(if (onGrade == null) Modifier.clearAndSetSemantics { contentDescription = description } else Modifier),
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp),
    ) {
        chart.bars.forEach { bar ->
            val spoken = bar.spoken.string()
            val tap = bar.grade?.takeIf { onGrade != null }
            Row(
                Modifier.fillMaxWidth()
                    .then(if (tap != null) Modifier.clickable { onGrade?.invoke(tap) } else Modifier)
                    .then(if (onGrade != null) Modifier.semantics(mergeDescendants = true) { contentDescription = spoken } else Modifier)
                    .testTag(TestTags.PYRAMID_BAR),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!compact) {
                    Text(
                        bar.label.string(),
                        Modifier.width(LABEL).padding(end = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (bar.grade != null && bar.grade == selected) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.End,
                    )
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    val alpha = if (selected != null && bar.grade != selected) DIMMED else 1f
                    Box(
                        Modifier.fillMaxWidth(bar.fraction.toFloat().coerceIn(MIN_BAR, 1f))
                            .height(barHeight)
                            .background(colors.primary.copy(alpha = alpha), RoundedCornerShape(3.dp)),
                    )
                }
                if (!compact) {
                    Text(
                        bar.countText.string(),
                        Modifier.width(COUNT).padding(start = 8.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private val LABEL = 64.dp
private val COUNT = 40.dp
private const val MIN_BAR = 0.04f
private const val DIMMED = 0.45f
