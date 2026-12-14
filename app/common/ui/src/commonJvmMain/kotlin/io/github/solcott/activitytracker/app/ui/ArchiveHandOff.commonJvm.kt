package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.export.ExportArchive
import io.github.solcott.activitytracker.data.export.writeTo
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.launch

// A save dialog with the name filled in (the Storage Access Framework's create-document dialog on Android); the zip streams into the file
// the athlete picks.
@Composable
actual fun rememberArchiveHandOff(onDone: (ArchiveHandOffResult) -> Unit): (ExportArchive) -> Unit {
    val done by rememberUpdatedState(onDone)
    val scope = rememberCoroutineScope()
    return rememberPendingSaver(suggestedName = { archive: ExportArchive -> archive.name.removeSuffix(".zip") }, extension = { "zip" }) {
        archive,
        target ->
        if (target == null) done(ArchiveHandOffResult.Dismissed) else scope.launch { done(archive.saveTo(target)) }
    }
}

private suspend fun ExportArchive.saveTo(target: PlatformFile): ArchiveHandOffResult = runSuspendCatching {
    writeTo(target)
}
    .fold({ ArchiveHandOffResult.Saved }, { ArchiveHandOffResult.Failed })
