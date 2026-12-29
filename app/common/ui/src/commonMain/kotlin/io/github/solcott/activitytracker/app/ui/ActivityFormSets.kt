package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.ExerciseChoice
import io.github.solcott.activitytracker.app.record.ExercisePicker
import io.github.solcott.activitytracker.app.record.SetSheet
import io.github.solcott.activitytracker.app.record.SetsEvent
import io.github.solcott.activitytracker.app.record.SetsField
import io.github.solcott.activitytracker.app.record.SetsTexts
import io.github.solcott.activitytracker.app.text.AppText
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
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * A workout's sets as a strip of the activity form (feed/set-editor): closed, "8 sets · 4,900 kg"; open, a row per exercise opening its
 * sheet, then Add exercise. Sets that couldn't be loaded say so, and the strip doesn't open. The exercise list and the sheet show over the
 * form while the field has one, in one modal, so choosing an exercise turns the list into its sheet.
 */
@Composable
fun ActivityFormSetsStrip(field: SetsField, isOpen: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val send = field.eventSink
    AppSummaryStrip(
        SetsTexts.title.string(),
        SetsTexts.summary(field).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
        rowModifier = Modifier.testTag(ActivityFormSetsTags.STRIP),
        opens = !field.unreadable,
        summaryMaxLines = if (field.unreadable) Int.MAX_VALUE else 2,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            field.rows.forEachIndexed { index, row ->
                AppListRow(
                    row.name.string(),
                    Modifier.testTag(ActivityFormSetsTags.EXERCISE),
                    summary = row.summary(field.units).string(),
                    onClick = { send(SetsEvent.OpenExercise(index)) },
                    enabled = enabled,
                    placement = HighlightPlacement.Bleed,
                    trailing = { PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                )
            }
            if (field.full) {
                QuietLine(SetsTexts.full)
            } else {
                AppTextButton(
                    onClick = { send(SetsEvent.AddExercise) },
                    Modifier.flushStart().testTag(ActivityFormSetsTags.ADD_EXERCISE),
                    enabled = enabled,
                ) {
                    PlatformIcon(AppIcon.Add, null)
                    Text(SetsTexts.addExercise.string(), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
    if (field.sheet != null || field.picker != null) {
        AppFormSheet(onDismiss = { send(SetsEvent.Cancel) }) { wide ->
            val picker = field.picker
            val sheet = field.sheet
            if (picker != null) ExercisePickerContent(picker, wide, send) else if (sheet != null) SetSheetContent(sheet, wide, send)
        }
    }
}

/**
 * One exercise's sheet (feed/set-editor): the header, Reps or Time, the sets as rows of fields with their columns named above, Add set
 * beside what it copies, then Change exercise and, for one already in the workout, Remove exercise. [wide] gives recorded times a column.
 */
@Composable
fun SetSheetContent(sheet: SetSheet, wide: Boolean, send: (SetsEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.testTag(ActivityFormSetsTags.SHEET)) {
        AppSheetHeader(
            title = sheet.title.string(),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = { send(SetsEvent.Cancel) },
            confirmLabel = sheet.confirmLabel.string(),
            onConfirm = { send(SetsEvent.Confirm) },
            confirmEnabled = sheet.canConfirm,
        )
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppChoiceRow(
                persistentListOf(SetsTexts.reps.string(), SetsTexts.time.string()),
                selected = if (sheet.timed) 1 else 0,
                onSelect = { send(SetsEvent.TimedChanged(it == 1)) },
                Modifier.fillMaxWidth(),
            )
            SetFields(sheet, wide, send)
            SheetNote(sheet)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextButton(
                    onClick = { send(SetsEvent.AddSet) },
                    Modifier.flushStart().testTag(ActivityFormSetsTags.ADD_SET),
                    enabled = sheet.canAdd,
                ) {
                    PlatformIcon(AppIcon.Add, null)
                    Text(SetsTexts.addSet.string(), Modifier.padding(start = 8.dp))
                }
                (if (sheet.canAdd) sheet.copies else SetsTexts.full)?.let { QuietLine(it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppTextButton(onClick = { send(SetsEvent.ChangeExercise) }, Modifier.flushStart().testTag(ActivityFormSetsTags.CHANGE)) {
                    Text(SetsTexts.changeExercise.string())
                }
            }
            if (!sheet.isNew) {
                AppDestructiveButton(onClick = { send(SetsEvent.RemoveExercise) }, Modifier.testTag(ActivityFormSetsTags.REMOVE)) {
                    Text(SetsTexts.removeExercise.string())
                }
            }
        }
    }
}

/** Why Done waits: what is wrong with a set, in the error colour, else what one still lacks. Announced when it changes. */
@Composable
private fun SheetNote(sheet: SetSheet) {
    val problem = sheet.problem
    val text = problem ?: sheet.needs ?: return
    Text(
        text.string(),
        Modifier.testTag(ActivityFormSetsTags.PROBLEM).semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodySmall,
        color = if (problem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * The exercise list: its title and Cancel, a search over every exercise and category, then the athlete's recent exercises over all of them,
 * or what the search found.
 */
@Composable
fun ExercisePickerContent(picker: ExercisePicker, wide: Boolean, send: (SetsEvent) -> Unit, modifier: Modifier = Modifier) {
    // The same height whatever the search finds, so the list never moves under the finger or the pointer.
    Column(modifier.testTag(ActivityFormSetsTags.PICKER).then(if (wide) Modifier.height(PICKER_HEIGHT) else Modifier.fillMaxHeight())) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(picker.title.string(), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            AppTextButton(onClick = { send(SetsEvent.ClosePicker) }) { Text(stringResource(Res.string.action_cancel)) }
        }
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp)) {
            StripSearch(picker.query, SetsTexts.search, SetsTexts.searchHint, enabled = true)
        }
        if (picker.noResults) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) { QuietLine(SetsTexts.noResults) }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().testTag(ActivityFormSetsTags.PICKER_LIST),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            ) {
                if (picker.searching) {
                    choices(picker.results, "result", send)
                } else {
                    if (picker.recent.isNotEmpty()) {
                        heading(SetsTexts.recent, first = true)
                        choices(picker.recent, "recent", send)
                    }
                    heading(SetsTexts.allExercises, first = picker.recent.isEmpty())
                    choices(picker.all, "all", send)
                }
            }
        }
    }
}

private fun LazyListScope.heading(text: AppText, first: Boolean) =
    item(contentType = "heading") { AppSectionHeader(text.string(), Modifier.padding(top = if (first) 0.dp else 16.dp)) }

/** One row per choice. A recent exercise is in the whole list too, so [group] tells the two rows apart. */
private fun LazyListScope.choices(choices: ImmutableList<ExerciseChoice>, group: String, send: (SetsEvent) -> Unit) =
    items(choices, key = { "$group/${it.id}" }, contentType = { "choice" }) { choice ->
        val name = choice.name.string()
        // An exercise named as its category is ("Deadlift") says it once.
        AppListRow(name, summary = choice.line.string().takeIf { it != name }, onClick = { send(choice.pick) })
    }

private val PICKER_HEIGHT = 560.dp
