package io.github.solcott.activitytracker.app.feedfilter

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.slack.circuit.subcircuit.SubCircuitInject
import io.github.solcott.activitytracker.app.sport.SportTypeSearch
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.QuickTypeChips
import io.github.solcott.activitytracker.app.ui.activityTypeMatcher
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppDatePickerDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChipChevron
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTriStateCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.DateBounds
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.WebHeaderExtra
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.pickedDate
import io.github.solcott.activitytracker.app.ui.rememberExpandedSports
import io.github.solcott.activitytracker.app.ui.rememberOpenCategories
import io.github.solcott.activitytracker.app.ui.sportCategoryLabel
import io.github.solcott.activitytracker.app.ui.sportTypeList
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.toPickerMillis
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.feed_filter_all_types
import io.github.solcott.activitytracker.composeApp.resources.feed_filter_apply
import io.github.solcott.activitytracker.composeApp.resources.feed_filter_clear
import io.github.solcott.activitytracker.composeApp.resources.feed_filter_custom
import io.github.solcott.activitytracker.composeApp.resources.feed_filter_more_types
import io.github.solcott.activitytracker.composeApp.resources.feed_filter_types_title
import io.github.solcott.activitytracker.composeApp.resources.sport_picker_no_matches
import io.github.solcott.activitytracker.composeApp.resources.sport_picker_quick
import io.github.solcott.activitytracker.composeApp.resources.sport_picker_search
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.sport.SportCategory
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * One row, scrolling sideways when it doesn't fit: a chip each for types and dates, and clear while either narrows the list. It insets
 * itself by the screen margin inside the scroll, so chips scroll to the edge rather than clipping short of it.
 */
@SubCircuitInject(FeedFilterScreen::class, SessionScope::class)
@Composable
fun FeedFilterUi(state: FeedFilterState, modifier: Modifier = Modifier) {
    val filter = state.filter
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppFilterChip(
            selected = filter.narrowsTypes,
            onClick = { state.eventSink(FeedFilterEvent.OpenTypes) },
            label = { Text(typesLabel(filter)) },
            trailingIcon = { AppMenuChipChevron() },
        )
        DateChip(filter.range, state.eventSink)
        if (filter.isNarrowed) {
            AppTextButton(onClick = { state.eventSink(FeedFilterEvent.Clear) }) { Text(stringResource(Res.string.feed_filter_clear)) }
        }
    }
    // Once the sky has scrolled away, the web header shows the same filters as one button (ui/web-shell).
    WebHeaderExtra { FeedFilterButton(state) }
    state.typePicker?.let { TypePickerSheet(it, state.eventSink) }
    state.customRange?.let { CustomRangeDialog(it, state.eventSink) }
}

@Composable private fun typesLabel(filter: FeedFilter): String = FeedFilterTexts.types(filter).string()

@Composable private fun rangeLabel(range: DateRange?): String = FeedFilterTexts.range(range).string()

@Composable
private fun DateChip(range: DateRange?, eventSink: (FeedFilterEvent) -> Unit) {
    val choices = FeedFilterTexts.rangeChoices()
    val chosen = FeedFilterTexts.chosenRange(range)
    val items =
        choices.mapIndexed { index, choice ->
            AppMenuItem(rangeLabel(choice.range), checked = index == chosen) { eventSink(FeedFilterEvent.SetRange(choice.range)) }
        } +
            AppMenuItem(stringResource(Res.string.feed_filter_custom), checked = chosen == choices.size) {
                eventSink(FeedFilterEvent.OpenCustomRange)
            }
    AppMenuChip(rangeLabel(range), selected = range != null, items = items.toImmutableList())
}

/** The first pick is the range's first day, the second its last; neither can be in the future, and the last can't precede the first. */
@Composable
private fun CustomRangeDialog(range: CustomRangeState, eventSink: (FeedFilterEvent) -> Unit) {
    val clock = LocalClock.current
    val today = remember { clock.now().toEpochMilliseconds() }
    val start = range.start
    val bounds = remember(start, today) { DateBounds(minDateMillis = start?.toPickerMillis(), maxDateMillis = today) }
    // Keyed so the second pick opens a fresh dialog rather than reusing the first's selection.
    key(start) {
        AppDatePickerDialog(
            initialSelectedDateMillis = start?.toPickerMillis(),
            selectableDates = bounds,
            onConfirm = { millis ->
                if (millis == null) eventSink(FeedFilterEvent.DismissCustomRange)
                else eventSink(FeedFilterEvent.PickRangeDate(pickedDate(millis)))
            },
            onDismiss = { eventSink(FeedFilterEvent.DismissCustomRange) },
        )
    }
}

