package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.ui.adaptive.AppGpsStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppStatusPill
import io.github.solcott.activitytracker.app.ui.adaptive.GpsGlyph

/** The GPS glyph in each of its four states, alone and in the status pill, larger so the bars read. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun GpsStatus() {
    ComponentPreview {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
            GpsGlyph.entries.forEach { AppGpsStatus(it, size = 32.dp) }
        }
        GpsGlyph.entries.forEach { state ->
            AppStatusPill {
                AppGpsStatus(state)
                Text(state.name, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
