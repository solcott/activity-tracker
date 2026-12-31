package io.github.solcott.activitytracker.app.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.calendar.MonthGrid
import io.github.solcott.activitytracker.app.ui.ActivityListCard
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.MonthGridUi
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemBand
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.flushEnd
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.import_batch_empty
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/** One batch import's activities (feed/import-cards), newest started first, under a heading for each month. */
@CircuitInject(ImportBatchScreen::class, SessionScope::class)
@Composable
fun ImportBatchUi(state: ImportBatchState, modifier: Modifier = Modifier) {
    val zone = LocalTimeZone.current
    val shown = state.shown
    val months = remember(shown, zone) { ImportBatchTexts.months(shown, zone) }
    WithWindowWidth(modifier) { width ->
        // From Expanded the grid stands in the side pane beside the list (DESIGN.md "Month grid", "Wide windows").
        val wide = width == WindowWidth.Expanded
        ListScreen(
            title = ImportBatchTexts.title(state).string(),
            onBack = { state.eventSink(ImportBatchEvent.Back) },
            canLoadMore = state.activities.canLoadMore,
            onLoadMore = { state.eventSink(ImportBatchEvent.LoadMore) },
            sidePane = if (wide) ({ BatchGrid(state) }) else null,
        ) {
            errorItem(state.error)
            pagedRefreshStatus(state.activities, UiError.Kind.LoadImportBatch) { state.eventSink(ImportBatchEvent.Retry) }
            // The same month grid as while importing, read-only: a range narrows the list, its chip or Show all clears it.
            if (!wide && ImportBatchTexts.gridMonth(state) != null) {
                item(key = "grid") { BatchGrid(state, Modifier.padding(bottom = 12.dp)) }
            }
            state.pick.range?.let { range ->
                item(key = "range") {
                    Row(
                        Modifier.padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppFilterChip(
                            selected = true,
                            onClick = { state.eventSink(ImportBatchEvent.RangeCleared) },
                            label = { Text(MonthGrid.rangeLabel(range).string()) },
                            trailingIcon = { PlatformIcon(AppIcon.Close, MonthGrid.clearRange.string(), size = 18.dp) },
                        )
                        ImportBatchTexts.shownCount(state)?.let {
                            Text(
                                it.string(),
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AppTextButton(onClick = { state.eventSink(ImportBatchEvent.RangeCleared) }, Modifier.flushEnd()) {
                            Text(MonthGrid.showAll.string())
                        }
                    }
                }
            }
            // A month is headed as the feed's days are: a band splits it from the one before.
            months.forEachIndexed { index, month ->
                item(key = month.key, contentType = "month") {
                    Column {
                        if (index > 0) AppItemBand()
                        AppGroupHeader(
                            month.heading.string(),
                            top = if (index > 0) 16.dp else PageRhythm.GroupGap,
                            inset = 0.dp,
                            gap = 0.dp,
                        )
                    }
                }
                itemsIndexed(month.activities, key = { _, item -> item.uri.value }, contentType = { _, _ -> "activity" }) { i, activity ->
                    ActivityListCard(
                        activity,
                        state.viewerDid,
                        authorClickable = false,
                        state.revealed,
                        onEvent = { state.eventSink(ImportBatchEvent.Activity(it)) },
                        divider = i > 0,
                        // An import batch's cards offer no Like (ui/card-pages).
                        likeable = false,
                    )
                }
            }
            pagedFooter(state.activities, UiError.Kind.LoadImportBatch, onRetry = { state.eventSink(ImportBatchEvent.Retry) }) {
                EmptyListText(stringResource(Res.string.import_batch_empty))
            }
        }
    }
}

/** The batch's month grid, read-only: a dot on each day with a loaded activity, two taps narrowing the list. */
@Composable
private fun BatchGrid(state: ImportBatchState, modifier: Modifier = Modifier) {
    val month = ImportBatchTexts.gridMonth(state) ?: return
    MonthGridUi(
        title = MonthGrid.title(month),
        cells = ImportBatchTexts.cells(state),
        onDayTap = { state.eventSink(ImportBatchEvent.DayTapped(it)) },
        modifier = modifier,
        onPrevious = ImportBatchTexts.step(state, forward = false)?.let { { state.eventSink(ImportBatchEvent.MonthShown(it)) } },
        onNext = ImportBatchTexts.step(state, forward = true)?.let { { state.eventSink(ImportBatchEvent.MonthShown(it)) } },
        showsDiamond = false,
    )
}
