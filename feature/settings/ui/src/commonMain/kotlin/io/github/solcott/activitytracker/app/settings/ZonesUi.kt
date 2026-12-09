package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Grid
import androidx.compose.foundation.layout.GridTrackSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ChangesSaveBar
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.DiscardChangesDialog
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.MenuField
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeaderGap
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.chart.zoneColor
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.zones_auto_update
import io.github.solcott.activitytracker.composeApp.resources.zones_auto_update_help
import io.github.solcott.activitytracker.composeApp.resources.zones_default_help
import io.github.solcott.activitytracker.composeApp.resources.zones_default_title
import io.github.solcott.activitytracker.composeApp.resources.zones_ftp
import io.github.solcott.activitytracker.composeApp.resources.zones_max_heart_rate
import io.github.solcott.activitytracker.composeApp.resources.zones_model
import io.github.solcott.activitytracker.composeApp.resources.zones_resting_heart_rate
import io.github.solcott.activitytracker.composeApp.resources.zones_sets_heading
import io.github.solcott.activitytracker.composeApp.resources.zones_threshold_heart_rate
import io.github.solcott.activitytracker.composeApp.resources.zones_thresholds_heading
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.training.PaceUnit
import io.github.solcott.activitytracker.data.training.Zone
import io.github.solcott.activitytracker.data.training.ZoneKind
import io.github.solcott.activitytracker.data.training.ZoneModel
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The default thresholds and the zones they give, with Save in [ChangesSaveBar] at the bottom naming what changed (DESIGN.md "Save bar").
 * Back asks before dropping changes.
 */
@CircuitInject(ZonesScreen::class, SessionScope::class)
@Composable
fun ZonesUi(state: ZonesState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.zones_default_title),
                onBack = { state.eventSink(ZonesEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = { if (state.loaded) ChangesSaveBar(state, onSave = { state.eventSink(ZonesEvent.Save) }) },
    ) { padding ->
        ContentStateLayout(state.content, UiError.Kind.LoadProfile, { state.eventSink(ZonesEvent.Retry) }, contentPadding = padding) {
            ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                state.error?.let { ErrorText(it) }
                Column {
                    AppSectionHeader(
                        stringResource(Res.string.zones_thresholds_heading),
                        help = stringResource(Res.string.zones_default_help),
                        gap = AppSectionHeaderGap,
                    )
                    AppCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            ThresholdField(
                                state,
                                state.thresholdHeartRate,
                                ZoneThreshold.ThresholdHeartRate,
                                Res.string.zones_threshold_heart_rate,
                            )
                            ThresholdField(state, state.maxHeartRate, ZoneThreshold.MaxHeartRate, Res.string.zones_max_heart_rate)
                            ThresholdField(
                                state,
                                state.restingHeartRate,
                                ZoneThreshold.RestingHeartRate,
                                Res.string.zones_resting_heart_rate,
                            )
                            ThresholdField(state, state.functionalThresholdPower, ZoneThreshold.Power, Res.string.zones_ftp)
                        }
                    }
                    AppSectionFooter(stringResource(Res.string.zones_auto_update_help), Modifier.padding(top = 8.dp))
                }
                ZoneKindsCard {
                    zoneKindStrip(
                        kind = ZoneKind.HeartRate,
                        model = state.heartRateModel,
                        models = state.heartRateModels,
                        zones = state.heartRateZones,
                        enabled = state.loaded,
                        onPick = { state.eventSink(ZonesEvent.HeartRateModelChanged(it)) },
                    )
                    zoneKindStrip(
                        kind = ZoneKind.Power,
                        model = state.powerModel,
                        models = state.powerModels,
                        zones = state.powerZones,
                        enabled = state.loaded,
                        onPick = { state.eventSink(ZonesEvent.PowerModelChanged(it)) },
                    )
                }
            }
        }
    }
    if (state.confirmDiscard) {
        DiscardChangesDialog(
            onDiscard = { state.eventSink(ZonesEvent.Discard) },
            onKeepEditing = { state.eventSink(ZonesEvent.KeepEditing) },
        )
    }
}

