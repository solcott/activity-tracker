package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * The soft grey ground a full chart is drawn on, axis labels included, so its plot stands apart from the page (DESIGN.md "Charts"): a
 * tile's grey, with the chart's title and figures on the page above it. A sparkline, a zone bar, a table, a chart in a tile and one on the
 * activity page's violet header take none.
 */
@Composable
fun AppChartPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().clip(PanelShape).background(AppTileDefaults.color).padding(12.dp)) { content() }
}

private val PanelShape = RoundedCornerShape(8.dp)
