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

    fun figure(figure: DiveFigure): String = "activity_form_dive_${figure.name}"
}

/**
 * A typed dive's figures as a strip of the activity form (feed/dive-editor): closed, "30.2 m · 26° · 2 tanks"; open, the common figures,
 * the rest under More dive figures, a row per tank opening its sheet, then the air use they give. The sheet shows over the form while the
 * field has one.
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
                AppSectionHeader(DiveTexts.water.string(), inset = 0.dp, gap = 0.dp)
                AppChoiceRow(
                    field.waters.map { it.name.string() }.toImmutableList(),
                    selected = field.waters.indexOfFirst { it.selected },
                    onSelect = { send(field.waters[it].pick) },
                    Modifier.fillMaxWidth(),
                    enabled = enabled,
                )
            }
        }
        if (field.offersTanks) Tanks(field, enabled)
    }
    field.sheet?.let { sheet -> AppFormSheet(onDismiss = { send(DiveEvent.Cancel) }) { TankSheetContent(sheet, send) } }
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
                summary = row.pressures(field.units)?.string(),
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
            AppSectionHeader(DiveTexts.size.string(), inset = 0.dp, gap = 0.dp)
            AppChoiceList(
                sheet.sizes.map { AppChoice(it.id, it.name.string()) }.toImmutableList(),
                selected = sheet.sizes.firstOrNull { it.selected }?.id,
                onSelect = { id -> send(DiveEvent.SizePicked(id)) },
            )
            if (sheet.typesSize) EntryGrid(sizeCells(sheet).toImmutableList())
            AppSectionHeader(DiveTexts.pressure.string(), inset = 0.dp, gap = 0.dp)
            EntryGrid(
                listOf(
                        sheetCell(sheet.start, DiveTexts.startLabel(sheet.units), DiveTexts.startSpoken(sheet.units)),
                        sheetCell(sheet.end, DiveTexts.endLabel(sheet.units), DiveTexts.endSpoken(sheet.units)),
                    )
                    .toImmutableList(),
            )
            if (!sheet.isNew) {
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

private fun sheetCell(field: EntryFigureField, label: AppText, spoken: AppText, whole: Boolean = false) = EntryCell { modifier ->
    EntryTextField(field.text, label, spoken, field.problem, if (whole) ENTRY_DIGITS else ENTRY_DECIMAL, "", enabled = true, modifier)
}

private fun diveCell(figure: DiveFigure, dive: DiveField, enabled: Boolean) = EntryCell { modifier ->
    val field = dive.field(figure)
    EntryTextField(
        field.text,
        DiveTexts.label(figure, dive.units),
        DiveTexts.spokenLabel(figure, dive.units),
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
