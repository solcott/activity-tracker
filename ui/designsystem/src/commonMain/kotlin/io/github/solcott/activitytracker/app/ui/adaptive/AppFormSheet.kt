package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/**
 * A small form over a page, shown while composed, whose content commits from its own header: a modal sheet in a compact window and a dialog
 * in a wider one, where a sheet would put a few short fields far from the page they belong to. [content] is told which it is in. A press
 * outside the dialog leaves it open, so what was typed isn't lost to a stray click; Escape, Back and its Cancel call [onDismiss]. What
 * [content] remembers starts again when a resize swaps one for the other, so keep what was typed in the caller's state.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("ContentSlotReused") // One at a time: a sheet and a dialog are separate windows.
@Composable
fun AppFormSheet(onDismiss: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.(wide: Boolean) -> Unit) {
    val wide = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= WindowWidth.MEDIUM_MIN
    if (!wide) {
        AppBottomSheet(onDismiss, rememberAppSheetState(), modifier) { content(false) }
        return
    }
    BasicAlertDialog(onDismiss, modifier.padding(vertical = 24.dp), DialogProperties(dismissOnClickOutside = false)) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh, tonalElevation = 6.dp) {
            Column(Modifier.padding(top = 20.dp)) { content(true) }
        }
    }
}
