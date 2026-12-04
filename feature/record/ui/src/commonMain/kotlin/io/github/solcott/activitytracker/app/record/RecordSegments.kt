package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppLinearProgress
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeaderGap
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.toImmutableList

/**
 * The segment the athlete is on (record/live-segments): its name, how far along, a progress bar, the time on it and the gap to their best.
 */
@Composable
internal fun SegmentCard(card: LiveSegmentCard, modifier: Modifier = Modifier) {
    val units = LocalUnitSystem.current
    AppCard(modifier.fillMaxWidth().testTag(RecordTags.SEGMENT_CARD)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    card.name,
                    Modifier.weight(1f).padding(end = 12.dp),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    RecordTexts.segmentProgress(card, units).string(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AppLinearProgress(card.fraction)
            Figures(RecordTexts.segmentFigures(card, units).toImmutableList())
        }
    }
}

/**
 * A segment just finished: what it is, then its time leading with the name beside it, and how it compared, said once to a screen reader.
 */
@Composable
internal fun SegmentDoneCard(row: DoneSegmentRow, modifier: Modifier = Modifier) {
    AppCard(
        modifier.fillMaxWidth().testTag(RecordTags.SEGMENT_DONE).semantics(mergeDescendants = true) {
            liveRegion = LiveRegionMode.Polite
        },
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                RecordTexts.segmentDone.string(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    RecordTexts.segmentTime(row).string(),
                    Modifier.alignByBaseline().padding(end = 12.dp),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    row.name,
                    Modifier.weight(1f).alignByBaseline(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            RecordTexts.versusBest(row)?.let {
                Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Pulled up: the Segments heading over the live card, then a card of this ride's done segments, newest first; nothing without either. */
@Composable
internal fun SegmentsGroup(segments: LiveSegmentsField, modifier: Modifier = Modifier) {
    if (segments.isEmpty) return
    Column(modifier.testTag(RecordTags.SEGMENTS)) {
        AppSectionHeader(RecordTexts.segmentsTitle.string(), gap = AppSectionHeaderGap)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            segments.current?.let { SegmentCard(it) }
            if (segments.done.isNotEmpty()) {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        segments.done.forEachIndexed { index, row ->
                            if (index > 0) AppStripDivider()
                            DoneSegmentLine(row)
                        }
                    }
                }
            }
        }
    }
}

/** A done segment's row: its name over "Done · 18 s faster than your best", the time trailing. */
@Composable
private fun DoneSegmentLine(row: DoneSegmentRow) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(row.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                RecordTexts.doneLine(row).string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(RecordTexts.segmentTime(row).string(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}
