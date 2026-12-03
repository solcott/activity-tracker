package io.github.solcott.activitytracker.app.trim

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppRepeatIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.trim_confirm_title
import io.github.solcott.activitytracker.composeApp.resources.trim_end
import io.github.solcott.activitytracker.composeApp.resources.trim_exact_earlier
import io.github.solcott.activitytracker.composeApp.resources.trim_exact_invalid
import io.github.solcott.activitytracker.composeApp.resources.trim_exact_later
import io.github.solcott.activitytracker.composeApp.resources.trim_exact_set
import io.github.solcott.activitytracker.composeApp.resources.trim_not_sent
import io.github.solcott.activitytracker.composeApp.resources.trim_save
import io.github.solcott.activitytracker.composeApp.resources.trim_start
import io.github.solcott.activitytracker.composeApp.resources.trim_suggest_apply
import io.github.solcott.activitytracker.composeApp.resources.trim_suggest_title
import io.github.solcott.activitytracker.composeApp.resources.trim_suggest_undo
import io.github.solcott.activitytracker.composeApp.resources.trim_title
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * The trim screen (feed/activity-trim): the map previewing the cut over a profile with two handles, the readouts of each end, the cut and
 * the totals before and after. One column on narrow windows; on wide ones the map fills the left and the rest sits in a panel beside it.
 */
@CircuitInject(TrimScreen::class, SessionScope::class)
@Composable
fun TrimUi(state: TrimState, modifier: Modifier = Modifier) {
    WithWindowWidth(modifier) { width ->
        // Wide: the map fills the left, and the bar tops the panel beside it.
        val wide = width == WindowWidth.Expanded && state.editor?.polyline != null
        AppScaffold(
            topBar = { AppTopBar(title = stringResource(Res.string.trim_title), onBack = { state.eventSink(TrimEvent.Back) }) },
            bottomBar = { state.editor?.takeIf { !state.notSent && !wide }?.let { TrimBar(state, it, inPane = false) } },
        ) { padding ->
            ContentStateLayout(state.content, UiError.Kind.LoadTrim, { state.eventSink(TrimEvent.Retry) }, contentPadding = padding) {
                val editor = state.editor
                when {
                    state.notSent -> NotSent(padding)
                    editor != null -> Editor(state, editor, padding, wide)
                }
            }
        }
    }
    state.exact?.let { exact -> state.editor?.let { ExactSheet(exact, it, state.eventSink) } }
    if (state.confirming) {
        state.editor?.let { editor ->
            AppAlertDialog(
                title = stringResource(Res.string.trim_confirm_title),
                message = TrimTexts.confirm(editor).string(),
                actions =
                    persistentListOf(
                        AppDialogAction(stringResource(Res.string.trim_save), destructive = true) { state.eventSink(TrimEvent.Confirm) },
                    ),
                cancelLabel = stringResource(Res.string.action_cancel),
                onDismiss = { state.eventSink(TrimEvent.CancelConfirm) },
            )
        }
    }
}

/** What the cut removes ("Removes 6:00 · 3.26 km and your Ridgeline Climb effort"), beside the one filled Trim. */
@Composable
private fun TrimBar(state: TrimState, editor: TrimEditor, inPane: Boolean) {
    AppSaveBar(
        title = TrimTexts.cutSummary(editor, LocalUnitSystem.current).string(),
        line = null,
        saveLabel = state.saveLabel.string(),
        onSave = { state.eventSink(TrimEvent.Save) },
        enabled = state.canSave,
        inPane = inPane,
    )
}

