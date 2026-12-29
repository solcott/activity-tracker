package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTile
import io.github.solcott.activitytracker.app.ui.string

/** A batch save under way that this screen didn't start (feed/batch-import): how far it got, and the upload queue. */
@Composable
internal fun SavingImportNotice(saving: SavingImport, onViewUploads: () -> Unit) {
    AppTile {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(ImportActivityTexts.savingTitle.string(), style = MaterialTheme.typography.titleMedium)
            Text(ImportActivityTexts.savingProgress(saving).string(), style = MaterialTheme.typography.bodyMedium)
            AppTextButton(onClick = onViewUploads) { Text(ImportActivityTexts.viewUploads.string()) }
        }
    }
}

/** An import whose save stopped before all of it was saved (feed/batch-import), until the athlete dismisses it. */
@Composable
internal fun StoppedImportNotice(stopped: StoppedImport, onDismiss: () -> Unit) {
    AppBanner(
        AppBannerTone.Error,
        action = { AppTextButton(onClick = onDismiss) { Text(ImportActivityTexts.stoppedDismiss.string()) } },
    ) {
        Text(ImportActivityTexts.stopped(stopped).string())
    }
}
