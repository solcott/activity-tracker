@file:Suppress("MatchingDeclarationName") // ActivityFormDiveStrip; the tags are only its.

package io.github.solcott.activitytracker.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.DiveEvent
import io.github.solcott.activitytracker.app.record.DiveField
import io.github.solcott.activitytracker.app.record.DiveFigure
import io.github.solcott.activitytracker.app.record.DiveTexts
import io.github.solcott.activitytracker.app.record.EntryFigureField
import io.github.solcott.activitytracker.app.record.TankSheet
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoice
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceList
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppDestructiveButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppFormSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.StripMotion
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/** The Dive strip's test tags (feed/dive-editor). */
object ActivityFormDiveTags {
    const val STRIP = "activity_form_dive"
    const val MORE = "activity_form_dive_more"
    const val TANK = "activity_form_dive_tank"
    const val ADD_TANK = "activity_form_dive_add_tank"
    const val SHEET = "activity_form_dive_sheet"
    const val REMOVE = "activity_form_dive_remove"
    const val RESTORE_GAS = "activity_form_dive_restore_gas"
    const val RESTORE_SIZE = "activity_form_dive_restore_size"
    const val PRESSURES = "activity_form_dive_pressures"
    const val KEPT = "activity_form_dive_kept"

    fun restore(figure: DiveFigure): String = "activity_form_dive_restore_${figure.name}"

    fun figure(figure: DiveFigure): String = "activity_form_dive_${figure.name}"
}

/**
 * A dive's figures as a strip of the activity form (feed/dive-editor): closed, "30.2 m · 26° · 2 tanks"; open, the common figures, the rest
 * under More dive figures, a row per tank opening its sheet, then the air use they give. A recorded dive has only the figures its computer
 * left out or was set for, and says which stay. The sheet shows over the form while the field has one.
 */
@Composable
fun ActivityFormDiveStrip(field: DiveField, isOpen: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val send = field.eventSink
    AppSummaryStrip(
        DiveTexts.title.string(),
        DiveTexts.summary(field).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
        rowModifier = Modifier.testTag(ActivityFormDiveTags.STRIP),
    ) {
        if (field.groupsMore) TypedFigures(field, enabled) else RecordedFigures(field, enabled)
        if (field.offersTanks) Tanks(field, enabled)
        DiveTexts.kept(field)?.let { QuietLine(it, Modifier.testTag(ActivityFormDiveTags.KEPT)) }
    }
    field.sheet?.let { sheet -> AppFormSheet(onDismiss = { send(DiveEvent.Cancel) }) { TankSheetContent(sheet, send) } }
}

/** A typed dive's figures, the less common ones under More dive figures. */
@Composable
private fun TypedFigures(field: DiveField, enabled: Boolean, modifier: Modifier = Modifier) {
    val send = field.eventSink
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ENTRY_GAP)) {
        EntryGrid(MAIN.map { diveCell(it, field, enabled) }.toImmutableList())
        AppTextButton(
            onClick = { send(DiveEvent.MoreChanged(!field.moreOpen)) },
            Modifier.flushStart().testTag(ActivityFormDiveTags.MORE),
            enabled = enabled,
        ) {
            Text((if (field.moreOpen) DiveTexts.less else DiveTexts.more).string())
        }
        AnimatedVisibility(visible = field.moreOpen, enter = StripMotion.enter, exit = StripMotion.exit) {
            Column(verticalArrangement = Arrangement.spacedBy(ENTRY_GAP)) {
                EntryGrid(MORE.filter(field::offers).map { diveCell(it, field, enabled) }.toImmutableList())
                WaterChoices(field, enabled)
            }
        }
    }
}

/** A recorded dive's: what can be filled in or corrected, with what the computer said under a figure typed over it. */
@Composable
private fun RecordedFigures(field: DiveField, enabled: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ENTRY_GAP)) {
        EntryGrid(RECORDED.filter(field::offers).map { diveCell(it, field, enabled) }.toImmutableList())
        if (field.offersWater) WaterChoices(field, enabled)
    }
}

