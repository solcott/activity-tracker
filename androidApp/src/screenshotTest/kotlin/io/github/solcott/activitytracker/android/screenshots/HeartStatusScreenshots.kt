package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.ui.adaptive.AppGpsStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppHeartStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppStatusPill
import io.github.solcott.activitytracker.app.ui.adaptive.GpsGlyph
import io.github.solcott.activitytracker.app.ui.adaptive.HeartGlyph

/** The heart rate glyph in each of its four states, alone and beside the GPS glyph in the tappable status pill. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun HeartStatus() {
    ComponentPreview {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
            HeartGlyph.entries.forEach { AppHeartStatus(it, rate = "142", size = 32.dp) }
        }
        HeartGlyph.entries.forEach { state ->
            AppStatusPill(onClick = {}, label = state.name) {
                AppGpsStatus(GpsGlyph.Good)
                AppHeartStatus(state, rate = "142")
            }
        }
    }
}
