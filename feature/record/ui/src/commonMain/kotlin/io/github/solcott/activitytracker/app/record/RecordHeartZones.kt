package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppHeartStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HeartGlyph
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.chart.ZoneStrip
import io.github.solcott.activitytracker.app.ui.chart.zoneColor
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.toImmutableList

// Record's heart rate parts of the sheet (record/sensors): the lost strap's notice and time in zones.

/** A lost strap said in ink with the slashed heart, never the error colour: the recording goes on without it. */
@Composable
internal fun HeartLostNotice(text: String) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppHeartStatus(HeartGlyph.Lost, Modifier.clearAndSetSemantics {})
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Time in heart rate zones while a sensor is paired (record/sensors): its heading, then the zone the rate is in now and its time, the dot
 * in the zone's palette colour, over the strip of time so far; without zones, why it's empty and a link to set them.
 */
@Composable
internal fun HeartZones(state: RecordState) {
    val heart = state.heart
    if (!heart.showsZones) return
    val zones = heart.zones
    AppGroup(
        Modifier.testTag(RecordTags.HEART_ZONES),
        title = RecordTexts.zonesHeading.string(),
        top = PageRhythm.GroupGap - SHEET_GAP,
        inset = 0.dp,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (zones != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                zones.currentRow?.let { current -> Box(Modifier.size(12.dp).background(zoneColor(current.tone), CircleShape)) }
                // The one thing the group answers at a glance mid-effort, so it's set larger than the body.
                Text(
                    RecordTexts.zoneLine(zones).string(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            ZoneStrip(zones.rows.map { it.fraction.toFloat() }.toImmutableList())
        } else {
            Text(RecordTexts.zonesMissing.string(), style = MaterialTheme.typography.bodyMedium)
            AppTextButton(onClick = { state.eventSink(RecordEvent.OpenTrainingZones) }) { Text(RecordTexts.setZones.string()) }
        }
    }
}
