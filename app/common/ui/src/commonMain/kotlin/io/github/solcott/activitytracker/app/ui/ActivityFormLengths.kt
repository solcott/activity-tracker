package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.LengthCheck
import io.github.solcott.activitytracker.app.record.LengthsEvent
import io.github.solcott.activitytracker.app.record.LengthsField
import io.github.solcott.activitytracker.app.record.LengthsSheet
import io.github.solcott.activitytracker.app.record.LengthsTexts
import io.github.solcott.activitytracker.app.record.PoolTexts
import io.github.solcott.activitytracker.app.record.StrokeChoice
import io.github.solcott.activitytracker.app.ui.adaptive.AppFormSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppVerticalScrollbar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.flushEnd
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.app.ui.adaptive.isLargeText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.action_done
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * A recorded swim's lengths as a strip of the activity form (feed/length-editor): closed, "62 × 25 m · 2 to check"; open, its pool, what
 * looks miscounted with the button that puts each right, a row opening the sheet of every length, and what they come to. Lengths that
 * couldn't be loaded say so, and the strip doesn't open. The sheet shows over the form while the field has one.
 */
@Composable
fun ActivityFormLengthsStrip(field: LengthsField, isOpen: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val send = field.eventSink
    AppSummaryStrip(
        LengthsTexts.title.string(),
        LengthsTexts.summary(field).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
        rowModifier = Modifier.testTag(ActivityFormLengthsTags.STRIP),
        opens = !field.unreadable,
        summaryMaxLines = if (field.unreadable) Int.MAX_VALUE else 2,
    ) {
        StripHeading(LengthsTexts.pool)
        PoolChoices(field.pool, enabled)
        if (field.pool.typesOther) OtherPool(field.pool, enabled)
        if (field.shownChecks.isNotEmpty()) Checks(field.shownChecks, enabled, send)
        AppListRow(
            LengthsTexts.all(field).string(),
            Modifier.testTag(ActivityFormLengthsTags.ALL),
            summary = LengthsTexts.allSummary.string(),
            onClick = { send(LengthsEvent.OpenSheet) },
            enabled = enabled,
            placement = HighlightPlacement.Bleed,
            trailing = { PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        )
        PoolTexts.sum(field.pool)?.let { QuietLine(it) }
        LengthsTexts.recorded(field)?.let { recorded ->
            RecordedLine(recorded, LengthsTexts.restoreSpoken, ActivityFormLengthsTags.RESTORE, enabled, inset = 0.dp) {
                send(LengthsEvent.Restore)
            }
        }
    }
    field.sheet?.let { sheet -> AppFormSheet(onDismiss = { send(LengthsEvent.Cancel) }) { wide -> LengthsSheetContent(sheet, wide, send) } }
}

/** What looks miscounted: each place, why, and the button that puts it right. */
@Composable
private fun Checks(checks: ImmutableList<LengthCheck>, enabled: Boolean, send: (LengthsEvent) -> Unit) {
    Column {
        StripHeading(LengthsTexts.checkThese)
        checks.forEachIndexed { index, check ->
            if (index > 0) AppStripDivider()
            CheckRow(check, enabled, send)
        }
    }
}

@Composable
private fun CheckRow(check: LengthCheck, enabled: Boolean, send: (LengthsEvent) -> Unit) {
    val text =
        @Composable { place: Modifier ->
            Column(place) {
                Text(check.title.string(), style = MaterialTheme.typography.bodyLarge)
                Text(check.reason.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    if (isLargeText()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            text(Modifier)
            FixButton(check, enabled, send, Modifier.flushStart())
        }
    } else {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            text(Modifier.weight(1f))
            FixButton(check, enabled, send, Modifier.flushEnd())
        }
    }
}

@Composable
private fun FixButton(check: LengthCheck, enabled: Boolean, send: (LengthsEvent) -> Unit, modifier: Modifier = Modifier) {
    val spoken = check.spokenAction.string()
    AppTextButton(
        onClick = { send(check.event) },
        modifier.testTag(ActivityFormLengthsTags.CHECK).semantics { contentDescription = spoken },
        enabled = enabled,
    ) {
        Text(check.action.string())
    }
}

/**
 * Every length and rest of the swim (feed/length-editor): the header, what the lengths come to, the list, and at its foot Select several
 * or, while selecting, how many are and the stroke to give them. [wide] keeps the dialog one height as rows open.
 */
@Composable
fun LengthsSheetContent(sheet: LengthsSheet, wide: Boolean, send: (LengthsEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.testTag(ActivityFormLengthsTags.SHEET).then(if (wide) Modifier.height(SHEET_HEIGHT) else Modifier.fillMaxHeight())) {
        AppSheetHeader(
            title = LengthsTexts.title.string(),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = { send(LengthsEvent.Cancel) },
            confirmLabel = stringResource(Res.string.action_done),
            onConfirm = { send(LengthsEvent.Confirm) },
        )
        PoolTexts.sum(sheet.pool)?.let {
            Box(Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                QuietLine(it)
            }
        }
        AppStripDivider()
        val list = rememberLazyListState()
        Box(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxWidth().testTag(ActivityFormLengthsTags.LIST), list) {
                // By place, so a row stays where it is while the ones after it are numbered again.
                items(sheet.rows, key = { it.index }, contentType = { it.number != null }) { line ->
                    Column(Modifier.padding(horizontal = 24.dp)) {
                        LengthRow(line, sheet, send)
                        AppStripDivider()
                    }
                }
            }
            AppVerticalScrollbar(list, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
        AppStripDivider()
        SheetFoot(sheet, send)
    }
}

@Composable
private fun SheetFoot(sheet: LengthsSheet, send: (LengthsEvent) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (sheet.selecting) {
            Text(
                sheet.selectedText.string(),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
            )
            ChangeStroke(sheet.strokes, send, Modifier.flushStart())
        } else {
            QuietLine(LengthsTexts.splitNote)
        }
        AppTextButton(
            onClick = { send(LengthsEvent.SelectSeveral(!sheet.selecting)) },
            Modifier.flushStart().testTag(ActivityFormLengthsTags.SELECT_SEVERAL),
        ) {
            Text((if (sheet.selecting) LengthsTexts.stopSelecting else LengthsTexts.selectSeveral).string())
        }
    }
}

/** The strokes to give the opened length or those selected, in a menu; off while none are. */
@Composable
internal fun ChangeStroke(strokes: ImmutableList<StrokeChoice>, send: (LengthsEvent) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        AppTextButton(onClick = { open = true }, Modifier.testTag(ActivityFormLengthsTags.CHANGE_STROKE), enabled = strokes.isNotEmpty()) {
            Text(LengthsTexts.changeStroke.string())
        }
        val items = strokes.map { AppMenuItem(it.name.string(), onClick = { send(it.pick) }, checked = it.selected) }.toImmutableList()
        AppMenu(expanded = open, onDismiss = { open = false }, items = items)
    }
}

private val SHEET_HEIGHT = 640.dp
