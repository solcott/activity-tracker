package io.github.solcott.activitytracker.app.gear

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.Explanation
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionInset
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.gear_ignored_empty
import io.github.solcott.activitytracker.composeApp.resources.gear_ignored_sensors
import io.github.solcott.activitytracker.composeApp.resources.gear_unignore
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/** The devices the athlete marked as not gear (gear-redesign): what that means, then a card of them, each with Un-ignore. */
@CircuitInject(IgnoredSensorsScreen::class, SessionScope::class)
@Composable
fun IgnoredSensorsUi(state: IgnoredSensorsState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(IgnoredSensorsEvent.Retry) }
    ListScreen(
        title = stringResource(Res.string.gear_ignored_sensors),
        onBack = { state.eventSink(IgnoredSensorsEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadIgnoredSensors,
        onRetry = retry,
        modifier = modifier,
    ) { sensors ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadIgnoredSensors, onRetry = retry) }
        errorItem(state.error)
        if (sensors.isEmpty()) {
            item(key = "empty") {
                EmptyListText(stringResource(Res.string.gear_ignored_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            item(key = "explanation") { Explanation(state.explanation, Modifier.padding(horizontal = AppSectionInset, vertical = 8.dp)) }
            item(key = "sensors") {
                AppStripCard {
                    sensors.forEachIndexed { index, sensor ->
                        if (index > 0) AppStripDivider()
                        IgnoredRow(sensor) { state.eventSink(IgnoredSensorsEvent.Unignore(sensor.id)) }
                    }
                }
            }
        }
    }
}

/** An ignored device: maker and model over its serial or how it's matched, and Un-ignore outlined, trailing. */
@Composable
private fun IgnoredRow(sensor: LinkedSensor, onUnignore: () -> Unit) {
    val description = LinkedSensorTexts.unignore(sensor).string()
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(LinkedSensorTexts.name(sensor).string(), style = MaterialTheme.typography.bodyLarge)
            LinkedSensorTexts.detail(sensor)?.let {
                Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        AppSecondaryButton(onClick = onUnignore, Modifier.semantics { contentDescription = description }) {
            Text(stringResource(Res.string.gear_unignore))
        }
    }
}
