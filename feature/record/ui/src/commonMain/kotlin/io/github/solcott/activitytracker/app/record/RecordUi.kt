package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.subcircuit.SubCircuitContent
import io.github.solcott.activitytracker.app.sensors.SensorsOuterEvent
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ActivityForm
import io.github.solcott.activitytracker.app.ui.ActivityFormSport
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LiveMap
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MapSheetDetent
import io.github.solcott.activitytracker.app.ui.MapSheetLayout
import io.github.solcott.activitytracker.app.ui.activityTypeLabel
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppGpsStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppHeartStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppStatusPill
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.GpsGlyph
import io.github.solcott.activitytracker.app.ui.adaptive.HeartGlyph
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.rememberMapSheetState
import io.github.solcott.activitytracker.app.ui.rememberPhotoPicks
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_back
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.location.GpsSignal
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

@CircuitInject(RecordScreen::class, SessionScope::class)
@Composable
@NonRestartableComposable
fun RecordUi(state: RecordState, modifier: Modifier = Modifier) {
    RecordLayout(state, modifier)
}

/**
 * The recording screen (record/record-screen-layout; DESIGN.md "Live capture"): the map filling the screen with back, the sport and the
 * status floating over its top and Recenter and the camera on its edge, and the sheet over it at three heights, [sheet] at first, the
 * controls kept at its bottom. The Save step replaces it with the shared activity form.
 */
@Composable
fun RecordLayout(state: RecordState, modifier: Modifier = Modifier, sheet: MapSheetDetent = MapSheetDetent.Middle) {
    // Which start asked for access, so the answer starts it.
    var askedWithoutGps by remember { mutableStateOf(false) }
    val askPermission = rememberLocationPermissionRequest { state.eventSink(RecordEvent.PermissionResult(it, askedWithoutGps)) }
    val requestPermission = { withoutGps: Boolean ->
        askedWithoutGps = withoutGps
        askPermission()
    }
    var confirmingDiscard by remember { mutableStateOf(false) }
    val send: (RecordAction) -> Unit = { action ->
        when (action) {
            RecordAction.Start -> if (state.hasPermission) state.eventSink(RecordEvent.Start) else requestPermission(false)
            RecordAction.StartWithoutGps ->
                if (state.hasPermission) state.eventSink(RecordEvent.StartWithoutGps) else requestPermission(true)
            RecordAction.Pause -> state.eventSink(RecordEvent.Pause)
            RecordAction.Resume -> state.eventSink(RecordEvent.Resume)
            RecordAction.Finish -> state.eventSink(RecordEvent.Finish)
            RecordAction.SaveRide -> state.eventSink(RecordEvent.SaveRide)
            RecordAction.KeepGoing -> state.eventSink(RecordEvent.KeepGoing)
            RecordAction.Discard -> confirmingDiscard = true
            RecordAction.Save -> state.eventSink(RecordEvent.Save)
        }
    }
    if (state.phase == RecordPhase.Save) SaveStep(state, modifier) else LiveRecord(state, send, sheet, modifier)
    if (confirmingDiscard) {
        AppConfirmDialog(
            title = RecordTexts.label(RecordAction.Discard).string(),
            message = RecordTexts.discardConfirm.string(),
            confirmLabel = RecordTexts.label(RecordAction.Discard).string(),
            destructive = true,
            onConfirm = {
                confirmingDiscard = false
                state.eventSink(RecordEvent.Discard)
            },
            onDismiss = { confirmingDiscard = false },
        )
    }
}

@Composable
internal fun LiveRecord(state: RecordState, send: (RecordAction) -> Unit, initial: MapSheetDetent, modifier: Modifier = Modifier) {
    val sheetState = rememberMapSheetState(initial)
    var following by rememberSaveable { mutableStateOf(true) }
    val picks = rememberPhotoPicks(1) { photos -> photos.firstOrNull()?.let { state.eventSink(RecordEvent.PhotoTaken(it)) } }
    MapSheetLayout(
        map = { covered ->
            Box(Modifier.fillMaxSize()) {
                LiveMap(
                    state.route,
                    state.position,
                    state.photoMarks.map { it.at }.toImmutableList(),
                    following = following,
                    onPan = { following = false },
                    coveredBottom = covered,
                )
                TopRow(state, Modifier.align(Alignment.TopCenter))
                MapActions(
                    following = following,
                    onRecenter = { following = true },
                    camera = picks.take.takeIf { state.phase == RecordPhase.Recording || state.phase == RecordPhase.Paused },
                    state = state,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = covered + 16.dp),
                )
            }
        },
        sheet = { SheetContent(state, sheetState.detent) },
        modifier = modifier,
        state = sheetState,
        peekHeight = PEEK_HEIGHT,
        middleHeight = MIDDLE_HEIGHT,
        bottom = { Controls(state, sheetState.detent, send) },
    )
    SensorsSheetHost(state)
}

