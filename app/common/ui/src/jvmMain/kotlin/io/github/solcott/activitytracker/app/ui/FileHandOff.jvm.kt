package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import io.github.solcott.activitytracker.data.activity.ExportedFile
import io.github.vinceglb.filekit.write
import kotlinx.coroutines.launch

// A save dialog with the name filled in; the bytes wait here until the athlete picks where they go, and are dropped on cancel.
@Composable
actual fun rememberFileHandOff(): (ExportedFile) -> Unit {
    val scope = rememberCoroutineScope()
    return rememberPendingSaver(
        suggestedName = { file: ExportedFile -> file.name.substringBeforeLast('.') },
        extension = { it.name.substringAfterLast('.') },
    ) { file, target ->
        if (target != null) scope.launch { target.write(file.bytes) }
    }
}
