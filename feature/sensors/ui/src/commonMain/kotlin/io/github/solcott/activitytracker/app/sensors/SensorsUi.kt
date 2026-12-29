package io.github.solcott.activitytracker.app.sensors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.subcircuit.SubCircuitInject
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_done
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/** Settings → Sensors (record/sensors): [SensorsBody] under the page's bar, with Back. */
@CircuitInject(SensorsScreen::class, SessionScope::class)
@Composable
fun SensorsUi(state: SensorsState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = SensorsTexts.title.string(),
                onBack = { state.eventSink(SensorsEvent.Close) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(BODY_GAP)) { SensorsBody(state) }
    }
}

/** Record's Sensors sheet: its title and Done over [SensorsBody]. */
@SubCircuitInject(SensorsSheet::class, SessionScope::class)
@Composable
fun SensorsSheetUi(state: SensorsState, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(SensorsTexts.title.string(), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            AppTextButton({ state.eventSink(SensorsEvent.Close) }) { Text(stringResource(Res.string.action_done)) }
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)),
            verticalArrangement = Arrangement.spacedBy(BODY_GAP),
        ) {
            SensorsBody(state)
        }
    }
}

/**
 * What the page and the sheet both show: a notice while Bluetooth is off or refused, then a group per kind (its paired sensor with its
 * state line and Forget, then the scan: its button, Looking with a spinner, the sensors heard nearest first, or nothing found with Look
 * again), then where pairings are kept.
 */
@Composable
private fun ColumnScope.SensorsBody(state: SensorsState) {
    state.notice?.let { notice ->
        val open = rememberOpenBluetoothSettings(notice)
        AppNotice(
            SensorsTexts.noticeTitle(notice).string(),
            SensorsTexts.noticeLine(notice).string(),
            action = open?.let { { AppSecondaryButton(it) { Text(SensorsTexts.openSettings.string()) } } },
        )
    }
    state.groups.forEachIndexed { index, group -> Group(state, group, first = index == 0 && state.notice == null) }
    AppSectionFooter(SensorsTexts.footer.string(), inset = 0.dp)
}

@Composable
private fun Group(state: SensorsState, group: SensorGroup, first: Boolean) {
    val look = { state.eventSink(SensorsEvent.Look(group.kind)) }
    val ask = rememberBluetoothRequest(onAnswer = look)
    val start = if (state.asksAccess) ask else look
    val top = if (first) 0.dp else PageRhythm.SectionGap - BODY_GAP
    AppGroup(title = SensorsTexts.kind(group.kind).string(), top = top, inset = 0.dp) {
        group.paired?.let { paired ->
            AppListRow(
                SensorsTexts.pairedName(group.kind, paired).string(),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                summary = SensorsTexts.pairedLine(paired).string(),
                placement = HighlightPlacement.Row,
                trailing = {
                    AppSecondaryButton({ state.eventSink(SensorsEvent.Forget(group.kind)) }) { Text(SensorsTexts.forget.string()) }
                },
            )
            AppStripDivider()
        }
        Scan(state, group, start)
    }
}

/** Between the blocks of the page's and the sheet's column. */
private val BODY_GAP = 12.dp

/** A kind's scan, in its group: what it heard, nearest first, each pairing on a tap, and how it stands. */
@Composable
private fun Scan(state: SensorsState, group: SensorGroup, start: () -> Unit) {
    group.found.forEach { found ->
        AppListRow(
            SensorsTexts.foundName(group.kind, found).string(),
            onClick = { state.eventSink(SensorsEvent.Choose(group.kind, found.identifier)) },
            placement = HighlightPlacement.Row,
        )
        AppStripDivider()
    }
    when (group.scan) {
        SensorScan.Looking ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppProgressIndicator(small = true)
                Text(SensorsTexts.looking(group.kind).string(), style = MaterialTheme.typography.bodyMedium)
            }
        SensorScan.Ended -> {
            if (group.found.isEmpty()) {
                Text(
                    SensorsTexts.nothingFound(group.kind).string(),
                    Modifier.padding(top = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            AppListRow(SensorsTexts.lookAgain.string(), onClick = start, enabled = state.canLook, placement = HighlightPlacement.Row)
        }
        SensorScan.Idle ->
            AppListRow(SensorsTexts.look(group).string(), onClick = start, enabled = state.canLook, placement = HighlightPlacement.Row)
    }
}
