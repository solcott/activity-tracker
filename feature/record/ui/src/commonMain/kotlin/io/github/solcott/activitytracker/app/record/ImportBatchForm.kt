package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.calendar.MonthGrid
import io.github.solcott.activitytracker.app.detail.ITEM_GAP
import io.github.solcott.activitytracker.app.ui.ActivityVisibilityForm
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListSectionTitle
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableList
import io.github.solcott.activitytracker.app.ui.adaptive.flushEnd
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.import_batch_visibility_heading

/**
 * Several activities to import, on the calendar (feed/batch-import; DESIGN.md "Month grid", "Decisions lead"): what was read; a banner
 * while duplicates need a look, whose Review shows them; one Before you save strip for the time zones, new devices and who sees them; the
 * month grid, whose two taps narrow the list to a range; the filters with the range's chip; then every activity by month, or under
 * Duplicates a decision for each. Save is in the bar under it, saying what it will do. From [wide] the grid moves into the 400dp side pane.
 */
@Composable
internal fun BatchContent(state: ImportActivityState, batch: ImportBatch, padding: PaddingValues, onPick: () -> Unit, wide: Boolean) {
    val listState = rememberLazyListState()
    val enabled = !state.saving
    val months = remember(batch) { ImportActivityTexts.months(batch) }
    Row(Modifier.fillMaxSize()) {
        ReadableList(listState, Modifier.weight(1f).fillMaxHeight(), padding) { listPadding ->
            LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = listPadding) {
                item(key = "pick") { PickSection(state, onPick, Modifier.padding(vertical = 16.dp)) }
                item(key = "summary") { BatchSummary(state, batch) }
                BatchCalendar.duplicatesBanner(batch)?.let { banner ->
                    item(key = "decisions") { DecisionsBanner(banner, enabled) { state.eventSink(ImportActivityEvent.ReviewDuplicates) } }
                }
                item(key = "beforeSave") { BeforeYouSave(state, batch, enabled, Modifier.padding(top = ITEM_GAP)) }
                if (!wide) item(key = "grid") { BatchGrid(state, batch, enabled, Modifier.padding(top = ITEM_GAP)) }
                item(key = "filters") { BatchFilters(state, batch, enabled) }
                if (batch.filter == BatchFilter.Duplicates) {
                    itemsIndexed(batch.shown, key = { _, row -> row.index }, contentType = { _, _ -> "duplicate" }) { index, row ->
                        DuplicateDecision(row, batch, first = index == 0, enabled, state.eventSink, Modifier.animateItem())
                    }
                } else {
                    months.forEach { month ->
                        item(key = "month-${month.month}", contentType = "month") { AppListSectionTitle(month.heading.string()) }
                        items(month.rows, key = { it.index }, contentType = { "activity" }) { row ->
                            BatchRow(row, batch, enabled, state.eventSink, Modifier.animateItem())
                        }
                    }
                }
                item(key = "end") { Spacer(Modifier.height(16.dp)) }
            }
        }
        if (wide) {
            // Compare opens here in the grid's place (D9); closing it or choosing puts the grid back.
            val compare = state.compare
            if (compare != null) {
                DuplicateComparePane(compare, state.eventSink, padding, Modifier.width(SIDE_PANE))
            } else {
                Column(
                    Modifier.width(SIDE_PANE).fillMaxHeight().verticalScroll(rememberScrollState()).padding(padding).padding(16.dp),
                ) {
                    BatchGrid(state, batch, enabled)
                }
            }
        }
    }
    batch.preview?.let { ItemSheet(it, batch.rows.getOrNull(it.index), enabled, state.eventSink) }
}