/** The Sensors sheet the pill opens (record/sensors), over Record until Done or a swipe down closes it. */
@Composable
private fun SensorsSheetHost(state: RecordState) {
    val screen = state.sensorsSheet ?: return
    val close = { state.eventSink(RecordEvent.CloseSensors) }
    AppBottomSheet(onDismiss = close, sheetState = rememberAppSheetState()) {
        SubCircuitContent(
            screen,
            outerEventSink = { event: SensorsOuterEvent ->
                when (event) {
                    SensorsOuterEvent.Closed -> close()
                }
            },
        )
    }
}

/** The pill's heart for the sensor's state. */
internal fun heartGlyphOf(status: HeartSensorStatus): HeartGlyph =
    when (status) {
        HeartSensorStatus.NotPaired -> HeartGlyph.NotPaired
        HeartSensorStatus.Connecting -> HeartGlyph.Connecting
        HeartSensorStatus.Connected -> HeartGlyph.Connected
        HeartSensorStatus.Lost -> HeartGlyph.Lost
    }

/** Back, the sport chip and the status pill floating over the map's top edge. */
@Composable
internal fun TopRow(state: RecordState, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            AppIconButton(
                AppIcon.Back,
                contentDescription = stringResource(Res.string.action_back),
                onClick = { state.eventSink(RecordEvent.Back) },
            )
        }
        if (state.phase != RecordPhase.Ready) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
                Text(
                    activityTypeLabel(state.type.selected),
                    Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        AppStatusPill(
            onClick = { state.eventSink(RecordEvent.OpenSensors) },
            label = RecordTexts.statusPill(state).string(),
            modifier = Modifier.testTag(RecordTags.STATUS),
        ) {
            AppGpsStatus(glyphOf(state.signal))
            AppHeartStatus(heartGlyphOf(state.heart.status), rate = RecordTexts.pillRate(state.heart)?.string())
        }
    }
}

/** Recenter (while the athlete has moved the map) and the camera, 48dp round on the map's trailing edge above the sheet. */
@Composable
internal fun MapActions(
    following: Boolean,
    onRecenter: () -> Unit,
    camera: (() -> Unit)?,
    state: RecordState,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!following) MapAction(AppIcon.Recenter, RecordTexts.recenter.string(), onRecenter)
        if (camera != null) {
            val label = (if (state.photosFull) RecordTexts.photosFull else RecordTexts.takePhoto).string()
            MapAction(AppIcon.Camera, label, camera, enabled = state.canTakePhoto)
        }
    }
}

@Composable
internal fun MapAction(icon: AppIcon, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    Surface(Modifier.size(MAP_ACTION), shape = CircleShape, color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
        Box(contentAlignment = Alignment.Center) { AppIconButton(icon, contentDescription = label, onClick = onClick, enabled = enabled) }
    }
}

/**
 * The Save step: the shared activity form for the recording (its map and figures, the photos taken on the way, and the sport, title and
 * description, gear and who sees it), Save in the bar; back returns to the Finish question.
 */
@Composable
internal fun SaveStep(state: RecordState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    val units = LocalUnitSystem.current
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection).testTag(RecordTags.SAVE_STEP),
        topBar = {
            AppTopBar(
                title = RecordTexts.saveStepTitle.string(),
                onBack = { state.eventSink(RecordEvent.Back) },
                scrollBehavior = scrollBehavior,
                actions = {
                    AppTextButton(onClick = { state.eventSink(RecordEvent.Save) }, enabled = state.enabled(RecordAction.Save)) {
                        Text(LabelText.save(state.saving).string())
                    }
                },
            )
        },
    ) { padding ->
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            state.error?.let { ErrorText(it) }
            ActivityForm(
                title = state.title,
                titlePlaceholder = null,
                details = state.details,
                sport = ActivityFormSport(LabelText.activityType(state.type.selected), locked = true, type = state.type.selected),
                figures = RecordTexts.finishSummary(state, units).toImmutableList(),
                map =
                    state.route?.let { route ->
                        {
                            LiveMap(
                                route,
                                position = null,
                                pins = state.photoMarks.map { it.at }.toImmutableList(),
                                following = false,
                                onPan = {},
                                modifier = Modifier.fillMaxWidth().height(SAVE_MAP_HEIGHT),
                            )
                        }
                    },
                gear = state.gear,
                visibility = state.visibility,
                enabled = !state.saving,
            )
            // A strap no gear is linked to yet, offered as gear as an import's devices are (gear/gear-sensors).
            NewDevicesForm(state.newDevices, enabled = !state.saving)
        }
    }
}

/** The glyph for [signal]. */
internal fun glyphOf(signal: GpsSignal): GpsGlyph =
    when (signal) {
        GpsSignal.Searching -> GpsGlyph.Searching
        GpsSignal.Weak -> GpsGlyph.Weak
        GpsSignal.Good -> GpsGlyph.Good
        GpsSignal.Lost -> GpsGlyph.Lost
    }

internal val PEEK_HEIGHT = 136.dp
internal val MIDDLE_HEIGHT = 380.dp
internal val CONTROL = 64.dp
internal val DOWN_CONTROL = 56.dp
internal val CONTROLS_SPACE = 112.dp
internal val MAP_ACTION = 48.dp
internal val TILE_GAP = 8.dp
internal val SAVE_MAP_HEIGHT = 200.dp
internal const val PHOTO_NOTICE_MILLIS = 4_000L
