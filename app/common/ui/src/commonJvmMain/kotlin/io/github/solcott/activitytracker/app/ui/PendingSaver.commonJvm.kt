package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.compose.rememberFileSaverLauncher

/**
 * A save dialog for one item at a time, its name filled in from [suggestedName] and [extension]: the item waits here until the athlete
 * picks where it goes, then [onPick] has it and the file picked, null when they cancelled. The file and archive hand-offs' JVM and Android
 * actuals share it.
 */
@Composable
internal fun <T : Any> rememberPendingSaver(
    suggestedName: (T) -> String,
    extension: (T) -> String,
    onPick: (item: T, target: PlatformFile?) -> Unit,
): (T) -> Unit {
    var pending by remember { mutableStateOf<T?>(null) }
    val saver =
        rememberFileSaverLauncher(FileKitDialogSettings.createDefault()) { target ->
            val item = pending
            pending = null
            if (item != null) onPick(item, target)
        }
    return remember(saver) {
        { item ->
            pending = item
            saver.launch(suggestedName = suggestedName(item), defaultExtension = extension(item))
        }
    }
}