/** How many were read, what they came in, and what wasn't read or kept. */
@Composable
private fun BatchSummary(state: ImportActivityState, batch: ImportBatch, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ITEM_GAP)) {
        Text(ImportActivityTexts.found(batch).string(), style = MaterialTheme.typography.titleMedium)
        // One note per export, so a Strava and a Garmin export picked together each say what they bring.
        batch.exports.forEach { export ->
            Text(ImportActivityTexts.exportNote(export).string(), style = MaterialTheme.typography.bodyMedium)
        }
        // The search running or failed; once done, the decisions banner says how many need a look.
        DuplicatesBanner(
            ImportActivityTexts.batchDuplicateBanner(state, batch).takeIf { state.duplicateCheck != DuplicateCheck.Done },
            state.duplicateCheck,
            onRetry = { state.eventSink(ImportActivityEvent.RetryDuplicateCheck) },
        )
        ImportActivityTexts.skipped(batch)?.let {
            Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        ImportActivityTexts.ignored(batch)?.let {
            Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ImportActivityTexts.originalsTooLarge(batch)?.let { Text(it.string(), style = MaterialTheme.typography.bodySmall) }
    }
}

/** All, New or Duplicates, then how many are selected and Select all or Deselect all for the rows shown. */
@Composable
private fun BatchFilters(state: ImportActivityState, batch: ImportBatch, enabled: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ImportActivityTexts.filters.forEach { (filter) ->
                AppFilterChip(
                    selected = batch.filter == filter,
                    onClick = { state.eventSink(ImportActivityEvent.FilterChanged(filter)) },
                    label = { Text(ImportActivityTexts.filter(filter).string()) },
                    enabled = enabled,
                )
            }
        }
        batch.pick.range?.let { range ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppFilterChip(
                    selected = true,
                    onClick = { state.eventSink(ImportActivityEvent.RangeCleared) },
                    label = { Text(MonthGrid.rangeLabel(range).string()) },
                    trailingIcon = { PlatformIcon(AppIcon.Close, MonthGrid.clearRange.string(), size = 18.dp) },
                )
                BatchCalendar.shownCount(batch)?.let {
                    Text(
                        it.string(),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppTextButton(onClick = { state.eventSink(ImportActivityEvent.RangeCleared) }, Modifier.flushEnd()) {
                    Text(MonthGrid.showAll.string())
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(ImportActivityTexts.selected(batch).string(), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            ImportActivityTexts.selectAll(batch)?.let { label ->
                AppTextButton(
                    onClick = { state.eventSink(ImportActivityEvent.AllShownSelected(!batch.allShownSelected)) },
                    Modifier.flushEnd(),
                    enabled = enabled,
                ) {
                    Text(label.string())
                }
            }
        }
        if (ImportActivityTexts.offersBulkActions(batch)) {
            Text(ImportActivityTexts.bulkHeading.string(), style = MaterialTheme.typography.labelLarge)
            // Buttons, not a choice row: the shown duplicates can each be set differently, so none is "selected".
            FlexBox(
                config = {
                    wrap(FlexWrap.Wrap)
                    columnGap(8.dp)
                },
            ) {
                ImportActivityTexts.bulkChoices.forEach { (action) ->
                    AppSecondaryButton(
                        onClick = { state.eventSink(ImportActivityEvent.ShownDuplicatesAction(action)) },
                        enabled = enabled,
                    ) {
                        Text(actionLabel(action))
                    }
                }
            }
        }
    }
}

/**
 * "Morning Ride", then "May 12, 2024 at 7:02 AM · Ride · 42.1 km · 1:32:10 · Edge 840" and its file; the checkbox selects it, the rest
 * opens it. A duplicate says what it repeats and offers what to do with it.
 */
@Composable
private fun BatchRow(
    row: ImportRow,
    batch: ImportBatch,
    enabled: Boolean,
    eventSink: (ImportActivityEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        // No gap after the checkbox: the opening part's highlight inset keeps its text 12dp from the box.
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppCheckbox(row.selected, onCheckedChange = { eventSink(ImportActivityEvent.ItemToggled(row.index)) }, enabled = enabled)
            Column(
                Modifier.weight(1f)
                    .highlight()
                    .clickable(role = Role.Button, enabled = enabled) { eventSink(ImportActivityEvent.ItemOpened(row.index)) }
                    .highlightInset(clickable = enabled),
            ) {
                Text(ImportActivityTexts.rowTitle(row).string(), style = MaterialTheme.typography.bodyLarge)
                Text(
                    ImportActivityTexts.rowDetails(row, LocalUnitSystem.current).string(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(row.fileName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ImportActivityTexts.narrowed(row)?.let { Text(it.string(), style = MaterialTheme.typography.bodySmall) }
            }
        }
        row.duplicate?.let { duplicate ->
            DuplicateWarning(
                duplicate,
                onAction = { eventSink(ImportActivityEvent.DuplicateActionChanged(row.index, it)) },
                enabled = enabled,
                modifier = Modifier.padding(start = 36.dp, bottom = 8.dp),
                // The earlier copy by its dive computer's number where it has one, else its place in the batch.
                inFileNumber = ImportActivityTexts.inFileNumber(batch, row),
            )
        }
    }
}

/** The batch's gear, devices and visibility, and how much the originals keep on the device. */
@Composable
internal fun BatchSettings(state: ImportActivityState, batch: ImportBatch, enabled: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ITEM_GAP)) {
        Text(
            ImportActivityTexts.detailsHint.string(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // One choice for every activity in the batch.
        state.gear?.let {
            GearPicker(it, enabled = enabled)
            GearConflicts(it.conflicts)
        }
        NewDevicesForm(state.newDevices, enabled = enabled)
        ActivityVisibilityForm(state.visibility, enabled = enabled, label = Res.string.import_batch_visibility_heading)
        ImportActivityTexts.originalsSize(batch, LocalUiPlatform.current.isMobile)?.let {
            Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One of the batch's activities opened: its type and title, the only things to change here, then its page as it would publish. */
@Composable
private fun ItemSheet(item: ImportItemPreview, row: ImportRow?, enabled: Boolean, eventSink: (ImportActivityEvent) -> Unit) {
    val close = { eventSink(ImportActivityEvent.ItemClosed) }
    AppBottomSheet(onDismiss = close, sheetState = rememberAppSheetState()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(ImportActivityTexts.itemTitle.string(), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            AppTextButton(onClick = close) { Text(ImportActivityTexts.itemDone.string()) }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(ITEM_GAP),
        ) {
            ActivityTypePicker(item.type, enabled = enabled)
            AppTextField(
                item.title,
                Modifier.fillMaxWidth(),
                label = ImportActivityTexts.itemTitleLabel.string(),
                placeholder = defaultTitleLabel(item.defaultTitle),
                enabled = enabled,
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            item.error?.let { ErrorText(it) }
            val matched = item.matched
            val duplicate = row?.duplicate
            if (row != null && matched != null && duplicate != null) {
                CompareStrip(DuplicateCompareTexts.compareWith(matched), { eventSink(ImportActivityEvent.OpenCompare(row.index)) })
            }
            val preview = item.preview
            when {
                preview != null -> {
                    Text(preview.fileName, style = MaterialTheme.typography.titleSmall)
                    PreviewPage(preview, item.page, medium = false)
                }
                item.error == null -> AppProgressIndicator()
            }
        }
    }
}

/** How a saved batch uploads: phones keep going in the background (data/outbox), desktop and web only while the app is open. */
@Composable internal fun uploadingNote(): String = ImportActivityTexts.uploadingNote(LocalUiPlatform.current.isMobile).string()
