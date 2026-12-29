package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MapSheetDetent
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.string

/**
 * The controls kept at the sheet's bottom: pulled down, the time and distance with the main control; otherwise every control for the phase
 * as 64dp pills, the main one filled, with Lap first while recording and the sheet is up.
 */
@Composable
internal fun Controls(state: RecordState, detent: MapSheetDetent, send: (RecordAction) -> Unit) {
    val units = LocalUnitSystem.current
    // The sheet's own colour, so the controls read as part of it.
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        val controls = RecordTexts.controls(state)
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (detent == MapSheetDetent.Peek) {
                    Text(
                        RecordTexts.brief(state, units).string(),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    RecordTexts.mainControl(state)?.let { Control(it, state, send, Modifier.height(DOWN_CONTROL)) }
                    return@Row
                }
                if (detent == MapSheetDetent.Full && state.phase == RecordPhase.Recording) {
                    AppSecondaryButton(onClick = { state.eventSink(RecordEvent.Lap) }, modifier = Modifier.height(CONTROL).weight(1f)) {
                        ControlLabel(RecordTexts.lapLabel.string())
                    }
                }
                controls.filterNot { it.quiet }.forEach { Control(it, state, send, Modifier.height(CONTROL).weight(1f)) }
            }
            if (detent != MapSheetDetent.Peek) {
                controls.filter { it.quiet }.forEach { Control(it, state, send, Modifier.fillMaxWidth().padding(top = 8.dp)) }
            }
        }
    }
}

@Composable
internal fun Control(control: RecordControl, state: RecordState, send: (RecordAction) -> Unit, modifier: Modifier = Modifier) {
    val enabled = state.enabled(control.action)
    if (control.quiet) {
        AppTextButton(onClick = { send(control.action) }, enabled = enabled, modifier = modifier) {
            Text(control.label.string(), color = if (enabled) MaterialTheme.colorScheme.error else Color.Unspecified)
        }
    } else if (control.filled) {
        AppButton(onClick = { send(control.action) }, enabled = enabled, modifier = modifier) { ControlLabel(control.label.string()) }
    } else {
        AppSecondaryButton(onClick = { send(control.action) }, enabled = enabled, modifier = modifier) {
            ControlLabel(control.label.string())
        }
    }
}

/** A control's label on one line, smaller where three controls and large text leave it too little room, never cut or wrapped. */
@Composable
private fun ControlLabel(label: String) {
    val style = MaterialTheme.typography.labelLarge
    Text(
        label,
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize),
        style = style,
    )
}
