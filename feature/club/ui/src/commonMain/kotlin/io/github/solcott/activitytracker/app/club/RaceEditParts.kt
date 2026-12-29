package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.ui.DomainBadge
import io.github.solcott.activitytracker.app.ui.EditFormCardGap
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.FutureDatePickerDialog
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MenuField
import io.github.solcott.activitytracker.app.ui.StatusBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_done
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

// Edit event's Race strips (clubs/race-events, design 4A), with its Course closures row and sheet (segments/trail-updates).

/**
 * Edit event's Race strips (clubs/race-events, design 4A), for organisers of a race organizer's club on a workout with a sport: "This is a
 * race", then, while it's on, Course (the segments in order, each moved or removed, and a search adding the event's sport's segments at the
 * end) and Window (when racing opens and closes, on the event's clock), each a strip opening in place.
 */
@Composable
internal fun RaceGroup(state: ClubEventEditState, modifier: Modifier = Modifier) {
    val send = state.eventSink
    // A course search under way (a sample, or the form shown again) opens the Course strip where it is.
    val searching = state.courseSearch.text.isNotBlank() || state.courseResults.isNotEmpty()
    var open by rememberSaveable { mutableStateOf<String?>(if (searching) COURSE else null) }
    val toggle = { strip: String -> open = if (open == strip) null else strip }
    AppGroup(modifier, top = PageRhythm.GroupGap - EditFormCardGap, inset = 0.dp) {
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
            AppStripDivider()
            // Course closures (segments/trail-updates): the grant's state, or verify first. It opens the sheet, so it is a row with the
            // forward chevron (DESIGN.md "Lists"), not a strip's chevron-down that opens in place.
            AppListRow(
                CourseGrantTexts.title.string(),
                summary = state.grantRowLine?.string(),
                onClick = { send(ClubEventEditEvent.OpenCourseGrant) },
                placement = HighlightPlacement.Fill,
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!state.grantNeedsVerifying) StatusBadge(state.grantBadge)
                        PlatformIcon(AppIcon.Chevron, null)
                    }
                },
            )
        }
    }
    if (state.raceOn && state.grantSheetOpen) CourseGrantSheet(state)
}

/**
 * The Course closures sheet (segments/trail-updates, design 4A): verify first while the organization isn't verified; else what the request
 * gives or its state means, the grant window with its 6-hour grace, who the course crosses, Contact and About while the race asks, and Ask
 * to close the course or Withdraw, saved with the event from the save bar.
 */
@Composable
private fun CourseGrantSheet(state: ClubEventEditState) {
    val send = state.eventSink
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AppBottomSheet(onDismiss = { send(ClubEventEditEvent.CloseCourseGrant) }, sheetState = rememberAppSheetState()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(CourseGrantTexts.title.string(), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            AppTextButton(onClick = { send(ClubEventEditEvent.CloseCourseGrant) }) { Text(stringResource(Res.string.action_done)) }
        }
        Column(
            Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.grantNeedsVerifying) {
                AppNotice(CourseGrantTexts.verifyFirst.string(), CourseGrantTexts.verifyFirstLine.string())
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        CourseGrantTexts.intro(state.grantState).string(),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    StatusBadge(state.grantBadge)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(CourseGrantTexts.window.string(), style = MaterialTheme.typography.titleSmall)
                Text(state.grantWindowText.string(), style = MaterialTheme.typography.bodyLarge)
                Text(CourseGrantTexts.grace.string(), style = MaterialTheme.typography.bodySmall, color = muted)
            }
            Crossings(state)
            if (state.grantAsked) {
                AppTextField(
                    state.grantContact,
                    Modifier.fillMaxWidth(),
                    label = CourseGrantTexts.contact.string(),
                    supportingText = CourseGrantTexts.contactHint.string(),
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
                AppTextField(
                    state.grantAbout,
                    Modifier.fillMaxWidth(),
                    label = CourseGrantTexts.about.string(),
                    supportingText = CourseGrantTexts.aboutHint.string(),
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2),
                )
            }
            if (state.offersAskGrant) {
                AppButton(onClick = { send(ClubEventEditEvent.CourseGrantAsked(true)) }, Modifier.fillMaxWidth()) {
                    Text(CourseGrantTexts.ask.string())
                }
            } else if (state.offersWithdrawGrant) {
                AppSecondaryButton(onClick = { send(ClubEventEditEvent.CourseGrantAsked(false)) }, Modifier.fillMaxWidth()) {
                    Text(CourseGrantTexts.withdraw.string())
                }
            }
            if (state.grantPending) Text(CourseGrantTexts.onSave.string(), style = MaterialTheme.typography.bodySmall, color = muted)
        }
    }
}

/** Who the course crosses: each land manager and steward with the segments it covers, or that it crosses no one; a failure retries. */
@Composable
private fun Crossings(state: ClubEventEditState) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(CourseGrantTexts.crosses.string(), style = MaterialTheme.typography.titleSmall)
        when {
            state.crossingsLoading -> AppProgressIndicator(small = true)
            state.crossingsError != null ->
                ErrorRetryRow(checkNotNull(state.crossingsError), onRetry = { state.eventSink(ClubEventEditEvent.RetryCrossings) })
            state.crossesNoOne -> Text(CourseGrantTexts.crossesNone.string(), style = MaterialTheme.typography.bodyMedium, color = muted)
            else ->
                state.crossings.forEach { crossing ->
                    AppItemRow(
                        title = { Text(crossing.name, style = MaterialTheme.typography.bodyLarge) },
                        placement = HighlightPlacement.Bleed,
                        trailing = { crossing.domain?.let { DomainBadge(it) } },
                    ) {
                        Text(crossing.line.string(), style = MaterialTheme.typography.bodySmall, color = muted)
                    }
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
    state.courseSearchNote?.let { Text(it.string(), style = MaterialTheme.typography.bodySmall, color = muted) }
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
