package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.app.ui.uses24HourClock
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.action_ok
import org.jetbrains.compose.resources.stringResource

/**
 * Picks a time of day under [title], shown while composed, on the viewer's 12- or 24-hour clock: Material's clock face on Android, unless
 * the window is too short or the text too large for it, and typed hours and minutes elsewhere. [onConfirm] gets the hour of the day, from 0
 * to 23, and the minute.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    onConfirm: (hour: Int, minute: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberTimePickerState(initialHour, initialMinute, is24Hour = uses24HourClock())
    WithWindowWidth { width ->
        val face = LocalUiPlatform.current == UiPlatform.Android && width == WindowWidth.Compact && !isLargeText()
        TimePickerDialog(
            onDismissRequest = onDismiss,
            title = { Text(title, Modifier.padding(bottom = 20.dp), style = MaterialTheme.typography.labelMedium) },
            modifier = modifier,
            confirmButton = {
                AppTextButton(onClick = { onConfirm(state.hour, state.minute) }) { Text(stringResource(Res.string.action_ok)) }
            },
            dismissButton = { AppTextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
        ) {
            if (face) TimePicker(state) else TimeInput(state)
        }
    }
}
