package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * Asks the athlete to confirm, shown while composed: Material's alert dialog. Any number of [actions], then [cancelLabel]. Picking an
 * action runs it alone, so it must close the dialog itself (its event clears what shows it); Cancel, a tap outside and Back call
 * [onDismiss]. Never both: a dismiss that clears what the action acts on would leave the action nothing to do.
 */
@Composable
fun AppAlertDialog(
    title: String,
    message: String,
    actions: ImmutableList<AppDialogAction>,
    cancelLabel: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BasicAlertDialog(onDismissRequest = onDismiss, modifier = modifier) {
        // The theme's extra-large corners: Material's 28dp on Android, the pointer platforms' tighter 16dp on desktop and web.
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh, tonalElevation = 6.dp) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                // A long message scrolls between the title and the buttons, so the actions stay on screen in a short window or at a
                // large font size.
                Text(
                    message,
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // One action sits beside Cancel, as Material lays out a confirmation; more stack, end-aligned, as it does buttons too long
                // to share a row.
                if (actions.size == 1) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        AppTextButton(onClick = onDismiss) { Text(cancelLabel) }
                        ActionButton(actions.single())
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                        actions.forEach { ActionButton(it) }
                        AppTextButton(onClick = onDismiss) { Text(cancelLabel) }
                    }
                }
            }
        }
    }
}

/**
 * Asks the athlete to confirm one thing: an [AppAlertDialog] with the single action [confirmLabel], in the error colour when [destructive],
 * beside [cancelLabel] (Cancel unless given). [onConfirm] runs alone and must close the dialog itself; Cancel, a tap outside and Back call
 * [onDismiss].
 */
@Composable
fun AppConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    destructive: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    cancelLabel: String = stringResource(Res.string.action_cancel),
) {
    AppAlertDialog(
        title = title,
        message = message,
        actions = persistentListOf(AppDialogAction(confirmLabel, destructive = destructive, onClick = onConfirm)),
        cancelLabel = cancelLabel,
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

@Composable
private fun ActionButton(action: AppDialogAction) {
    AppTextButton(onClick = action.onClick) {
        Text(action.label, color = if (action.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
    }
}
