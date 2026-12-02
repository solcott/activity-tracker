package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MapSheetDetent
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.location.GpsSignal
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

/** What the sheet holds at each height above its controls. */
@Composable
internal fun SheetContent(state: RecordState, detent: MapSheetDetent) {
    val units = LocalUnitSystem.current
    val tag =
        when (detent) {
            MapSheetDetent.Peek -> RecordTags.SHEET_DOWN
            MapSheetDetent.Middle -> RecordTags.SHEET_MIDDLE
            MapSheetDetent.Full -> RecordTags.SHEET_UP
        }
    Column(
        Modifier.fillMaxSize()
            .testTag(tag)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = CONTROLS_SPACE),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (detent == MapSheetDetent.Peek) return@Column
        Notices(state)
        when (state.phase) {
            RecordPhase.Ready -> ReadySheet(state)
            RecordPhase.Finishing -> FinishSheet(state)
            else -> {
                Timer(state)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    RecordTexts.stats(state, units).forEach { AppStat(it.value.string(), it.label.string(), Modifier.weight(1f)) }
                }
                if (detent == MapSheetDetent.Full) {
                    Tiles(state)
                    Laps(state)
                }
            }
        }
    }
}

/** Said in words in the sheet: the signal turning weak or lost, a recording offered back, a save that failed, a photo just taken. */
@Composable
internal fun Notices(state: RecordState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        RecordTexts.signalNotice(state)?.let {
            val lost = state.signal == GpsSignal.Lost
            Text(
                it.string(),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                color = if (lost) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.recovered) Text(RecordTexts.recovered.string(), style = MaterialTheme.typography.bodyMedium)
        if (state.saveFailed) Text(RecordTexts.saveFailed.string(), color = MaterialTheme.colorScheme.error)
        state.photoJustTaken?.let { id ->
            LaunchedEffect(id) {
                delay(PHOTO_NOTICE_MILLIS)
                state.eventSink(RecordEvent.PhotoNoticeShown)
            }
            Row(
                Modifier.fillMaxWidth().testTag(RecordTags.PHOTO_NOTICE).semantics { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(RecordTexts.photoTaken.string(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                AppTextButton(onClick = { state.eventSink(RecordEvent.UndoPhoto) }) { Text(RecordTexts.undo.string()) }
            }
        }
    }
}

/** The 60sp time over its label. */
@Composable
internal fun Timer(state: RecordState) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            RecordTexts.elapsed(state).string(),
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 60.sp),
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(
            RecordTexts.timeLabel.string(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Before Start: the sport as chips with the full picker one tap away, and while there's no fix, that Start waits for one. */
@Composable
internal fun ReadySheet(state: RecordState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ActivityTypePicker(state.type, enabled = RecordTexts.typeChangeable(state), outdoorOnly = true)
        if (state.signal.searching) {
            Text(
                RecordTexts.waitingForGps.string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!state.hasPermission) {
            Text(RecordTexts.locationOff.string(), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Finish asking: the time, distance and climb, photos taken, the trim offered, and a save that failed. */
@Composable
internal fun FinishSheet(state: RecordState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val units = LocalUnitSystem.current
        Text(
            RecordTexts.finishQuestion.string(),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            RecordTexts.finishSummary(state, units).forEach { AppStat(it.value.string(), it.label.string(), Modifier.weight(1f)) }
        }
        RecordTexts.photosTaken(state)?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium) }
        state.trim?.let { TrimOfferRow(it, onClick = { state.eventSink(RecordEvent.Trim) }, enabled = !state.saving) }
        state.error?.let { ErrorText(it) }
    }
}

/** Six tiles, each choosing its figure from a menu, kept per sport on the device. */
@Composable
internal fun Tiles(state: RecordState) {
    val units = LocalUnitSystem.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(TILE_GAP),
        verticalArrangement = Arrangement.spacedBy(TILE_GAP),
        maxItemsInEachRow = 2,
    ) {
        state.tiles.forEachIndexed { index, tile ->
            var choosing by remember { mutableStateOf(false) }
            val figure = RecordTexts.tile(tile.kind, state, units)
            Box(Modifier.weight(1f)) {
                AppCard(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) {
                    AppStat(figure.value.string(), figure.label.string(), Modifier.padding(12.dp))
                }
                AppMenu(
                    expanded = choosing,
                    onDismiss = { choosing = false },
                    items =
                        RecordTexts.tileChoices
                            .map { choice ->
                                AppMenuItem(
                                    RecordTexts.tileLabel(choice.kind, state.type.selected.sport).string(),
                                    checked = choice.kind == tile.kind,
                                ) {
                                    state.eventSink(RecordEvent.ChooseTile(index, choice.kind))
                                }
                            }
                            .toImmutableList(),
                )
            }
        }
    }
}

/** The laps, newest first, with the current one marked. */
@Composable
internal fun Laps(state: RecordState) {
    if (state.laps.isEmpty()) return
    val units = LocalUnitSystem.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(RecordTexts.lapsTitle.string(), style = MaterialTheme.typography.titleSmall)
        state.laps.forEachIndexed { index, lap ->
            if (index > 0) AppStripDivider()
            val text = RecordTexts.lap(lap, units)
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text.label.string(),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (lap.current) FontWeight.SemiBold else FontWeight.Normal,
                )
                Text(text.value.string(), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/**
 * The controls kept at the sheet's bottom: pulled down, the time and distance with the main control; otherwise every control for the phase
 * as 64dp pills, the main one filled, with Lap first while recording and the sheet is up.
 */
@Composable
internal fun Controls(state: RecordState, detent: MapSheetDetent, send: (RecordAction) -> Unit) {
    val units = LocalUnitSystem.current
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp),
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
                    Text(RecordTexts.lapLabel.string())
                }
            }
            RecordTexts.controls(state).forEach { Control(it, state, send, Modifier.height(CONTROL).weight(1f)) }
        }
    }
}

@Composable
internal fun Control(control: RecordControl, state: RecordState, send: (RecordAction) -> Unit, modifier: Modifier = Modifier) {
    val enabled = state.enabled(control.action)
    if (control.filled) {
        AppButton(onClick = { send(control.action) }, enabled = enabled, modifier = modifier) { Text(control.label.string()) }
    } else {
        AppSecondaryButton(onClick = { send(control.action) }, enabled = enabled, modifier = modifier) { Text(control.label.string()) }
    }
}
