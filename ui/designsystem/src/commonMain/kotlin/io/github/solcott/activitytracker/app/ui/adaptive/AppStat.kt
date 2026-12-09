package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * One stat, drawn one way everywhere: [value] over [label]. The value is semibold in [valueStyle] (`titleLarge`, the profile's counts) with
 * tabular figures, so a column or row of stats lines its digits up and a changing number doesn't shift; [unit], when the value has one,
 * follows it small and muted on its baseline; the label is small and muted under it. It reads to a screen reader as one item. Lay several
 * out in a row with equal weights, [horizontalAlignment] centring them under one another or starting them at a column's edge. On a coloured
 * panel (a place sign) the value takes the panel's content colour and [labelColor] its muted ink.
 */
@Composable
fun AppStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    valueStyle: TextStyle = MaterialTheme.typography.titleLarge,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val muted = labelColor
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = horizontalAlignment) {
        Row(horizontalArrangement = Arrangement.spacedBy(UNIT_GAP)) {
            Text(
                value,
                Modifier.alignByBaseline(),
                style = valueStyle.merge(TextStyle(fontFeatureSettings = TABULAR_FIGURES)),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            unit?.let {
                Text(
                    it,
                    Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                    maxLines = 1,
                )
            }
        }
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * [AppStat] for a value that styles its own unit (an activity's figures, whose units are set smaller within the value): [value] over
 * [label], the same weight, figures and muted label.
 */
@Composable
fun AppStat(
    value: AnnotatedString,
    label: String,
    modifier: Modifier = Modifier,
    valueStyle: TextStyle = MaterialTheme.typography.titleLarge,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
) {
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = horizontalAlignment) {
        Text(
            value,
            style = valueStyle.merge(TextStyle(fontFeatureSettings = TABULAR_FIGURES)),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** OpenType's tabular figures: every digit as wide as the others. */
private const val TABULAR_FIGURES = "tnum"
private val UNIT_GAP = 2.dp
