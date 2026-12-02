package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.calendar.MonthGrid
import io.github.solcott.activitytracker.app.detail.ITEM_GAP
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MonthGridCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppSegmentedControl
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableMap

/** The month grid over the batch, its range tapped in two days. */
@Composable
internal fun BatchGrid(state: ImportActivityState, batch: ImportBatch, enabled: Boolean, modifier: Modifier = Modifier) {
    val month = BatchCalendar.month(batch) ?: return
    val previous = BatchCalendar.step(batch, forward = false)
    val next = BatchCalendar.step(batch, forward = true)
    MonthGridCard(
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
    Row(
        Modifier.fillMaxWidth()
            .padding(top = ITEM_GAP)
            .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.medium)
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text.string(),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        AppTextButton(onClick = onReview, enabled = enabled) { Text(BatchCalendar.review.string()) }
    }
}

/**
 * One duplicate as a decision (DESIGN.md "Decisions lead"): this import beside what it repeats, why it's a duplicate, and Ignore, Import
 * anyway or Combine with the current choice shown, as a segmented control, or a menu at the largest text sizes, where three segments don't
 * fit.
 */
@Composable
internal fun DecisionCard(
    row: ImportRow,
    batch: ImportBatch,
    enabled: Boolean,
    eventSink: (ImportActivityEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val duplicate = row.duplicate ?: return
    val units = LocalUnitSystem.current
    AppCard(modifier.fillMaxWidth().testTag(ImportBatchTags.decision(row.index))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(BatchCalendar.reason(duplicate).string(), style = MaterialTheme.typography.titleSmall)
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
            val choices = ImportActivityTexts.duplicateChoices(duplicate)
            val labels = choices.map { actionLabel(it.action) }.toImmutableList()
            val chosen = choices.indexOfFirst { it.action == duplicate.action }.coerceAtLeast(0)
            val pick: (Int) -> Unit = { eventSink(ImportActivityEvent.DuplicateActionChanged(row.index, choices[it].action)) }
            if (LocalDensity.current.fontScale >= LARGE_TEXT) {
                AppMenuChip(
                    labels[chosen],
                    selected = true,
                    items = labels.mapIndexed { i, label -> AppMenuItem(label, checked = i == chosen) { pick(i) } }.toImmutableList(),
                )
            } else {
                AppSegmentedControl(labels, chosen, pick, enabled = enabled)
            }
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
    AppStripCard(modifier) {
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

/** The bar under the batch: what saving will do, "13 to save · 11 new · 2 combined · 1 ignored", and Save. */
@Composable
internal fun BatchSaveBar(state: ImportActivityState, batch: ImportBatch) {
    val labels = batch.rows.map { it.defaultTitle }.distinct().associateWith { defaultTitleLabel(it) }
    val defaultTitles = remember(batch.rows, labels) { ImportActivityTexts.defaultTitles(batch) { labels.getValue(it) }.toImmutableMap() }
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .navigationBarsPadding()
            .testTag(ImportBatchTags.SAVE_BAR),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.fillMaxWidth().readableWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(BatchCalendar.saveSummary(batch).string(), style = MaterialTheme.typography.bodyMedium)
                // A save that stopped short, and anything else saving refused, by Save where the athlete is looking (feed/batch-import).
                ImportActivityTexts.saveFailure(state, batch)?.let {
                    Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
            AppButton(onClick = { state.eventSink(ImportActivityEvent.SaveBatch(defaultTitles)) }, enabled = state.canSaveBatch) {
                Text(ImportActivityTexts.saveBatch(state, batch).string())
            }
        }
    }
}

internal val SIDE_PANE = 400.dp
internal const val LARGE_TEXT = 1.3f
