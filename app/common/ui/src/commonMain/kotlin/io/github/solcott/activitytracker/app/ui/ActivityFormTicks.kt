package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.AddRouteList
import io.github.solcott.activitytracker.app.record.TickSheet
import io.github.solcott.activitytracker.app.record.TicksEvent
import io.github.solcott.activitytracker.app.record.TicksField
import io.github.solcott.activitytracker.app.record.TicksTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoice
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceList
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/** Test tags of the Routes strip and its sheet (climbing/route-ticks). */
object ActivityFormTicksTags {
    const val STRIP = "activity_form_ticks"
    const val TICK = "activity_form_tick"
    const val ADD = "activity_form_ticks_add"
    const val ADD_LIST = "activity_form_ticks_add_list"
    const val ADD_MISSING = "activity_form_ticks_add_missing"
    const val SHEET = "activity_form_tick_sheet"
    const val FELT = "activity_form_tick_felt"
    const val FELT_EASIER = "activity_form_tick_felt_easier"
    const val FELT_HARDER = "activity_form_tick_felt_harder"
    const val REMOVE = "activity_form_tick_remove"
}

/**
 * An outdoor climb's ticks as a strip of the activity form (climbing/route-ticks): closed, "3 routes · hardest 5.11c"; open, a row per tick
 * (grade chip, name, result and felt grade) opening its sheet, then Add route, which lists the crag's routes by grade under a search over
 * every crag's routes, ending in Add a missing route. The tick sheet shows over the form while the field has one.
 */
@Composable
fun ActivityFormTicksStrip(field: TicksField, isOpen: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val send = field.eventSink
    AppSummaryStrip(
        TicksTexts.title.string(),
        TicksTexts.summary(field).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
        rowModifier = Modifier.testTag(ActivityFormTicksTags.STRIP),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            field.ticks.forEachIndexed { index, row ->
                RouteRow(
                    row.route.copy(name = row.name.string()),
                    onClick = { send(TicksEvent.OpenTick(index)) }.takeIf { enabled },
                    modifier = Modifier.testTag(ActivityFormTicksTags.TICK),
                    line = row.line,
                )
            }
            val add = field.add
            when {
                add != null -> AddRoute(add, enabled, send)
                field.canAdd ->
                    AppTextButton(onClick = { send(TicksEvent.OpenAdd) }, Modifier.testTag(ActivityFormTicksTags.ADD), enabled = enabled) {
                        PlatformIcon(AppIcon.Add, null)
                        Text(TicksTexts.add.string(), Modifier.padding(start = 8.dp))
                    }
            }
        }
    }
    field.sheet?.let { TickSheetHost(it, send) }
}

