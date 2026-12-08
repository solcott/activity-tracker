package io.github.solcott.activitytracker.data.auth

import androidx.compose.runtime.Immutable

/**
 * What ending the session would leave behind on this device: [changes] not uploaded (waiting, uploading or refused), which stay and upload
 * when the account signs in here again, whether an import is still [importSaving], whose unsaved activities signing out drops, and whether
 * a data export is running or waiting to be saved ([exportPending]), which signing out cancels and deletes.
 */
@Immutable data class PendingWork(val changes: Int, val importSaving: Boolean, val exportPending: Boolean = false)
