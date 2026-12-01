package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.rememberExpandedSports
import io.github.solcott.activitytracker.app.ui.rememberOpenCategories
import io.github.solcott.activitytracker.app.ui.sportTypeList
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.gear_sports_done
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The sports listed on the profile, as the profile shows them: a pill each, then Add. Any of them opens a sheet of each category's sports
 * to tick. A note says everyone sees them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SportsField(state: EditProfileState, modifier: Modifier = Modifier) {
    // The list the sheet opened on, so Cancel can put it back (each tick applies at once); null while the sheet is closed.
    var opened by remember { mutableStateOf<ImmutableList<String>?>(null) }
    val choosing = opened != null
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(EditProfileTexts.sportsLabel.string(), style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EditProfileTexts.sportPills(state).forEach { sport ->
                SportPill(
                    sport.label.string(),
                    { ActivityTypeIcon(sport.type, it, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    onClick = { opened = state.sports },
                    enabled = state.loaded,
                )
            }
            SportPill(
                EditProfileTexts.sportsAdd.string(),
                { PlatformIcon(AppIcon.Add, null, it, tint = MaterialTheme.colorScheme.primary, size = 18.dp) },
                onClick = { opened = state.sports },
                enabled = state.loaded,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            EditProfileTexts.sportsHint.string(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (choosing) {
        // Swiping the sheet away keeps the ticks, as Done does and as the iOS sheet (Done alone) does; only Cancel puts them back.
        AppBottomSheet(onDismiss = { opened = null }, sheetState = rememberAppSheetState()) {
            AppSheetHeader(
                title = EditProfileTexts.sportsChoose.string(),
                cancelLabel = stringResource(Res.string.action_cancel),
                onCancel = {
                    opened?.let { state.eventSink(EditProfileEvent.SetSports(it)) }
                    opened = null
                },
                confirmLabel = stringResource(Res.string.gear_sports_done),
                onConfirm = { opened = null },
            )
            // The limit, in the error colour once it's reached: a tick past it does nothing, so it says why.
            Text(
                EditProfileTexts.sportsLimit.string(),
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.sportsFull) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            var expanded by rememberExpandedSports()
            // Folded to a row per category, those holding a tick open.
            var openCategories by rememberOpenCategories(state.sportGroups) { state.isSportChosen(it.sport) }
            LazyColumn(Modifier.fillMaxSize()) {
                sportTypeList(
                    state.sportGroups,
                    expanded = expanded,
                    onToggleExpanded = { sport -> expanded = if (sport in expanded) expanded - sport else expanded + sport },
                    onClick = { state.eventSink(EditProfileEvent.ToggleSport(it.sport)) },
                    openCategories = openCategories,
                    onToggleCategoryOpen = { category ->
                        openCategories = if (category in openCategories) openCategories - category else openCategories + category
                    },
                ) { type ->
                    AppCheckbox(state.isSportChosen(type.sport), onCheckedChange = null)
                }
            }
        }
    }
}
