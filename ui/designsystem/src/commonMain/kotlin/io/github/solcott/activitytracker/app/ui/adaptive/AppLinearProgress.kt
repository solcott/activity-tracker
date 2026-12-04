package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap

/** How far through something the athlete is, [fraction] from 0 to 1: Material's determinate bar, rounded, filling its width. */
@Composable
fun AppLinearProgress(fraction: Float, modifier: Modifier = Modifier) {
    LinearProgressIndicator(
        progress = { fraction.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth(),
        strokeCap = StrokeCap.Round,
        drawStopIndicator = {},
    )
}