/** Add route: the search field, then the crag's routes under their grade bands (or the search's answers), then Add a missing route. */
@Composable
private fun AddRoute(add: AddRouteList, enabled: Boolean, send: (TicksEvent) -> Unit) {
    val pick = { uri: String -> send(TicksEvent.PickRoute(uri)) }
    Column(Modifier.testTag(ActivityFormTicksTags.ADD_LIST), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(TicksTexts.addTitle.string(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            AppTextButton(onClick = { send(TicksEvent.CloseAdd) }) { Text(stringResource(Res.string.action_cancel)) }
        }
        AppTextField(
            state = add.query,
            label = TicksTexts.search.string(),
            placeholder = TicksTexts.searchHint.string(),
            enabled = enabled,
            lineLimits = TextFieldLineLimits.SingleLine,
            modifier = Modifier.fillMaxWidth(),
        )
        val searching = add.query.text.isNotBlank()
        when {
            searching && add.noResults -> Muted(TicksTexts.noResults.string())
            searching -> add.results.forEach { RouteRow(it, onClick = { pick(it.uri.value) }.takeIf { enabled }) }
            add.loading -> AppProgressIndicator(Modifier.padding(8.dp).align(Alignment.CenterHorizontally), small = true)
            else -> {
                add.cragTitle?.let { AppSectionHeader(it.string(), inset = 0.dp) }
                add.bands.forEach { band ->
                    Text(band.heading.string(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    band.routes.forEach { RouteRow(it, onClick = { pick(it.uri.value) }.takeIf { enabled }) }
                }
            }
        }
        if (add.offersMissing) {
            AppTextButton(
                onClick = { send(TicksEvent.AddMissing) },
                Modifier.testTag(ActivityFormTicksTags.ADD_MISSING),
                enabled = enabled,
            ) {
                Text(TicksTexts.missing.string())
            }
        }
    }
}

@Composable
private fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The tick sheet over the form, committing from its header: Cancel, the route's name, Add or Done. */
@Composable
private fun TickSheetHost(sheet: TickSheet, send: (TicksEvent) -> Unit) {
    AppBottomSheet(onDismiss = { send(TicksEvent.Cancel) }, sheetState = rememberAppSheetState()) {
        TickSheetContent(sheet, send)
    }
}

/**
 * The tick sheet's content (climbing/route-ticks): the header, the route's grade, style, length and crag, Result as a choice list (More…
 * opening the rarer results), Felt like as a stepper from the given grade, the optional note, and Remove for an existing tick.
 */
@Composable
fun TickSheetContent(sheet: TickSheet, send: (TicksEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.testTag(ActivityFormTicksTags.SHEET)) {
        AppSheetHeader(
            title = sheet.title.string(),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = { send(TicksEvent.Cancel) },
            confirmLabel = sheet.confirmLabel.string(),
            onConfirm = { send(TicksEvent.Confirm) },
            confirmEnabled = sheet.canConfirm,
        )
        Column(
            Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            sheet.line?.let { Muted(it.string()) }
            Column {
                AppSectionHeader(TicksTexts.result.string(), inset = 0.dp)
                val choices =
                    sheet.choices.map { choice ->
                        AppChoice(choice.result, choice.label.string(), choice.meaning.string().takeIf { it.isNotBlank() })
                    }
                AppChoiceList(choices.toImmutableList(), sheet.result, onSelect = { send(TicksEvent.ChooseResult(it)) })
            }
            if (sheet.offersFelt) FeltLike(sheet, send)
            AppTextField(
                state = sheet.note,
                label = TicksTexts.note.string(),
                supportingText = TicksTexts.noteCount(sheet.note.text.toString()).string(),
                isError = !sheet.noteFits,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2),
                modifier = Modifier.fillMaxWidth(),
            )
            if (sheet.existing) {
                AppTextButton(onClick = { send(TicksEvent.Remove) }, Modifier.testTag(ActivityFormTicksTags.REMOVE)) {
                    Text(TicksTexts.remove.string(), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** Felt like: − the grade + , one grade of the route's system a step, "Given 5.11c" under it. */
@Composable
private fun FeltLike(sheet: TickSheet, send: (TicksEvent) -> Unit) {
    Column {
        AppSectionHeader(TicksTexts.felt.string(), inset = 0.dp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppIconButton(
                AppIcon.Minus,
                TicksTexts.feltEasier.string(),
                onClick = { send(TicksEvent.StepFelt(-1)) },
                modifier = Modifier.testTag(ActivityFormTicksTags.FELT_EASIER),
                enabled = sheet.canFeltEasier,
            )
            Text(
                sheet.felt.orEmpty(),
                Modifier.testTag(ActivityFormTicksTags.FELT),
                style = MaterialTheme.typography.titleMedium,
            )
            AppIconButton(
                AppIcon.Add,
                TicksTexts.feltHarder.string(),
                onClick = { send(TicksEvent.StepFelt(1)) },
                modifier = Modifier.testTag(ActivityFormTicksTags.FELT_HARDER),
                enabled = sheet.canFeltHarder,
            )
        }
        sheet.feltGiven?.let { Muted(it.string()) }
    }
}