@Composable
private fun TypePickerSheet(picker: TypePickerState, eventSink: (FeedFilterEvent) -> Unit) {
    val sheetState = rememberAppSheetState()
    AppBottomSheet(onDismiss = { eventSink(FeedFilterEvent.DismissTypes) }, sheetState = sheetState) {
        AppSheetHeader(
            title = stringResource(Res.string.feed_filter_types_title),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = { eventSink(FeedFilterEvent.DismissTypes) },
            confirmLabel = stringResource(Res.string.feed_filter_apply),
            onConfirm = { eventSink(FeedFilterEvent.ApplyTypes) },
        )
        // Search is UI-only, so the query resets each time the sheet opens.
        val query = rememberTextFieldState()
        val needle = query.text.trim().toString()
        val searching = SportTypeSearch.searching(needle)
        val matches = activityTypeMatcher(needle)
        val groups = picker.groups(matches)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(
                query,
                placeholder = stringResource(Res.string.sport_picker_search),
                leadingIcon = { PlatformIcon(AppIcon.Search, null) },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!searching) {
                Text(stringResource(Res.string.sport_picker_quick), style = MaterialTheme.typography.labelLarge)
                QuickTypeChips(
                    picker.quickTypes,
                    isSelected = { picker.selectionOf(it) == Selection.All },
                    onClick = { eventSink(FeedFilterEvent.ToggleType(it)) },
                )
            }
            if (groups.isEmpty()) Text(stringResource(Res.string.sport_picker_no_matches), style = MaterialTheme.typography.bodyMedium)
        }
        var expanded by rememberExpandedSports()
        // Folded to a row per category, but open where a pick is, so the sheet opens short and no pick hides.
        var openCategories by rememberOpenCategories(picker::startsOpen)
        // Full height, so the sheet doesn't jump as the search narrows the list.
        LazyColumn(Modifier.fillMaxSize()) {
            if (!searching) {
                item(key = "allTypes") {
                    Text(
                        stringResource(Res.string.feed_filter_all_types),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                    )
                }
            }
            sportTypeList(
                groups,
                expanded = expanded,
                onToggleExpanded = { sport -> expanded = if (sport in expanded) expanded - sport else expanded + sport },
                onClick = { eventSink(FeedFilterEvent.ToggleType(it)) },
                // A search shows every match, so none hides behind a fold.
                expandAll = searching,
                openCategories = openCategories,
                onToggleCategoryOpen = { category ->
                    openCategories = if (category in openCategories) openCategories - category else openCategories + category
                },
                categoryTrailing = { category ->
                    // While searching, a category would select types the search hides, so its row is plain.
                    if (!searching) CategoryMark(picker, category, eventSink)
                },
            ) { type ->
                // A sport with only some of its sub-sports selected shows the mixed mark, as a category does. Sized as the category's
                // clickable mark is, so the marks line up in one column.
                AppTriStateCheckbox(
                    picker.selectionOf(type).toggleable(),
                    onClick = null,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                )
            }
        }
    }
}

/** A category's own mark, which selects or clears it whole, after how many of its types are picked when only some are. */
@Composable
private fun CategoryMark(picker: TypePickerState, category: SportCategory, eventSink: (FeedFilterEvent) -> Unit) {
    val selection = picker.categories.firstOrNull { it.category == category } ?: return
    val label = sportCategoryLabel(category)
    Row(verticalAlignment = Alignment.CenterVertically) {
        FeedFilterTexts.categoryPicked(selection)?.let {
            Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AppTriStateCheckbox(
            selection.selection.toggleable(),
            onClick = { eventSink(FeedFilterEvent.ToggleCategory(category)) },
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

private fun Selection.toggleable(): ToggleableState =
    when (this) {
        Selection.All -> ToggleableState.On
        Selection.Partial -> ToggleableState.Indeterminate
        Selection.None -> ToggleableState.Off
    }

/** The header button's test tag. */
internal const val FEED_FILTER_BUTTON_TAG = "feedFilterButton"

/**
 * The feed's filters as one button (ui/web-shell), which the web header shows after the title once the sky with its chips has scrolled
 * away: "All types · Any time", opening the same choices: every type, the quick types, More types for the picker, then the date choices.
 */
@Composable
internal fun FeedFilterButton(state: FeedFilterState, modifier: Modifier = Modifier) {
    val filter = state.filter
    val eventSink = state.eventSink
    val single = filter.types.singleOrNull()
    val types =
        listOf(
            AppMenuItem(typesLabel(FeedFilter.Default), checked = filter.types.isEmpty()) { eventSink(FeedFilterEvent.PickType(null)) },
        ) +
            state.quickTypes.map { type ->
                AppMenuItem(LabelText.activityType(type).string(), checked = type == single) { eventSink(FeedFilterEvent.PickType(type)) }
            } +
            AppMenuItem(stringResource(Res.string.feed_filter_more_types), checked = filter.types.size > 1) {
                eventSink(FeedFilterEvent.OpenTypes)
            }
    val choices = FeedFilterTexts.rangeChoices()
    val chosen = FeedFilterTexts.chosenRange(filter.range)
    val dates =
        choices.mapIndexed { index, choice ->
            AppMenuItem(rangeLabel(choice.range), checked = index == chosen) { eventSink(FeedFilterEvent.SetRange(choice.range)) }
        } +
            AppMenuItem(stringResource(Res.string.feed_filter_custom), checked = chosen == choices.size) {
                eventSink(FeedFilterEvent.OpenCustomRange)
            }
    AppMenuChip(
        FeedFilterTexts.summary(filter).string(),
        selected = filter.isNarrowed,
        items = (types + dates).toImmutableList(),
        modifier = modifier.testTag(FEED_FILTER_BUTTON_TAG),
    )
}