@Composable
private fun NotSent(padding: PaddingValues) {
    Text(
        stringResource(Res.string.trim_not_sent),
        Modifier.fillMaxWidth().padding(padding).padding(24.dp),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun Editor(state: TrimState, editor: TrimEditor, padding: PaddingValues, wide: Boolean) {
    val polyline = editor.polyline
    if (wide && polyline != null) {
        Row(Modifier.fillMaxSize().padding(padding)) {
            ActivityMap(
                polyline,
                Modifier.weight(1f).fillMaxHeight(),
                height = 2000.dp,
                highlight = editor.kept,
                interactive = true,
                cut = editor.kept != null,
            )
            Column(
                Modifier.width(PANEL_WIDTH).fillMaxHeight().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(CARD_GAP),
            ) {
                TrimBar(state, editor, inPane = true)
                TotalsTile(editor)
                Panel(state, editor)
            }
        }
    } else {
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
            editor.polyline?.let { MapCard(it, editor) }
            Panel(state, editor)
        }
    }
}

/** The map in a card, with the totals before and after in a tile over its foot. */
@Composable
private fun MapCard(polyline: String, editor: TrimEditor) {
    AppCard(Modifier.fillMaxWidth()) {
        Box {
            ActivityMap(polyline, highlight = editor.kept, cut = editor.kept != null)
            TotalsTile(editor, Modifier.align(Alignment.BottomStart).padding(12.dp))
        }
    }
}

/** "32.40 → 29.14 km": the distance, or the elapsed time, before and after the cut. */
@Composable
private fun TotalsTile(editor: TrimEditor, modifier: Modifier = Modifier) {
    Surface(modifier, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surface.copy(alpha = TILE_ALPHA)) {
        Text(
            TrimTexts.beforeAfter(editor, LocalUnitSystem.current).string(),
            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** The profile with its handles, the readouts, the suggestion, the totals and the notes. */
@Composable
private fun Panel(state: TrimState, editor: TrimEditor) {
    val units = LocalUnitSystem.current
    val sink = state.eventSink
    ProfileCard(state, editor)
    // The two ends side by side, each a tile of its own.
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(CARD_GAP)) {
        listOf(true, false).forEach { start ->
            AppCard(Modifier.weight(1f).fillMaxHeight()) {
                End(editor, start = start, enabled = !state.saving, sink, Modifier.fillMaxWidth().padding(12.dp))
            }
        }
    }
    editor.suggestion?.let { suggestion ->
        TrimTexts.suggestion(suggestion, units)?.let { text ->
            AppBanner(
                AppBannerTone.Info,
                action = {
                    if (editor.suggestionApplied) {
                        AppTextButton(onClick = { sink(TrimEvent.Reset) }) { Text(stringResource(Res.string.trim_suggest_undo)) }
                    } else {
                        AppTextButton(onClick = { sink(TrimEvent.ApplySuggestion) }) { Text(stringResource(Res.string.trim_suggest_apply)) }
                    }
                },
            ) {
                Text(stringResource(Res.string.trim_suggest_title), style = MaterialTheme.typography.titleSmall)
                Text(text.string())
            }
        }
    }
    AppCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TrimTexts.totals(editor, units).forEach { TotalRow(it) }
        }
    }
    TrimTexts.effortNotes(editor).forEach {
        Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
    state.error?.let { ErrorText(it) }
}

/** One end: its readout, which opens its exact value, over the buttons that nudge it earlier or later. */
@Composable
private fun End(editor: TrimEditor, start: Boolean, enabled: Boolean, sink: (TrimEvent) -> Unit, modifier: Modifier = Modifier) {
    val units = LocalUnitSystem.current
    Column(modifier, horizontalAlignment = if (start) Alignment.Start else Alignment.End) {
        Readout(editor, start, onClick = { sink(TrimEvent.EditExact(start, units)) })
        // The icons' own edges line up with the readout's text, past the buttons' touch padding.
        Row(Modifier.offset(x = if (start) -NUDGE_INSET else NUDGE_INSET)) {
            listOf(false, true).forEach { later ->
                AppRepeatIconButton(
                    if (later) AppIcon.Chevron else AppIcon.ChevronBack,
                    TrimTexts.nudgeLabel(start, later).string(),
                    onStep = { sink(TrimEvent.Nudge(start, later, it, units)) },
                    enabled = enabled,
                )
            }
        }
    }
}

/** One end's readout: where it lands, its clock time and what it cuts; a tap opens its exact value. */
@Composable
private fun Readout(editor: TrimEditor, start: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val units = LocalUnitSystem.current
    Column(
        modifier.highlight(placement = HighlightPlacement.Bleed).clickable(role = Role.Button, onClick = onClick).highlightInset(),
        horizontalAlignment = if (start) Alignment.Start else Alignment.End,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(stringResource(if (start) Res.string.trim_start else Res.string.trim_end), style = MaterialTheme.typography.labelMedium)
        Text(TrimTexts.position(editor, start, units).string(), style = MaterialTheme.typography.titleMedium)
        Text(TrimTexts.clock(editor, start).string(), style = MaterialTheme.typography.bodySmall)
        Text(
            TrimTexts.cut(editor, start, units).string(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TotalRow(row: TrimTotalRow) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(row.label.string(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Column(horizontalAlignment = Alignment.End) {
            Text(row.value.string(), style = MaterialTheme.typography.titleMedium)
            row.was?.let {
                Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The exact value of one end: typed, or stepped earlier or later. */
@Composable
private fun ExactSheet(exact: TrimExactValue, editor: TrimEditor, sink: (TrimEvent) -> Unit) {
    val units = LocalUnitSystem.current
    AppBottomSheet(onDismiss = { sink(TrimEvent.CancelExact) }, sheetState = rememberAppSheetState()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppSheetHeader(
                title = stringResource(if (exact.start) Res.string.trim_start else Res.string.trim_end),
                cancelLabel = stringResource(Res.string.action_cancel),
                onCancel = { sink(TrimEvent.CancelExact) },
                confirmLabel = stringResource(Res.string.trim_exact_set),
                onConfirm = { sink(TrimEvent.ApplyExact(units)) },
            )
            AppTextField(
                exact.field,
                Modifier.fillMaxWidth(),
                label = TrimTexts.exactLabel(editor, units).string(),
                isError = exact.invalid,
                supportingText = if (exact.invalid) stringResource(Res.string.trim_exact_invalid) else null,
                lineLimits = TextFieldLineLimits.SingleLine,
                onKeyboardAction = { sink(TrimEvent.ApplyExact(units)) },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppSecondaryButton(onClick = { sink(TrimEvent.StepExact(later = false, units)) }, Modifier.weight(1f)) {
                    Text(stringResource(Res.string.trim_exact_earlier))
                }
                AppSecondaryButton(onClick = { sink(TrimEvent.StepExact(later = true, units)) }, Modifier.weight(1f)) {
                    Text(stringResource(Res.string.trim_exact_later))
                }
            }
        }
    }
}

private val PANEL_WIDTH = 400.dp
private val CARD_GAP = 12.dp
private const val TILE_ALPHA = 0.92f

/** The space between an icon button's edge and its icon. */
private val NUDGE_INSET = 12.dp
