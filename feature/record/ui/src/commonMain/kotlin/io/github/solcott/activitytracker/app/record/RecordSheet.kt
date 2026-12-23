package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MapSheetDetent
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppGpsStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.GpsGlyph
import io.github.solcott.activitytracker.app.ui.adaptive.isLargeText
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.location.GpsSignal
import kotlinx.collections.immutable.ImmutableList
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
                val segments = state.segments
                // Pulled up, the tiles carry these figures, and the Segments group the live card and those done.
                if (detent == MapSheetDetent.Full) {
                    Timer(state)
                    Tiles(state)
                    HeartZones(state)
                    SegmentsGroup(segments)
                    Laps(state)
                } else {
                    val done = segments.justDone
                    val card = segments.current
                    if (done != null) {
                        // For a few seconds the segment's time leads, over the smaller time.
                        SegmentDoneCard(done)
                        Timer(state, small = true)
                    } else if (card != null) {
                        // The segment card takes the figures' place, and the time makes room for it.
                        Timer(state, label = RecordTexts.timeWithDistance(state, units).string(), small = true)
                        SegmentCard(card)
                    } else {
                        Timer(state)
                        Figures(RecordTexts.stats(state, units).toImmutableList())
                    }
                }
            }
        }
    }
}

/**
 * The sheet's figures, three to a row, or two at large text sizes so a value keeps its unit. Each is the value over its label (DESIGN.md
 * "Stat Block").
 */
@Composable
internal fun Figures(figures: ImmutableList<LabeledText>, modifier: Modifier = Modifier) {
    val perRow = if (isLargeText()) 2 else figures.size.coerceAtLeast(1)
    FlexBox(
        modifier.fillMaxWidth(),
        config = {
            wrap(FlexWrap.Wrap)
            maxItemsInEachLine(perRow)
            columnGap(16.dp)
            rowGap(12.dp)
        },
    ) {
        // Each an equal share of its line.
        val share = Modifier.flex {
            basis(0.dp)
            grow(1f)
        }
        figures.forEach { AppStat(it.value.string(), it.label.string(), share) }
        // Keeps the last row's figures the width of the ones above.
        repeat((perRow - figures.size % perRow) % perRow) { Spacer(share) }
    }
}

/**
 * Said in words in the sheet: paused, the signal turning weak or lost (lost in an error banner with the slashed glyph), a recording offered
 * back, a save that failed, a photo just taken.
 */
@Composable
internal fun Notices(state: RecordState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        RecordTexts.pausedNotice(state)?.let {
            Text(
                it.string(),
                Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        RecordTexts.signalNotice(state)?.let {
            if (state.signal == GpsSignal.Lost) {
                LostBanner(it.string())
            } else {
                Text(
                    it.string(),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        RecordTexts.heartNotice(state)?.let { HeartLostNotice(it.string()) }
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

/** The lost fix said in an error banner, the slashed glyph leading. */
@Composable
private fun LostBanner(text: String) {
    AppBanner(
        AppBannerTone.Error,
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        // The words say it; the pill names the glyph already.
        leading = { AppGpsStatus(GpsGlyph.Lost, Modifier.clearAndSetSemantics {}) },
    ) {
        Text(text)
    }
}

/** The 60sp time over its label, muted while paused; [small], 44sp, while a segment card shares the sheet. */
@Composable
internal fun Timer(state: RecordState, label: String = RecordTexts.timeLabel.string(), small: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Text(
            RecordTexts.elapsed(state).string(),
            style = MaterialTheme.typography.displayLarge.copy(fontSize = if (small) 44.sp else 60.sp),
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = if (state.phase == RecordPhase.Paused) MaterialTheme.colorScheme.onSurfaceVariant else Color.Unspecified,
        )
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Before Start: what it needs, said first so it shows over the controls (location access, or a fix it waits for); then the athlete's recent
 * sports as a few chips, with More sports opening the full picker.
 */
@Composable
internal fun ReadySheet(state: RecordState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        RecordTexts.readyNotice(state)?.let { notice ->
            Text(
                notice.string(),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
                // Location access is the athlete's to give, so it's asked for in full ink; a fix comes by itself.
                color = if (state.hasPermission) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
        }
        RecentSportChips(state.type, RecordTexts.moreSports.string(), enabled = RecordTexts.typeChangeable(state))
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
        Figures(RecordTexts.finishSummary(state, units).toImmutableList())
        RecordTexts.photosTaken(state)?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium) }
        state.trim?.let { TrimOfferRow(it, onClick = { state.eventSink(RecordEvent.Trim) }, enabled = !state.saving) }
        // A save refused for a permission the session lacks offers Sign in again; any other failure is the error's text.
        state.signInAgainNotice?.let { SignInAgainNoticeUi(it, { state.eventSink(RecordEvent.SignInAgain) }) }
            ?: state.error?.let { ErrorText(it) }
    }
}

/** Six tiles, each choosing its figure from a menu, kept per sport on the device. */
@Composable
internal fun Tiles(state: RecordState) {
    val units = LocalUnitSystem.current
    FlexBox(
        config = {
            wrap(FlexWrap.Wrap)
            maxItemsInEachLine(2)
            gap(TILE_GAP)
        },
    ) {
        state.tiles.forEachIndexed { index, tile ->
            var choosing by remember { mutableStateOf(false) }
            val figure = RecordTexts.tile(tile.kind, state, units)
            Box(
                Modifier.flex {
                    basis(0.dp)
                    grow(1f)
                },
            ) {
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
        AppStripRows(state.laps) { _, lap ->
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
                        Text(RecordTexts.lapLabel.string())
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
        AppButton(onClick = { send(control.action) }, enabled = enabled, modifier = modifier) { Text(control.label.string()) }
    } else {
        AppSecondaryButton(onClick = { send(control.action) }, enabled = enabled, modifier = modifier) { Text(control.label.string()) }
    }
}
