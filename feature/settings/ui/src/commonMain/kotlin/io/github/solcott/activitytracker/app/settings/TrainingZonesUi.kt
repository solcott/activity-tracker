package io.github.solcott.activitytracker.app.settings

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.AudienceMark
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.TopBarScreen
import io.github.solcott.activitytracker.app.ui.VisibilityPicker
import io.github.solcott.activitytracker.app.ui.adaptive.AppAddRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.LocalPageBleed
import io.github.solcott.activitytracker.app.ui.adaptive.LocalPaneHeader
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PaneHeader
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.StripMotion
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.flushEnd
import io.github.solcott.activitytracker.app.ui.adaptive.outdent
import io.github.solcott.activitytracker.app.ui.adaptive.scrollbarCover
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
    TopBarScreen(stringResource(Res.string.zones_title), { state.eventSink(TrainingZonesEvent.Back) }, modifier) { padding ->
        val retry = { state.eventSink(TrainingZonesEvent.Retry) }
        ContentStateLayout(state.content, UiError.Kind.LoadProfile, retry, contentPadding = padding) { zones ->
            WithZoneBleed {
                val scroll = rememberScrollState()
                val covered = scrollbarCover(scroll)
                ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(16.dp), state = scroll) {
                    RefreshStatus(state.content, UiError.Kind.LoadProfile, retry)
                    if (state.saveWaiting) SaveWaitingNote()
                    state.error?.let { ErrorText(it) }
                    if (zones != null) Zones(state, zones, covered)
                }
            }
        }
    }
}

/**
 * Lets the zones' blocks run edge to edge where the page fills a phone's width ([pageBleed]); in a pane beside Settings' list, or from
 * 600dp, they are as wide as their group.
 */
@Composable
private fun WithZoneBleed(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val inPane = LocalPaneHeader.current != PaneHeader.None
    val given = LocalPageBleed.current
    WithWindowWidth(modifier) { width ->
        val bleed = given ?: if (width == WindowWidth.Compact && !inPane) PageRhythm.Gutter else 0.dp
        CompositionLocalProvider(LocalPageBleed provides bleed, content = content)
    }
}

/**
 * Who sees the zones, then the defaults and each sport folded to strips in one group with Add a sport as its last row, then the history.
 * One strip is open at a time.
 */
@Composable
private fun Zones(
    state: TrainingZonesState,
    zones: TrainingZones,
    covered: Dp,
    modifier: Modifier = Modifier,
) {
    // The open strip: a sport's token, DEFAULTS, VISIBILITY, or none; kept across a rotation.
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val toggle = { key: String -> open = if (open == key) null else key }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (zones.hasZones) {
            SettingsGroup(null, first = true) {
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
        SettingsGroup(
            stringResource(Res.string.zones_sets_heading),
            first = !zones.hasZones,
            help = stringResource(Res.string.zones_sets_help),
        ) {
            SetStrip(
                zones.defaults,
                open == DEFAULTS,
                covered,
                { toggle(DEFAULTS) },
                onEdit = { state.eventSink(TrainingZonesEvent.EditDefaults) },
            )
            zones.sports.forEachIndexed { index, summary ->
                val sport = summary.sport ?: return@forEachIndexed
                SetBoundary(zones.sports.getOrNull(index - 1) ?: zones.defaults, open)
                SetStrip(
                    summary,
                    open == sport,
                    covered,
                    { toggle(sport) },
                    onEdit = { state.eventSink(TrainingZonesEvent.EditSport(sport)) },
                )
            }
            if (zones.addableSports.isNotEmpty()) {
                SetBoundary(zones.sports.lastOrNull() ?: zones.defaults, open)
                AddSportRow(zones.addableSports, onAdd = { state.eventSink(TrainingZonesEvent.EditSport(it)) })
            }
        }
        if (zones.hasHistory) {
            SettingsGroup(null) {
                AppListRow(
                    stringResource(Res.string.zones_history),
                    onClick = { state.eventSink(TrainingZonesEvent.History) },
                    placement = HighlightPlacement.Row,
                    trailing = { PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                )
            }
        }
    }
}

private const val VISIBILITY = "visibility"
private const val DEFAULTS = "defaults"

/**
 * One set of zones as a strip: its name over its thresholds in brief, over its zones as colour blocks while closed, or what it needs to
 * have them. Open, every threshold it uses (a sport's own, or marked as the default's), each kind of zone it offers with its bar and rows,
 * then Edit.
 */
@Composable
private fun SetStrip(
    summary: ZoneSummary,
    isOpen: Boolean,
    covered: Dp,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AppSummaryStrip(
        title = TrainingZonesTexts.heading(summary).string(),
        summary = TrainingZonesTexts.summary(summary).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
        whileClosed = { ClosedZones(summary, covered) },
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
            AppTextButton(onClick = onEdit, Modifier.flushEnd()) { Text(stringResource(Res.string.action_edit)) }
        }
    }
}

/**
 * What stands between the set [above] and what follows it: the strips' hairline, or, after a closed set's blocks, space alone, so the next
 * name reads with its own blocks.
 */
@Composable
private fun SetBoundary(above: ZoneSummary, open: String?, modifier: Modifier = Modifier) {
    // Grows and shrinks with the strips, so what follows doesn't jump as the set above opens.
    Box(modifier.fillMaxWidth().animateContentSize(StripMotion.size)) {
        if (above.bandKind == null || open == (above.sport ?: DEFAULTS)) AppStripDivider() else Spacer(Modifier.height(12.dp))
    }
}

/** What a closed set shows under its name: its zones of one kind as blocks, or, with none worked out, the threshold to enter. */
@Composable
private fun ClosedZones(summary: ZoneSummary, covered: Dp, modifier: Modifier = Modifier) {
    val kind = summary.bandKind
    val zones = kind?.let(summary::zones)
    if (kind != null && zones != null) {
        // Edge to edge, but up to the page's scrollbar rather than under it.
        val bleed = LocalPageBleed.current ?: 0.dp
        ZoneBlocks(zones, kind, summary.paceUnit, modifier.outdent(bleed, (bleed - covered).coerceAtLeast(0.dp)))
    } else {
        TrainingZonesTexts.bandMissing(summary)?.let {
            Text(
                it.string(),
                modifier.padding(bottom = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
 * The zones group's last row: Add a sport over what giving a sport its own zones means, opening a menu of the sports that could get them.
 * The help is the row's own line, since it explains this one action.
 */
@Composable
private fun AddSportRow(addable: ImmutableList<String>, onAdd: (String) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        AppAddRow(
            stringResource(Res.string.zones_add_sport),
            onClick = { expanded = true },
            help = stringResource(Res.string.zones_sports_help),
        )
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
