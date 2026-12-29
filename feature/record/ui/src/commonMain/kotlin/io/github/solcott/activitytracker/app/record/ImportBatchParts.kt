package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.calendar.MonthGrid
import io.github.solcott.activitytracker.app.detail.ITEM_GAP
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MonthGridUi
import io.github.solcott.activitytracker.app.ui.PublishBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.toImmutableMap

/** The month grid over the batch, its range tapped in two days. */
@Composable
internal fun BatchGrid(state: ImportActivityState, batch: ImportBatch, enabled: Boolean, modifier: Modifier = Modifier) {
    val month = BatchCalendar.month(batch) ?: return
    val previous = BatchCalendar.step(batch, forward = false)
    val next = BatchCalendar.step(batch, forward = true)
    MonthGridUi(
        title = MonthGrid.title(month),
        cells = remember(batch) { BatchCalendar.cells(batch) },
        onDayTap = { state.eventSink(ImportActivityEvent.DayTapped(it)) },
        modifier = modifier,
        onPrevious = previous?.let { { state.eventSink(ImportActivityEvent.MonthShown(it)) } },
        onNext = next?.let { { state.eventSink(ImportActivityEvent.MonthShown(it)) } },
        showsDiamond = batch.duplicateCount > 0,
        enabled = enabled,
    )
}

/** "3 duplicates need a look", with Review, which shows them. */
@Composable
internal fun DecisionsBanner(text: AppText, enabled: Boolean, onReview: () -> Unit) {
    AppBanner(
        AppBannerTone.Info,
        Modifier.padding(top = ITEM_GAP),
        action = { AppTextButton(onClick = onReview, enabled = enabled) { Text(BatchCalendar.review.string()) } },
    ) {
        Text(text.string())
    }
}

/**
 * One duplicate as a decision (DESIGN.md "Decisions lead"): this import beside what it repeats, why it's a duplicate, and Ignore, Import
 * anyway or Combine with the current choice shown, in a row that stacks at the largest text sizes, where three don't fit. A hairline splits
 * it from the one before, unless it's the [first].
 */
@Composable
internal fun DuplicateDecision(
    row: ImportRow,
    batch: ImportBatch,
    first: Boolean,
    enabled: Boolean,
    eventSink: (ImportActivityEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val duplicate = row.duplicate ?: return
    val units = LocalUnitSystem.current
    AppGroupRow(first, modifier.testTag(ImportBatchTags.decision(row.index)), inset = 0.dp) {
        Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(BatchCalendar.reason(duplicate).string(), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                CompareLink({ eventSink(ImportActivityEvent.OpenCompare(row.index)) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        ImportActivityTexts.compareThis.string(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(ImportActivityTexts.rowTitle(row).string(), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        ImportActivityTexts.rowDetails(row, units).string(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        BatchCalendar.repeats(duplicate).string(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        ImportActivityTexts.duplicateWarning(duplicate, ImportActivityTexts.inFileNumber(batch, row)).string(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            DuplicateActionChoice(duplicate, { eventSink(ImportActivityEvent.DuplicateActionChanged(row.index, it)) }, enabled = enabled)
        }
    }
}

/**
 * Before you save, one strip for what applies to the whole batch: each file's time zone, the gear and new devices, who sees them and how
 * much the originals keep on the device.
 */
@Composable
internal fun BeforeYouSave(state: ImportActivityState, batch: ImportBatch, enabled: Boolean, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    AppGroup(modifier, top = 0.dp, inset = 0.dp) {
        AppSummaryStrip(
            ImportActivityTexts.beforeSaveTitle.string(),
            ImportActivityTexts.beforeSaveSummary(state, batch).string(),
            isOpen = open,
            onToggle = { open = !open },
            rowModifier = Modifier.testTag(ImportBatchTags.BEFORE_SAVE),
        ) {
            batch.clocks.forEach { file ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (batch.clocks.size > 1) Text(file.fileName, style = MaterialTheme.typography.labelLarge)
                    TimeZoneNotice(
                        file.clock,
                        { state.eventSink(ImportActivityEvent.FileZoneChanged(file.key, it)) },
                        enabled = enabled,
                        fileName = file.fileName,
                    )
                }
            }
            BatchSettings(state, batch, enabled)
        }
    }
}

/**
 * The bar under the batch, the shared publish bar (DESIGN.md "Save bar"): "13 to save" over "11 new · 2 combined · 1 ignored", and "Save
 * 13". A save that stopped short, or anything else saving refused, shows on the bar's surface over it, by Save where the athlete is looking
 * (feed/batch-import).
 */
@Composable
internal fun BatchSaveBar(state: ImportActivityState, batch: ImportBatch) {
    val labels = batch.rows.map { it.defaultTitle }.distinct().associateWith { defaultTitleLabel(it) }
    val defaultTitles = remember(batch.rows, labels) { ImportActivityTexts.defaultTitles(batch) { labels.getValue(it) }.toImmutableMap() }
    Column(Modifier.fillMaxWidth().testTag(ImportBatchTags.SAVE_BAR)) {
        ImportActivityTexts.saveFailure(state, batch)?.let {
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    it.string(),
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        PublishBar(state, onPublish = { state.eventSink(ImportActivityEvent.SaveBatch(defaultTitles)) })
    }
}

internal val SIDE_PANE = 400.dp
