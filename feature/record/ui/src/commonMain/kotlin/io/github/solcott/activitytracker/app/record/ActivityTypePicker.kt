package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.sport.SportTypeGroups
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.QuickTypeChips
import io.github.solcott.activitytracker.app.ui.TapField
import io.github.solcott.activitytracker.app.ui.activityTypeLabel
import io.github.solcott.activitytracker.app.ui.activityTypeMatcher
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChipIconSize
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChipChevron
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.rememberExpandedSports
import io.github.solcott.activitytracker.app.ui.rememberOpenCategories
import io.github.solcott.activitytracker.app.ui.sportTypeList
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.sport_picker_all_types
import io.github.solcott.activitytracker.composeApp.resources.sport_picker_label
import io.github.solcott.activitytracker.composeApp.resources.sport_picker_no_matches
import io.github.solcott.activitytracker.composeApp.resources.sport_picker_quick
import io.github.solcott.activitytracker.composeApp.resources.sport_picker_search
import io.github.solcott.activitytracker.data.sport.SportCatalog
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * The form's activity type: a field showing the chosen type, which opens a searchable sheet of every type, and chips for the chosen sport's
 * sub-sports. A pick goes to the field's sink. [outdoorOnly] leaves out types that can't use GPS, for recording.
 */
@Composable
fun ActivityTypePicker(field: ActivityTypeField, modifier: Modifier = Modifier, enabled: Boolean = true, outdoorOnly: Boolean = false) {
    val selected = field.selected
    val onSelect: (ActivityType) -> Unit = { field.eventSink(ActivityTypeEvent.Select(it)) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TapField(
            activityTypeLabel(selected),
            stringResource(Res.string.sport_picker_label),
            onClick = { sheetOpen = true },
            enabled = enabled,
            role = Role.DropdownList,
            leadingIcon = { ActivityTypeIcon(selected) },
            lineLimits = TextFieldLineLimits.Default,
        )
        SubSportChips(selected, onSelect, enabled, outdoorOnly)
    }
    if (sheetOpen) {
        ActivityTypeSheet(field, outdoorOnly, onSelect = onSelect, onDismiss = { sheetOpen = false })
    }
}

/**
 * Record's Ready step: the athlete's few recent outdoor sports as chips ([ActivityTypeField.recentChoices]), then a [more] chip opening the
 * full, searchable picker. A pick goes to the field's sink.
 */
@Composable
fun RecentSportChips(field: ActivityTypeField, more: String, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val onSelect: (ActivityType) -> Unit = { field.eventSink(ActivityTypeEvent.Select(it)) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    FlexBox(
        modifier,
        config = {
            wrap(FlexWrap.Wrap)
            gap(8.dp)
        },
    ) {
        field.recentChoices(outdoorOnly = true).forEach { type ->
            val chosen = type == field.selected
            AppFilterChip(
                selected = chosen,
                onClick = { onSelect(type) },
                enabled = enabled,
                label = { Text(activityTypeLabel(type)) },
                // Violet only on the chosen chip (DESIGN.md "Live capture"); Material tints every chip's icon otherwise.
                leadingIcon = {
                    ActivityTypeIcon(
                        type,
                        Modifier.size(AppFilterChipIconSize),
                        tint = if (chosen) LocalContentColor.current else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
        AppFilterChip(
            selected = false,
            onClick = { sheetOpen = true },
            enabled = enabled,
            label = { Text(more) },
            trailingIcon = { AppMenuChipChevron() },
        )
    }
    if (sheetOpen) {
        ActivityTypeSheet(field, outdoorOnly = true, onSelect = onSelect, onDismiss = { sheetOpen = false })
    }
}

/** The chosen sport's generic form and its sub-sports. Nothing when the sport has none. */
@Composable
private fun SubSportChips(selected: ActivityType, onSelect: (ActivityType) -> Unit, enabled: Boolean, outdoorOnly: Boolean) {
    val types = SportTypeGroups.subSportChoices(selected, outdoorOnly)
    if (types.isEmpty()) return
    FlexBox(
        config = {
            wrap(FlexWrap.Wrap)
            gap(8.dp)
        },
    ) {
        types.forEach { type ->
            AppFilterChip(
                selected = type == selected,
                onClick = { onSelect(type) },
                enabled = enabled,
                label = { Text(activityTypeLabel(type)) },
            )
        }
    }
}

@Composable
private fun ActivityTypeSheet(
    field: ActivityTypeField,
    outdoorOnly: Boolean,
    onSelect: (ActivityType) -> Unit,
    onDismiss: () -> Unit,
) {
    val selected = field.selected
    val sheetState = rememberAppSheetState()
    val scope = rememberCoroutineScope()
    val query = rememberTextFieldState()
    val choose: (ActivityType) -> Unit = { type ->
        onSelect(type)
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    val offered = { type: ActivityType -> !(outdoorOnly && SportCatalog.isIndoor(type)) }
    val needle = query.text.trim().toString()
    val matches = activityTypeMatcher(needle)
    val groups = field.groups(outdoorOnly, matches)
    var expanded by rememberExpandedSports()
    // Folded to a row per category, the chosen type's open.
    var openCategories by rememberOpenCategories(groups) { it == selected }

    AppBottomSheet(onDismiss = onDismiss, sheetState = sheetState) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppTextField(
                query,
                placeholder = stringResource(Res.string.sport_picker_search),
                leadingIcon = { PlatformIcon(AppIcon.Search, null) },
                lineLimits = TextFieldLineLimits.SingleLine,
                modifier = Modifier.fillMaxWidth(),
            )
            val quick = field.quickTypes.filter(offered).toImmutableList()
            if (needle.isEmpty() && quick.isNotEmpty()) {
                AppSectionHeader(stringResource(Res.string.sport_picker_quick), inset = 0.dp)
                QuickTypeChips(quick, isSelected = { it == selected }, onClick = choose)
            }
            if (groups.isEmpty()) Text(stringResource(Res.string.sport_picker_no_matches), style = MaterialTheme.typography.bodyMedium)
        }
        // Full height, so the sheet doesn't jump as the search narrows the list.
        LazyColumn(Modifier.fillMaxSize()) {
            if (needle.isEmpty() && groups.isNotEmpty()) {
                item(key = "allTypes") { AppSectionHeader(stringResource(Res.string.sport_picker_all_types), Modifier.padding(top = 8.dp)) }
            }
            sportTypeList(
                groups,
                expanded = expanded,
                onToggleExpanded = { sport -> expanded = if (sport in expanded) expanded - sport else expanded + sport },
                onClick = choose,
                // A search shows every match, so none hides behind a collapsed sport or category.
                expandAll = needle.isNotEmpty(),
                hiddenChoice = { sport -> selected.takeIf { it.subSport != null && it.sport == sport.sport } },
                openCategories = openCategories,
                onToggleCategoryOpen = { category ->
                    openCategories = if (category in openCategories) openCategories - category else openCategories + category
                },
            ) { type ->
                if (type == selected) PlatformIcon(AppIcon.Check, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
