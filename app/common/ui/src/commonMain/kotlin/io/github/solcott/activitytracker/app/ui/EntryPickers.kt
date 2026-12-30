package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import io.github.solcott.activitytracker.app.record.EntryEvent
import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.EntryTexts
import io.github.solcott.activitytracker.app.record.StartMoveTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppDatePickerDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTimePickerDialog
import io.github.solcott.activitytracker.app.ui.adaptive.DateBounds

/** The day it started, from a calendar with no day after today on the entry's clock. */
@Composable
internal fun DateField(fields: EntryFields, enabled: Boolean, modifier: Modifier = Modifier) {
    var picking by remember { mutableStateOf(false) }
    PickedField(
        EntryTexts.day(fields),
        EntryTexts.date,
        EntryTexts.chooseDate,
        AppIcon.Calendar,
        null,
        enabled,
        onOpen = { picking = true },
        modifier.testTag(EntryTags.DATE),
        spoken = StartMoveTexts.spoken(EntryTexts.date, fields).takeIf { fields.move != null },
    )
    if (picking) {
        val days =
            remember(fields.today) {
                DateBounds(minDateMillis = EntryFields.EPOCH.toPickerMillis(), maxDateMillis = fields.today.toPickerMillis())
            }
        AppDatePickerDialog(
            initialSelectedDateMillis = fields.date.toPickerMillis(),
            selectableDates = days,
            onConfirm = { millis ->
                millis?.let { fields.eventSink(EntryEvent.DatePicked(pickedDate(it))) }
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}

/** The time of day it started, on the entry's own clock. */
@Composable
internal fun StartField(fields: EntryFields, enabled: Boolean, modifier: Modifier = Modifier) {
    var picking by remember { mutableStateOf(false) }
    PickedField(
        EntryTexts.start(fields),
        EntryTexts.started,
        EntryTexts.chooseStart,
        AppIcon.Schedule,
        fields.startProblem,
        enabled,
        onOpen = { picking = true },
        modifier.testTag(EntryTags.START),
        spoken = StartMoveTexts.spoken(EntryTexts.started, fields).takeIf { fields.move != null },
    )
    if (picking) {
        AppTimePickerDialog(
            title = EntryTexts.chooseStart.string(),
            initialHour = fields.hour,
            initialMinute = fields.minute,
            onConfirm = { hour, minute ->
                fields.eventSink(EntryEvent.TimePicked(hour, minute))
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}

/** A field showing [value], changed with the picker its [choose] button opens; [spoken] is what a screen reader calls it, else [label]. */
@Composable
private fun PickedField(
    value: AppText,
    label: AppText,
    choose: AppText,
    icon: AppIcon,
    problem: AppText?,
    enabled: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    spoken: AppText? = null,
) {
    val wrong = problem?.string()
    val description = spoken?.string()
    AppTextField(
        rememberReadOnlyTextFieldState(value.string()),
        modifier =
            modifier.semantics {
                if (description != null) contentDescription = description
                if (wrong != null) error(wrong)
            },
        label = label.string(),
        enabled = enabled,
        readOnly = true,
        isError = wrong != null,
        supportingText = wrong,
        trailingIcon = { AppIconButton(icon, choose.string(), onOpen, enabled = enabled) },
        lineLimits = TextFieldLineLimits.SingleLine,
    )
}