@Composable
private fun WaterChoices(field: DiveField, enabled: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ENTRY_GAP)) {
        AppSectionHeader(DiveTexts.water.string(), inset = 0.dp, gap = 0.dp)
        AppChoiceRow(
            field.waters.map { it.name.string() }.toImmutableList(),
            selected = field.waters.indexOfFirst { it.selected },
            onSelect = { field.eventSink(field.waters[it].pick) },
            Modifier.fillMaxWidth(),
            enabled = enabled,
        )
    }
}

/** The dive's tanks, a row each, Add tank until there are as many as a dive holds, and the air use they give. */
@Composable
private fun Tanks(field: DiveField, enabled: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AppSectionHeader(DiveTexts.tanks.string(), inset = 0.dp, gap = 0.dp)
        field.tanks.forEachIndexed { index, row ->
            AppListRow(
                row.title.string(),
                Modifier.testTag(ActivityFormDiveTags.TANK),
                summary = row.summary(field.units)?.string(),
                onClick = { field.eventSink(DiveEvent.OpenTank(index)) },
                enabled = enabled,
                placement = HighlightPlacement.Bleed,
                trailing = { PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            )
        }
        if (field.canAddTank) {
            AppTextButton(
                onClick = { field.eventSink(DiveEvent.AddTank) },
                Modifier.flushStart().testTag(ActivityFormDiveTags.ADD_TANK),
                enabled = enabled,
            ) {
                PlatformIcon(AppIcon.Add, null)
                Text(DiveTexts.addTank.string(), Modifier.padding(start = 8.dp))
            }
        }
        DiveTexts.airUse(field)?.let { QuietLine(it) }
    }
}

/**
 * One tank's sheet (feed/dive-editor): the header, its gas and size as rows with radios, a mix or a size of its own typed under them, its
 * pressures and, for one already on the dive, Remove tank.
 */
@Composable
fun TankSheetContent(sheet: TankSheet, send: (DiveEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.testTag(ActivityFormDiveTags.SHEET)) {
        AppSheetHeader(
            title = sheet.title.string(),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = { send(DiveEvent.Cancel) },
            confirmLabel = sheet.confirmLabel.string(),
            onConfirm = { send(DiveEvent.Confirm) },
            confirmEnabled = sheet.canConfirm,
        )
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(ENTRY_GAP),
        ) {
            AppSectionHeader(DiveTexts.gas.string(), inset = 0.dp, gap = 0.dp)
            AppChoiceList(
                sheet.gases.map { AppChoice(it.gas.name, it.name.string()) }.toImmutableList(),
                selected = sheet.gases.firstOrNull { it.selected }?.gas?.name,
                onSelect = { name -> sheet.gases.firstOrNull { it.gas.name == name }?.let { send(it.pick) } },
            )
            if (sheet.typesGas) {
                EntryGrid(
                    listOf(
                            sheetCell(sheet.oxygen, DiveTexts.oxygen, DiveTexts.oxygenSpoken, whole = true),
                            sheetCell(sheet.helium, DiveTexts.helium, DiveTexts.heliumSpoken, whole = true),
                        )
                        .toImmutableList(),
                )
            }
            DiveTexts.recordedGas(sheet)?.let {
                RecordedLine(it, DiveTexts.restoreGas, ActivityFormDiveTags.RESTORE_GAS, enabled = true, inset = 0.dp) {
                    send(DiveEvent.RestoreGas)
                }
            }
            AppSectionHeader(DiveTexts.size.string(), inset = 0.dp, gap = 0.dp)
            AppChoiceList(
                sheet.sizes.map { AppChoice(it.id, it.name.string()) }.toImmutableList(),
                selected = sheet.sizes.firstOrNull { it.selected }?.id,
                onSelect = { id -> send(DiveEvent.SizePicked(id)) },
            )
            if (sheet.typesSize) EntryGrid(sizeCells(sheet).toImmutableList())
            DiveTexts.recordedSize(sheet)?.let {
                RecordedLine(it, DiveTexts.restoreSize, ActivityFormDiveTags.RESTORE_SIZE, enabled = true, inset = 0.dp) {
                    send(DiveEvent.RestoreSize)
                }
            }
            AppSectionHeader(DiveTexts.pressure.string(), inset = 0.dp, gap = 0.dp)
            DiveTexts.recordedPressures(sheet)?.let {
                Text(it.string(), Modifier.testTag(ActivityFormDiveTags.PRESSURES), style = MaterialTheme.typography.bodyLarge)
            }
            if (sheet.typesStart || sheet.typesEnd) EntryGrid(pressureCells(sheet).toImmutableList())
            if (sheet.offersRemove) {
                AppDestructiveButton(onClick = { send(DiveEvent.Remove) }, Modifier.testTag(ActivityFormDiveTags.REMOVE)) {
                    Text(DiveTexts.removeTank.string())
                }
            }
        }
    }
}

