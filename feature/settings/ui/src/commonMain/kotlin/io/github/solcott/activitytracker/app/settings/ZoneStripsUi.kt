package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.chart.zoneColor
import io.github.solcott.activitytracker.data.training.Zone
import kotlinx.collections.immutable.ImmutableList

/**
 * [zones] as one bar, each segment as wide as [ZoneBar.weights] makes it in its zone's palette colour. Only a picture of the rows under it,
 * so screen readers skip it.
 */
@Composable
internal fun ZoneBarUi(zones: ImmutableList<Zone>, modifier: Modifier = Modifier) {
    if (zones.isEmpty()) return
    val weights = ZoneBar.weights(zones)
    Row(
        modifier.fillMaxWidth().height(ZONE_BAR_HEIGHT).clip(RoundedCornerShape(4.dp)).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        weights.forEachIndexed { index, weight ->
            Box(Modifier.weight(weight.toFloat()).height(ZONE_BAR_HEIGHT).background(zoneColor(index, weights.size)))
        }
    }
}

private val ZONE_BAR_HEIGHT = 8.dp
