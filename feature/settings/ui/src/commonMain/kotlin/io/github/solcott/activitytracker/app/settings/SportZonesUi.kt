package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ChangesSaveBar
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.DiscardChangesDialog
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppDestructiveButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeaderGap
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.sport_zones_threshold_power
import io.github.solcott.activitytracker.composeApp.resources.zones_max_heart_rate
import io.github.solcott.activitytracker.composeApp.resources.zones_threshold_heart_rate
import io.github.solcott.activitytracker.composeApp.resources.zones_thresholds_heading
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.training.ZoneKind
import io.github.solcott.activitytracker.textfield.TextFieldState
import org.jetbrains.compose.resources.stringResource

@CircuitInject(SportZonesScreen::class, SessionScope::class)
@Composable
fun SportZonesUi(state: SportZonesState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = SportZonesTexts.title(state.sport).string(),
                onBack = { state.eventSink(SportZonesEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = { if (state.loaded) ChangesSaveBar(state, onSave = { state.eventSink(SportZonesEvent.Save) }) },
    ) { padding ->
        ContentStateLayout(state.content, UiError.Kind.LoadProfile, { state.eventSink(SportZonesEvent.Retry) }, contentPadding = padding) {
            ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                state.error?.let { ErrorText(it) }
                Column {
                    AppSectionHeader(
                        stringResource(Res.string.zones_thresholds_heading),
                        help = SportZonesTexts.help(state.sport).string(),
                        gap = AppSectionHeaderGap,
                    )
                    AppCard { SportThresholds(state, Modifier.padding(16.dp)) }
                }
                ZoneKindsCard {
                    if (state.offers(ZoneKind.Speed)) {
                        zoneKindStrip(
                            kind = ZoneKind.Speed,
                            model = state.speedModel,
                            models = state.speedModels,
                            zones = state.speedZones,
                            enabled = state.loaded,
                            onPick = { state.eventSink(SportZonesEvent.SpeedModelChanged(it)) },
                            paceUnit = state.paceUnit,
                        )
                    }
                    zoneKindStrip(
                        kind = ZoneKind.HeartRate,
                        model = state.heartRateModel,
                        models = state.heartRateModels,
                        zones = state.heartRateZones,
                        enabled = state.loaded,
                        onPick = { state.eventSink(SportZonesEvent.HeartRateModelChanged(it)) },
                    )
                    if (state.offers(ZoneKind.Power)) {
                        zoneKindStrip(
                            kind = ZoneKind.Power,
                            model = state.powerModel,
                            models = state.powerModels,
                            zones = state.powerZones,
                            enabled = state.loaded,
                            onPick = { state.eventSink(SportZonesEvent.PowerModelChanged(it)) },
                        )
                    }
                }
                if (state.saved) {
                    // DESIGN.md "Destructive": the outlined pill, and a confirm saying what removing leaves.
                    AppDestructiveButton(
                        onClick = { state.eventSink(SportZonesEvent.Remove) },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        enabled = !state.saving,
                    ) {
                        Text(SportZonesTexts.remove(state.sport).string())
                    }
                }
            }
        }
    }
    if (state.confirmRemove) {
        AppConfirmDialog(
            title = SportZonesTexts.removeTitle(state.sport).string(),
            message = SportZonesTexts.removeBody(state.sport).string(),
            confirmLabel = SportZonesTexts.removeConfirm.string(),
            destructive = true,
            onConfirm = { state.eventSink(SportZonesEvent.ConfirmRemove(yes = true)) },
            onDismiss = { state.eventSink(SportZonesEvent.ConfirmRemove(yes = false)) },
        )
    }
    if (state.confirmDiscard) {
        DiscardChangesDialog(
            onDiscard = { state.eventSink(SportZonesEvent.Discard) },
            onKeepEditing = { state.eventSink(SportZonesEvent.KeepEditing) },
        )
    }
}

/** The thresholds the sport's zones come from, pace first where it has pace zones; blank ones show the default they fall back to. */
@Composable
private fun SportThresholds(state: SportZonesState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.offers(ZoneKind.Speed)) {
            SportThresholdField(
                state,
                state.thresholdPace,
                ZoneThreshold.Pace,
                SportZonesTexts.paceLabel(state.paceUnit).string(),
                keyboard = KeyboardType.Text,
            )
        }
        SportThresholdField(
            state,
            state.thresholdHeartRate,
            ZoneThreshold.ThresholdHeartRate,
            stringResource(Res.string.zones_threshold_heart_rate),
        )
        SportThresholdField(state, state.maxHeartRate, ZoneThreshold.MaxHeartRate, stringResource(Res.string.zones_max_heart_rate))
        if (state.offers(ZoneKind.Power)) {
            SportThresholdField(
                state,
                state.functionalThresholdPower,
                ZoneThreshold.Power,
                stringResource(Res.string.sport_zones_threshold_power),
            )
        }
    }
}

/** A threshold field; blank, it shows the default it falls back to. */
@Composable
private fun SportThresholdField(
    state: SportZonesState,
    field: TextFieldState,
    threshold: ZoneThreshold,
    label: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Number,
) {
    AppTextField(
        field,
        modifier = modifier.fillMaxWidth(),
        enabled = state.loaded,
        label = label,
        placeholder = SportZonesTexts.defaultHint(state, threshold)?.string(),
        isError = !state.isValid(threshold, field.text.toString()),
        supportingText = state.problem(threshold, field.text.toString())?.string(),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        lineLimits = TextFieldLineLimits.SingleLine,
    )
}