private fun sizeCells(sheet: TankSheet): List<EntryCell> =
    if (sheet.typesCubicFeet) {
        listOf(
            sheetCell(sheet.cubicFeet, DiveTexts.cubicFeet, DiveTexts.cubicFeetSpoken),
            sheetCell(sheet.ratedPressure, DiveTexts.ratedPressure, DiveTexts.ratedPressureSpoken),
        )
    } else {
        listOf(sheetCell(sheet.liters, DiveTexts.liters, DiveTexts.litersSpoken))
    }

private fun pressureCells(sheet: TankSheet): List<EntryCell> =
    listOfNotNull(
        sheetCell(sheet.start, DiveTexts.startLabel(sheet.units), DiveTexts.startSpoken(sheet.units)).takeIf { sheet.typesStart },
        sheetCell(sheet.end, DiveTexts.endLabel(sheet.units), DiveTexts.endSpoken(sheet.units)).takeIf { sheet.typesEnd },
    )

private fun sheetCell(field: EntryFigureField, label: AppText, spoken: AppText, whole: Boolean = false) = EntryCell { modifier ->
    EntryTextField(field.text, label, spoken, field.problem, if (whole) ENTRY_DIGITS else ENTRY_DECIMAL, "", enabled = true, modifier)
}

private fun diveCell(figure: DiveFigure, dive: DiveField, enabled: Boolean) =
    // Two to a wide row on a recorded dive, room for what its computer said and Restore, corrected yet or not.
    EntryCell(wideSpan = if (dive.recording == null) 1 else 2) { modifier ->
        // One column whether or not it's corrected yet, so typing never moves the field out from under the keyboard.
        Column(modifier) {
            DiveTextField(figure, dive, enabled, Modifier.fillMaxWidth())
            DiveTexts.recorded(dive, figure)?.let {
                RecordedLine(it, DiveTexts.restoreSpoken(figure), ActivityFormDiveTags.restore(figure), enabled) {
                    dive.eventSink(DiveEvent.RestoreFigure(figure))
                }
            }
        }
    }

@Composable
private fun DiveTextField(figure: DiveFigure, dive: DiveField, enabled: Boolean, modifier: Modifier = Modifier) {
    val field = dive.field(figure)
    EntryTextField(
        field.text,
        DiveTexts.label(figure, dive.units),
        DiveTexts.spokenLabel(figure, dive),
        field.problem,
        when (figure) {
            // Not Decimal: some numeric keyboards have no minus key.
            DiveFigure.WaterTemp -> ENTRY_TEXT
            DiveFigure.BottomTime,
            DiveFigure.DiveNumber -> ENTRY_DIGITS
            else -> ENTRY_DECIMAL
        },
        "",
        enabled,
        modifier.testTag(ActivityFormDiveTags.figure(figure)),
    )
}

private val MAIN = listOf(DiveFigure.MaxDepth, DiveFigure.AvgDepth, DiveFigure.WaterTemp, DiveFigure.Visibility)
private val MORE = listOf(DiveFigure.BottomTime, DiveFigure.DiveNumber)
private val RECORDED = listOf(DiveFigure.Visibility, DiveFigure.DiveNumber, DiveFigure.WaterTemp)
