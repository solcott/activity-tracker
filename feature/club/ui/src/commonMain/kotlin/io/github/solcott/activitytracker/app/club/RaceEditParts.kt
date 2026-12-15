package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.ui.FutureDatePickerDialog
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MenuField
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.toImmutableList

// Edit event's Race card (clubs/race-events, design 4A).

/**
 * Edit event's Race card (clubs/race-events, design 4A), for organisers of a race organizer's club on a workout with a sport: "This is a
 * race", then, while it's on, Course (the segments in order, each moved or removed, and a search adding the event's sport's segments at the
 * end) and Window (when racing opens and closes, on the event's clock), each a strip opening in place.
 */
@Composable
internal fun RaceCard(state: ClubEventEditState, modifier: Modifier = Modifier) {
    val send = state.eventSink
    // A course search under way (a sample, or the form shown again) opens the Course strip where it is.
    val searching = state.courseSearch.text.isNotBlank() || state.courseResults.isNotEmpty()
    var open by rememberSaveable { mutableStateOf<String?>(if (searching) COURSE else null) }
    val toggle = { strip: String -> open = if (open == strip) null else strip }
    AppStripCard(modifier) {
        AppSwitchRow(
            RaceTexts.thisIsARace.string(),
            state.race,
            { send(ClubEventEditEvent.RaceChanged(it)) },
            summary = RaceTexts.thisIsARaceLine.string(),
            placement = HighlightPlacement.Fill,
        )
        if (state.raceOn) {
            AppStripDivider()
            AppSummaryStrip(RaceTexts.course.string(), state.courseSummary.string(), open == COURSE, { toggle(COURSE) }) {
                CourseFields(state)
            }
            AppStripDivider()
            AppSummaryStrip(RaceTexts.window.string(), state.windowSummary.string(), open == WINDOW, { toggle(WINDOW) }) {
                WindowFields(state)
            }
        }
    }
}

/** The course in race order, each with Move up, Move down and Remove, then the search adding segments at its end. */
@Composable
private fun ColumnScope.CourseFields(state: ClubEventEditState) {
    val send = state.eventSink
    val units = LocalUnitSystem.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    state.course.forEachIndexed { index, segment ->
        AppItemRow(
            title = { Text(segment.name, style = MaterialTheme.typography.bodyLarge) },
            placement = HighlightPlacement.Bleed,
            leading = { Text(RaceTexts.position(index).string(), style = MaterialTheme.typography.titleSmall, color = muted) },
            trailing = {
                AppIconButton(
                    AppIcon.ChevronUp,
                    RaceTexts.moveUp(segment.name).string(),
                    { send(ClubEventEditEvent.MoveCourseSegment(index, up = true)) },
                    enabled = state.canMoveUp(index),
                )
                AppIconButton(
                    AppIcon.ChevronDown,
                    RaceTexts.moveDown(segment.name).string(),
                    { send(ClubEventEditEvent.MoveCourseSegment(index, up = false)) },
                    enabled = state.canMoveDown(index),
                )
                AppIconButton(
                    AppIcon.Close,
                    RaceTexts.remove(segment.name).string(),
                    { send(ClubEventEditEvent.RemoveCourseSegment(index)) },
                )
            },
        ) {
            Text(segment.length(units).string(), style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
    if (!state.canAddCourse) return
    AppTextField(
        state.courseSearch,
        Modifier.fillMaxWidth(),
        label = RaceTexts.courseSearch.string(),
        lineLimits = TextFieldLineLimits.SingleLine,
        trailingIcon = { if (state.courseSearching) AppProgressIndicator(small = true) },
    )
    state.courseSearchEmpty?.let { Text(it.string(), style = MaterialTheme.typography.bodySmall, color = muted) }
    state.courseResults.forEach { found ->
        AppItemRow(
            title = { Text(found.name, style = MaterialTheme.typography.bodyLarge) },
            onClick = { send(ClubEventEditEvent.AddCourseSegment(found.uri)) },
            placement = HighlightPlacement.Bleed,
            trailing = { PlatformIcon(AppIcon.Add, RaceTexts.add(found.name).string(), size = 20.dp, tint = muted) },
        ) {
            Text(found.length(units).string(), style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
}

/** When racing opens and closes: a day and a time each, on the event's clock, with the zone muted under them. */
@Composable
private fun ColumnScope.WindowFields(state: ClubEventEditState) {
    WindowPoint(state, end = false)
    WindowPoint(state, end = true)
    Text(state.zoneLine.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun WindowPoint(state: ClubEventEditState, end: Boolean) {
    val send = state.eventSink
    var picking by remember { mutableStateOf(false) }
    val day = if (end) state.windowEndDate else state.windowStartDate
    val minute = if (end) state.windowEndMinute else state.windowStartMinute
    val label = (if (end) RaceTexts.windowEnds else RaceTexts.windowStarts).string()
    AppItemRow(
        title = { Text(label, style = MaterialTheme.typography.bodyLarge) },
        onClick = { picking = true },
        placement = HighlightPlacement.Bleed,
        trailing = { Text(DateText.weekdayDate(day).string(), style = MaterialTheme.typography.bodyLarge) },
    )
    MenuField(
        shown = state.startLabel(minute).string(),
        label = label,
        items =
            state.startOptions
                .map { option ->
                    AppMenuItem(state.startLabel(option).string(), checked = option == minute) {
                        send(ClubEventEditEvent.WindowTimeChanged(end, option))
                    }
                }
                .toImmutableList(),
        modifier = Modifier.fillMaxWidth(),
    )
    if (picking) {
        FutureDatePickerDialog(
            day,
            onPick = { date -> date?.let { send(ClubEventEditEvent.WindowDateChanged(end, it)) } },
            onDismiss = { picking = false },
        )
    }
}

private const val COURSE = "course"
private const val WINDOW = "window"
