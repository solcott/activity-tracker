package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** A sheet's own ground, for what a sheet draws over the rest of itself. */
@OptIn(ExperimentalMaterial3Api::class)
val sheetGround: Color
    @Composable get() = BottomSheetDefaults.ContainerColor

/** A modal sheet: Material's modal bottom sheet. Shown while composed. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
@NonRestartableComposable
fun AppBottomSheet(
    onDismiss: () -> Unit,
    sheetState: AppSheetState,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ColorsOverPage {
        ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState.material, modifier = modifier, content = content)
    }
}

/**
 * A sheet's title row with Cancel and a confirming action: the title first, then a text Cancel and a filled [confirmLabel] button, or, when
 * [destructive], the outlined pill in the error colour ([AppDestructiveButton]; DESIGN.md "Destructive"). [confirmEnabled] false shows the
 * confirming action as unavailable. At large text the title has a line of its own, so it never breaks inside a word beside the buttons.
 */
@Composable
fun AppSheetHeader(
    title: String,
    cancelLabel: String,
    onCancel: () -> Unit,
    confirmLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
) {
    val space = modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, bottom = 8.dp)
    val buttons: @Composable () -> Unit = {
        AppTextButton(onClick = onCancel) { Text(cancelLabel) }
        if (destructive) {
            AppDestructiveButton(onClick = onConfirm, enabled = confirmEnabled) { Text(confirmLabel) }
        } else {
            AppButton(onClick = onConfirm, enabled = confirmEnabled) { Text(confirmLabel) }
        }
    }
    val between = Arrangement.spacedBy(8.dp)
    if (isLargeText()) {
        Column(space, verticalArrangement = between) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Row(Modifier.align(Alignment.End), horizontalArrangement = between, verticalAlignment = Alignment.CenterVertically) {
                buttons()
            }
        }
    } else {
        Row(space, horizontalArrangement = between, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            buttons()
        }
    }
}
