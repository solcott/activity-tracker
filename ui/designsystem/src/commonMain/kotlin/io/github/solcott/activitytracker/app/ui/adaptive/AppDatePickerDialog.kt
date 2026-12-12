package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.material3.CalendarLocale
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerFormatter
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.action_ok
import kotlin.time.Instant
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource

/**
 * Picks a day, shown while composed, in Material's date picker dialog. Dates are UTC milliseconds at the start of the day, as Material's
 * picker uses; [onConfirm] gets null when none was picked.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(
    initialSelectedDateMillis: Long?,
    selectableDates: SelectableDates,
    onConfirm: (Long?) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialSelectedDateMillis, selectableDates = selectableDates)
    val web = LocalUiPlatform.current == UiPlatform.Web
    val formatter = remember(web) { DatePickerDefaults.dateFormatter().let { if (web) BrowserZoneFormatter(it) else it } }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        confirmButton = {
            TextButton(onClick = { onConfirm(pickerState.selectedDateMillis) }) { Text(stringResource(Res.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    ) {
        DatePicker(pickerState, dateFormatter = formatter)
    }
}

/**
 * Compose Multiplatform 1.13's web formatter hands the picker's UTC midnight to the browser's `toLocaleDateString` without a time zone, so
 * west of UTC the 1st of a month reads as the month before ("November 2026" over December's days). This hands it noon of the same day in
 * the browser's zone instead, which every zone formats as that day.
 */
@OptIn(ExperimentalMaterial3Api::class)
private class BrowserZoneFormatter(private val inner: DatePickerFormatter) : DatePickerFormatter {
    override fun formatMonthYear(monthMillis: Long?, locale: CalendarLocale): String? =
        inner.formatMonthYear(monthMillis?.let(::localNoon), locale)

    override fun formatDate(dateMillis: Long?, locale: CalendarLocale, forContentDescription: Boolean): String? =
        inner.formatDate(dateMillis?.let(::localNoon), locale, forContentDescription)

    private fun localNoon(utcMidnight: Long): Long {
        val zone = TimeZone.currentSystemDefault()
        val day = Instant.fromEpochMilliseconds(utcMidnight).toLocalDateTime(TimeZone.UTC).date
        return day.atTime(NOON).toInstant(zone).toEpochMilliseconds()
    }
}

private val NOON = LocalTime(hour = 12, minute = 0)
