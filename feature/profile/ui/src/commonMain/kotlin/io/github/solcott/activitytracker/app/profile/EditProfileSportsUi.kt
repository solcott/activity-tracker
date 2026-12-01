package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import io.github.solcott.activitytracker.app.ui.TapField
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.rememberExpandedSports
import io.github.solcott.activitytracker.app.ui.rememberOpenCategories
import io.github.solcott.activitytracker.app.ui.sportTypeList
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.gear_sports_done
import org.jetbrains.compose.resources.stringResource

/**
 * The sports listed on the profile, as a field that opens a sheet of each category's sports to tick, with a note that everyone sees them.
 */
@Composable
internal fun SportsField(state: EditProfileState, modifier: Modifier = Modifier) {
    var choosing by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TapField(
            state.sportsLabel.string(),
            EditProfileTexts.sportsLabel.string(),
            onClick = { choosing = true },
            Modifier.fillMaxWidth(),
            state.loaded,
        )
        Text(
            EditProfileTexts.sportsHint.string(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (choosing) {
        AppBottomSheet(onDismiss = { choosing = false }, sheetState = rememberAppSheetState()) {
            AppSheetHeader(
                title = EditProfileTexts.sportsChoose.string(),
                cancelLabel = stringResource(Res.string.action_cancel),
                onCancel = { choosing = false },
                confirmLabel = stringResource(Res.string.gear_sports_done),
                onConfirm = { choosing = false },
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
