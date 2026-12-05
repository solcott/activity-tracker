package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.AudienceMark
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.VisibilityPicker
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeaderGap
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.sportLabel
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_edit
import io.github.solcott.activitytracker.composeApp.resources.zones_add_sport
import io.github.solcott.activitytracker.composeApp.resources.zones_history
import io.github.solcott.activitytracker.composeApp.resources.zones_sets_heading
import io.github.solcott.activitytracker.composeApp.resources.zones_sets_help
import io.github.solcott.activitytracker.composeApp.resources.zones_sports_help
import io.github.solcott.activitytracker.composeApp.resources.zones_title
import io.github.solcott.activitytracker.composeApp.resources.zones_visibility_heading
import io.github.solcott.activitytracker.composeApp.resources.zones_visibility_help
import io.github.solcott.activitytracker.composeApp.resources.zones_visibility_strip_help
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.training.PaceUnit
import io.github.solcott.activitytracker.data.training.Zone
import io.github.solcott.activitytracker.data.training.ZoneKind
import io.github.solcott.activitytracker.data.training.ZoneModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

@CircuitInject(TrainingZonesScreen::class, SessionScope::class)
@Composable
fun TrainingZonesUi(state: TrainingZonesState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.zones_title),
                onBack = { state.eventSink(TrainingZonesEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val retry = { state.eventSink(TrainingZonesEvent.Retry) }
        ContentStateLayout(state.content, UiError.Kind.LoadProfile, retry, contentPadding = padding) { zones ->
            ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                RefreshStatus(state.content, UiError.Kind.LoadProfile, retry)
                if (state.saveWaiting) SaveWaitingNote()
                state.error?.let { ErrorText(it) }
                if (zones != null) Zones(state, zones)
            }
        }
    }
}

/**
 * Who sees the zones, then the defaults and each sport folded to strips in one card with Add a sport as its last row, then the history. One
 * strip is open at a time.
 */
@Composable
private fun Zones(state: TrainingZonesState, zones: TrainingZones, modifier: Modifier = Modifier) {
    // The open strip: a sport's token, DEFAULTS, VISIBILITY, or none; kept across a rotation.
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val toggle = { key: String -> open = if (open == key) null else key }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (zones.hasZones) {
            AppStripCard {
                AppSummaryStrip(
                    title = stringResource(Res.string.zones_visibility_heading),
                    summary = stringResource(Res.string.zones_visibility_strip_help),
                    isOpen = open == VISIBILITY,
                    onToggle = { toggle(VISIBILITY) },
                    trailing = {
                        AudienceMark(
                            VisibilityTexts.mark(state.visibility).string(),
                            VisibilityTexts.markDescription(state.visibility).string(),
                            VisibilityTexts.markIcon(state.visibility),
                        )
                    },
                ) {
                    Text(
                        stringResource(Res.string.zones_visibility_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    VisibilityPicker(
                        state.visibility,
                        { state.eventSink(TrainingZonesEvent.VisibilityChanged(it)) },
                        zones.approvesFollowers,
                        Modifier.fillMaxWidth(),
                        enabled = !state.savingVisibility,
                        options = state.visibilityOptions,
                    )
                }
            }
        }
        Column {
            AppSectionHeader(
                stringResource(Res.string.zones_sets_heading),
                help = stringResource(Res.string.zones_sets_help),
                gap = AppSectionHeaderGap,
            )
            AppStripCard {
                SetStrip(
                    zones.defaults,
                    open == DEFAULTS,
                    { toggle(DEFAULTS) },
                    onEdit = { state.eventSink(TrainingZonesEvent.EditDefaults) },
                )
                zones.sports.forEach { summary ->
                    val sport = summary.sport ?: return@forEach
                    AppStripDivider()
                    SetStrip(summary, open == sport, { toggle(sport) }, onEdit = { state.eventSink(TrainingZonesEvent.EditSport(sport)) })
                }
                if (zones.addableSports.isNotEmpty()) {
                    AppStripDivider()
                    AddSportRow(zones.addableSports, onAdd = { state.eventSink(TrainingZonesEvent.EditSport(it)) })
                }
            }
        }
        if (zones.hasHistory) {
            AppStripCard {
                AppListRow(
                    stringResource(Res.string.zones_history),
                    onClick = { state.eventSink(TrainingZonesEvent.History) },
                    placement = HighlightPlacement.Fill,
                    trailing = { PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                )
            }
        }
    }
}

private const val VISIBILITY = "visibility"
private const val DEFAULTS = "defaults"

/**
 * One set of zones as a strip: its name over its thresholds in brief. Open, every threshold it uses (a sport's own, or marked as the
 * default's), each kind of zone it offers with its bar and rows, then Edit.
 */
@Composable
private fun SetStrip(summary: ZoneSummary, isOpen: Boolean, onToggle: () -> Unit, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    AppSummaryStrip(
        title = TrainingZonesTexts.heading(summary).string(),
        summary = TrainingZonesTexts.summary(summary).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
    ) {
        Text(
            TrainingZonesTexts.help(summary).string(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { TrainingZonesTexts.thresholds(summary).forEach { ThresholdRow(it) } }
        if (summary.offers(ZoneKind.Speed)) ZoneKindBlock(summary, ZoneKind.Speed, summary.speedModel, summary.speedZones)
        ZoneKindBlock(summary, ZoneKind.HeartRate, summary.heartRateModel, summary.heartRateZones)
        if (summary.offers(ZoneKind.Power)) ZoneKindBlock(summary, ZoneKind.Power, summary.powerModel, summary.powerZones)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            AppTextButton(onClick = onEdit) { Text(stringResource(Res.string.action_edit)) }
        }
    }
}

/** One kind of zone in an open set: its heading with the model beside it, its bar, then its zones. */
@Composable
private fun ZoneKindBlock(summary: ZoneSummary, kind: ZoneKind, model: ZoneModel, zones: ImmutableList<Zone>?) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(ZoneTexts.heading(kind).string(), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text(
                ZoneTexts.model(model).string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        zones?.let { ZoneBarUi(it) }
        ZoneList(model, zones) { ZoneTexts.range(it, kind, summary.paceUnit).string() }
    }
}

/** "Threshold heart rate · 168 bpm"; "Not set" without a value, and "(default)" after one taken from the defaults. */
@Composable
private fun ThresholdRow(line: ZoneThresholdLine, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(line.label.string(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(
            line.value.string(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (line.muted) null else FontWeight.Medium,
            color = if (line.muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * The zones card's last row: Add a sport over what giving a sport its own zones means, opening a menu of the sports that could get them.
 * The help is the row's own line, inside the card, since it explains this one action.
 */
@Composable
private fun AddSportRow(addable: ImmutableList<String>, onAdd: (String) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth()
                .highlight(placement = HighlightPlacement.Fill)
                .clickable(role = Role.Button) { expanded = true }
                .highlightInset(placement = HighlightPlacement.Fill),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            // The plus stays beside its label, the help wrapping under it.
            verticalAlignment = Alignment.Top,
        ) {
            PlatformIcon(AppIcon.Add, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(Res.string.zones_add_sport),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    stringResource(Res.string.zones_sports_help),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val items =
            addable
                .map { sport ->
                    AppMenuItem(sportLabel(sport)) {
                        expanded = false
                        onAdd(sport)
                    }
                }
                .toImmutableList()
        AppMenu(expanded = expanded, onDismiss = { expanded = false }, items = items)
    }
}

@Composable internal fun paceUnitLabel(unit: PaceUnit): String = ZoneTexts.paceUnit(unit).string()