/** A threshold's field, and whether imported activities may update it. */
@Composable
private fun ThresholdField(
    state: ZonesState,
    field: TextFieldState,
    threshold: ZoneThreshold,
    label: StringResource,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        AppTextField(
            field,
            modifier = Modifier.fillMaxWidth(),
            enabled = state.loaded,
            label = stringResource(label),
            isError = !state.isValid(threshold, field.text.toString()),
            supportingText = state.problem(threshold, field.text.toString())?.string(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        val checked = state.autoUpdates(threshold)
        // Named by its threshold for a screen reader, which otherwise hears four switches called the same.
        val name = ZoneTexts.autoUpdateName(threshold).string()
        AppSwitchRow(
            stringResource(Res.string.zones_auto_update),
            checked,
            { state.eventSink(ZonesEvent.AutoUpdateChanged(threshold.token, it)) },
            modifier = Modifier.semantics { contentDescription = name },
            enabled = state.loaded,
            placement = HighlightPlacement.Bleed,
        )
    }
}

/** One kind of zone a [ZoneKindsCard] folds to a strip. */
// What one strip shows and does, carried as one value; grouping it further would only rename the fields.
@Suppress("LongParameterList")
internal class ZoneKindStrip(
    val kind: ZoneKind,
    val model: ZoneModel,
    val models: ImmutableList<ZoneModel>,
    val zones: ImmutableList<Zone>?,
    val enabled: Boolean,
    val onPick: (String) -> Unit,
    val paceUnit: PaceUnit,
)

/** What a [ZoneKindsCard] holds: its strips in order. */
internal class ZoneKindsScope {
    val strips = mutableListOf<ZoneKindStrip>()

    @Suppress("LongParameterList") // A [ZoneKindStrip]'s fields, named at each call.
    fun zoneKindStrip(
        kind: ZoneKind,
        model: ZoneModel,
        models: ImmutableList<ZoneModel>,
        zones: ImmutableList<Zone>?,
        enabled: Boolean,
        onPick: (String) -> Unit,
        paceUnit: PaceUnit = PaceUnit.PerKilometer,
    ) {
        strips += ZoneKindStrip(kind, model, models, zones, enabled, onPick, paceUnit)
    }
}

/**
 * The zones a form's thresholds give, under a Zones heading: a strip per kind folded to its model (and what it still needs), opening to its
 * model picker, its bar and its zones (read-only). One is open at a time, the first when the page opens.
 */
@Composable
internal fun ZoneKindsCard(modifier: Modifier = Modifier, strips: ZoneKindsScope.() -> Unit) {
    val kinds = ZoneKindsScope().apply(strips).strips
    var open by rememberSaveable { mutableStateOf(kinds.firstOrNull()?.kind?.name) }
    Column(modifier) {
        AppSectionHeader(stringResource(Res.string.zones_sets_heading), gap = AppSectionHeaderGap)
        AppStripCard(kinds) { _, strip ->
            val name = strip.kind.name
            AppSummaryStrip(
                title = ZoneTexts.heading(strip.kind).string(),
                summary = ZoneTexts.kindSummary(strip.model, strip.zones, open = open == name).string(),
                isOpen = open == name,
                onToggle = { open = if (open == name) null else name },
            ) {
                val items =
                    strip.models
                        .map { AppMenuItem(ZoneTexts.model(it).string(), checked = it == strip.model) { strip.onPick(it.token) } }
                        .toImmutableList()
                MenuField(
                    ZoneTexts.model(strip.model).string(),
                    stringResource(Res.string.zones_model),
                    items,
                    Modifier.fillMaxWidth(),
                    enabled = strip.enabled,
                )
                strip.zones?.let { ZoneBarUi(it) }
                ZoneList(strip.model, strip.zones) { ZoneTexts.range(it, strip.kind, strip.paceUnit).string() }
            }
        }
    }
}

/** What [model] is based on, then its [zones] (read-only), or what's missing to work them out. */
@Composable
internal fun ZoneList(model: ZoneModel, zones: ImmutableList<Zone>?, modifier: Modifier = Modifier, range: @Composable (Zone) -> String) {
    Column(modifier) {
        Text(ZoneTexts.basis(model.basis).string(), style = MaterialTheme.typography.bodySmall)
        if (zones == null) {
            Text(
                ZoneTexts.missing(model.basis).string(),
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            // A row per zone; the columns are shared, so a long label moves every name over, not just its own.
            Grid(
                config = {
                    column(GridTrackSize.Auto)
                    column(1.fr)
                    column(GridTrackSize.Auto)
                    columnGap(12.dp)
                    rowGap(8.dp)
                },
                Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
                zones.forEachIndexed { index, zone ->
                    // The zone's palette colour as a swatch beside its label, never as the label's own colour: a yellow label wouldn't
                    // read.
                    Row(
                        Modifier.widthIn(min = ZONE_LABEL_WIDTH).gridItem(alignment = Alignment.CenterStart),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(ZONE_SWATCH).background(zoneColor(index, zones.size), CircleShape))
                        Text(ZoneTexts.label(zone).string(), style = MaterialTheme.typography.labelLarge)
                    }
                    Text(
                        ZoneTexts.name(zone).string(),
                        Modifier.gridItem(alignment = Alignment.CenterStart),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(range(zone), Modifier.gridItem(alignment = Alignment.CenterEnd), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private val ZONE_LABEL_WIDTH = 64.dp
private val ZONE_SWATCH = 10.dp
