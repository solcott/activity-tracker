package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.VisibilityBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.ImmutableList

/**
 * The activity's headline figures: each value large with its unit smaller, under its label, which wraps rather than being cut off. Two to a
 * row in a narrow column, three where they have room; three or fewer in one row, larger while every value fits its column on one line, else
 * at the usual size, so a unit never wraps under a line sized for the larger figures.
 */
@Composable
fun HeroRow(figures: ImmutableList<Figure>, modifier: Modifier = Modifier) {
    if (figures.isEmpty()) return
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Three figures or fewer fit one row, set larger: a short page reads as a short post (feed/activity-page-layout).
        val columns = FigureTexts.heroColumns(figures.size, narrow = maxWidth < FigureTexts.HERO_THREE_COLUMNS_WIDTH.dp)
        val style = heroFigureStyle(figures, (maxWidth - ROW_GAP * (columns - 1)) / columns)
        Column(verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
            figures.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(ROW_GAP)) {
                    row.forEach { FigureBlock(it, style, Modifier.weight(1f)) }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * The size hero figures take in columns [column] wide: three or fewer set larger while every value fits its column on one line, else the
 * usual size, so a unit never wraps under a line sized for the larger figures. The activity header's grid asks it too.
 */
@Composable
fun heroFigureStyle(figures: ImmutableList<Figure>, column: Dp): TextStyle {
    val large = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()
    val width = with(LocalDensity.current) { column.roundToPx() }
    val values = figures.map { valueText(it.value, large) }
    val fits = figures.size <= FEW_FIGURES && values.all { measurer.measure(it, large, softWrap = false, maxLines = 1).size.width <= width }
    return if (fits) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall
}

/** A value over its label ([AppStat], DESIGN.md "Stat Block"), the value in [style] with its unit smaller. */
@Composable
fun FigureBlock(figure: Figure, style: TextStyle, modifier: Modifier = Modifier) {
    AppStat(valueText(figure.value, style), figureLabel(figure), modifier, valueStyle = style)
}

/** A figure's value alone, in [style] and semibold, its unit smaller. */
@Composable
internal fun FigureValueText(figure: Figure, style: TextStyle, modifier: Modifier = Modifier) {
    Text(valueText(figure.value, style), modifier, style = style, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun valueText(value: FigureValue, style: TextStyle) =
    withSmallUnits(figureText(value), SpanStyle(fontSize = style.fontSize * UNIT_SCALE, fontWeight = FontWeight.Normal))

/**
 * A label and its value on one line: the label takes the free width and wraps, the value sits at the end in full. A figure with a [mark] (a
 * category narrower than the activity, on the owner's page) shows its visibility after the label.
 */
@Composable
internal fun FigureRow(figure: Figure, modifier: Modifier = Modifier) {
    LabelValueRow(figureLabel(figure), figureText(figure.value), modifier, figure.mark, FigureTexts.meaning(figure)?.string())
}

@Composable
fun LabelValueRow(label: String, value: String, modifier: Modifier = Modifier, mark: String? = null, meaning: String? = null) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium)
                mark?.let { VisibilityBadge(it) }
            }
            meaning?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        // Measured before the label, so it keeps its width; capped so a long one (a sensor's name) wraps rather than crowd the label out.
        Text(
            value,
            Modifier.widthIn(max = VALUE_MAX_WIDTH),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
        )
    }
}

/** A card's title, marked with its category's visibility on the owner's page when it's narrower than the activity. */
@Composable
fun CardTitle(title: String, mark: String?, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium)
        mark?.let { VisibilityBadge(it) }
    }
}

private const val FEW_FIGURES = 3
internal val ROW_GAP = 12.dp
private val VALUE_MAX_WIDTH = 220.dp
private const val UNIT_SCALE = 0.6f
