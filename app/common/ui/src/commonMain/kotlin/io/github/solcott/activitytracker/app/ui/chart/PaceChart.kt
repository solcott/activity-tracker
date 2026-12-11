package io.github.solcott.activitytracker.app.ui.chart

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.chart.LineChart

/**
 * A goal's running total against even pace (DESIGN.md "Pace chart"): [chart]'s line filled beneath, its dashed pace line in ink and its
 * Today rule, read as its one sentence. A card's small chart isn't [interactive]; a goal's page scrubs its days.
 */
@Composable
fun PaceChart(chart: LineChart, modifier: Modifier = Modifier, height: Dp = 120.dp, interactive: Boolean = false) {
    LineChartUi(chart, modifier, height = height, interactive = interactive)
}
