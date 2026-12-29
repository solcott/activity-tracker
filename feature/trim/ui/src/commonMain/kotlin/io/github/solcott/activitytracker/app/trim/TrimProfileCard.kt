package io.github.solcott.activitytracker.app.trim

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppChartPanel
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppRangeSlider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.RangeSliderLabels
import io.github.solcott.activitytracker.app.ui.chart.LineChartUi
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.trim_distance_unavailable
import io.github.solcott.activitytracker.composeApp.resources.trim_end_handle
import io.github.solcott.activitytracker.composeApp.resources.trim_mode_distance
import io.github.solcott.activitytracker.composeApp.resources.trim_mode_time
import io.github.solcott.activitytracker.composeApp.resources.trim_reset
import io.github.solcott.activitytracker.composeApp.resources.trim_scrub_hint
import io.github.solcott.activitytracker.composeApp.resources.trim_start_handle
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** The profile card: Time or Distance, the profile with the cut shaded, the two handles, the hint or the handle's speed, and Reset. */
@Composable
internal fun ProfileCard(state: TrimState, editor: TrimEditor) {
    val units = LocalUnitSystem.current
    val sink = state.eventSink
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppChoiceRow(
                labels = persistentListOf(stringResource(Res.string.trim_mode_time), stringResource(Res.string.trim_mode_distance)),
                selected = if (editor.byDistance) 1 else 0,
                onSelect = { sink(TrimEvent.ModeChanged(it == 1)) },
                enabled = editor.offersDistance,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!editor.offersDistance) {
                Text(stringResource(Res.string.trim_distance_unavailable), style = MaterialTheme.typography.bodySmall)
            }
            val chart = remember(editor.profile, editor.byDistance, units, editor.elapsed) { TrimTexts.profile(editor, units) }
            chart?.let { profile ->
                val spans = TrimTexts.cutSpans(editor)
                AppChartPanel { LineChartUi(remember(profile, spans) { profile.withSpans(spans) }, interactive = false) }
            }
            var scrub by remember { mutableStateOf<Float?>(null) }
            AppRangeSlider(
                value = editor.from.toFloat()..editor.to.toFloat(),
                onValueChange = { sink(TrimEvent.Moved(it.start.roundToInt(), it.endInclusive.roundToInt())) },
                valueRange = 0f..editor.elapsed.toFloat().coerceAtLeast(1f),
                enabled = !state.saving,
                labels =
                    RangeSliderLabels(
                        start = stringResource(Res.string.trim_start_handle),
                        startValue = TrimTexts.handleValue(editor, start = true, units).string(),
                        end = stringResource(Res.string.trim_end_handle),
                        endValue = TrimTexts.handleValue(editor, start = false, units).string(),
                    ),
                precision = { TrimTexts.scrubFactor(it.value.toDouble()).toFloat() },
                onPrecisionChange = { scrub = it },
                modifier = Modifier.fillMaxWidth(),
            )
            // One line either way, so the panel never moves while the handle slows: the hint, or how fast the handle follows.
            val speed = scrub?.let { TrimTexts.scrubLabel(it.toDouble()) }
            Text(
                speed?.string() ?: stringResource(Res.string.trim_scrub_hint),
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = if (speed != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            if (editor.changed) {
                AppTextButton(onClick = { sink(TrimEvent.Reset) }) { Text(stringResource(Res.string.trim_reset)) }
            }
        }
    }
}
