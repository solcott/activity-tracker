package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.segment.SegmentTexts
import io.github.solcott.activitytracker.app.ui.CirclesMap
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MenuField
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppDatePickerDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.DateBounds
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.SearchableMenuField
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.pickedDate
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.toPickerMillis
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_cap
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_date
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_description
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_duration
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_kind
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_kind_sport
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_meeting_name
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_meeting_point
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_pace
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_pace_group_add
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_pace_group_name
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_pace_group_remove
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_pace_groups
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_place_search
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_route
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_sport
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_start
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_title
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_weekly
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_weekly_line
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_when
import io.github.solcott.activitytracker.composeApp.resources.club_event_field_zone
import io.github.solcott.activitytracker.composeApp.resources.club_event_save
import io.github.solcott.activitytracker.composeApp.resources.club_event_scope_title
import io.github.solcott.activitytracker.composeApp.resources.club_event_zone_change
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource

/**
 * New event and Edit event (clubs/club-events, design "Create and edit sheet"): one card of summary strips, as Create club's, each opening
 * in place one at a time (Title, Kind and sport, When, Meeting point, Route, Pace groups, Cap), then Repeats weekly for a new event; the
 * Save bar naming what it posts, the scope question for a date of a series, and the sign-in-as-the-club note when the organiser's session
 * predates events. The meeting point is chosen from a place search, its pin shown on the map, with the time zone muted under it.
 */
@CircuitInject(ClubEventEditScreen::class, SessionScope::class)
@Composable
fun ClubEventEditUi(state: ClubEventEditState, modifier: Modifier = Modifier) {
    val send = state.eventSink
    val scroll = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { AppTopBar(title = state.pageTitle.string(), onBack = { send(ClubEventEditEvent.Back) }, scrollBehavior = scroll) },
        bottomBar = { SaveBar(state) },
    ) { padding ->
        val shown = ContentShown.of(state.content, UiError.Kind.LoadClubEvent)
        if (shown !is ContentShown.Content) {
            Column(Modifier.fillMaxWidth().padding(padding).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (shown is ContentShown.Failure) {
                    ErrorRetryRow(shown.error, onRetry = { send(ClubEventEditEvent.Retry) }, Modifier.testTag(TestTags.LOAD_ERROR))
                } else {
                    AppProgressIndicator(Modifier.testTag(TestTags.LOADING))
                }
            }
            return@AppScaffold
        }
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val card = Modifier.padding(horizontal = 16.dp)
            if (state.needsClubSignIn) {
                ClubSignInNote(state.saving, onSignIn = { send(ClubEventEditEvent.SignInAsClub) }, card)
            }
            state.error?.let { ErrorText(it, card) }
            EventStrips(state, card)
        }
    }
    if (state.askingScope) {
        AppAlertDialog(
            title = stringResource(Res.string.club_event_scope_title),
            message = "",
            actions =
                state.scopeLabels
                    .mapIndexed { index, label ->
                        AppDialogAction(label.string()) { send(ClubEventEditEvent.ScopeChosen(index == 1)) }
                    }
                    .toImmutableList(),
            cancelLabel = stringResource(Res.string.action_cancel),
            onDismiss = { send(ClubEventEditEvent.ScopeChosen(null)) },
        )
    }
}

/**
 * The form's strips, one open at a time (the title's first, or the meeting point's during a place search); a new event's weekly switch
 * under them.
 */
@Composable
private fun EventStrips(state: ClubEventEditState, modifier: Modifier = Modifier) {
    // A place search under way (a sample, or the form shown again) opens where it is; otherwise the title opens first.
    val searching = state.placeSearch.query.text.isNotBlank() || state.placeSearch.places.isNotEmpty()
    var open by rememberSaveable { mutableStateOf<String?>(if (searching) MEETING else TITLE) }
    val toggle = { strip: String -> open = if (open == strip) null else strip }
    AppStripCard(modifier) {
        AppSummaryStrip(
            stringResource(Res.string.club_event_field_title),
            state.title.text.toString(),
            open == TITLE,
            { toggle(TITLE) },
        ) {
            TitleFields(state)
        }
        AppStripDivider()
        AppSummaryStrip(
            stringResource(Res.string.club_event_field_kind_sport),
            state.kindSummary.string(),
            open == KIND,
            { toggle(KIND) },
        ) {
            KindFields(state)
        }
        AppStripDivider()
        AppSummaryStrip(stringResource(Res.string.club_event_field_when), state.whenSummary.string(), open == WHEN, { toggle(WHEN) }) {
            WhenFields(state)
        }
        AppStripDivider()
        AppSummaryStrip(
            stringResource(Res.string.club_event_field_meeting_point),
            state.meetingSummary.string(),
            open == MEETING,
            { toggle(MEETING) },
        ) {
            MeetingFields(state)
        }
        AppStripDivider()
        AppSummaryStrip(stringResource(Res.string.club_event_field_route), state.routeText.string(), open == ROUTE, { toggle(ROUTE) }) {
            RouteField(state)
        }
        AppStripDivider()
        AppSummaryStrip(
            stringResource(Res.string.club_event_field_pace_groups),
            state.paceGroupsSummary.string(),
            open == PACE,
            { toggle(PACE) },
        ) {
            PaceGroupFields(state)
        }
        AppStripDivider()
        AppSummaryStrip(stringResource(Res.string.club_event_field_cap), state.capText.string(), open == CAP, { toggle(CAP) }) {
            CapField(state)
        }
        if (state.offersWeekly) {
            AppStripDivider()
            AppSwitchRow(
                stringResource(Res.string.club_event_field_weekly),
                state.weekly,
                { state.eventSink(ClubEventEditEvent.WeeklyChanged(it)) },
                summary = stringResource(Res.string.club_event_field_weekly_line),
                placement = HighlightPlacement.Fill,
            )
        }
    }
}

/** The title and what the event says about itself. */
@Composable
private fun ColumnScope.TitleFields(state: ClubEventEditState) {
    AppTextField(
        state.title,
        Modifier.fillMaxWidth(),
        label = stringResource(Res.string.club_event_field_title),
        isError = state.titleLength > 0 && !state.titleValid,
        lineLimits = TextFieldLineLimits.SingleLine,
    )
    AppTextField(
        state.about,
        Modifier.fillMaxWidth(),
        label = stringResource(Res.string.club_event_field_description),
        isError = !state.aboutValid,
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3),
    )
}

/** The kind and the sport, each a row of chips. */
@Composable
private fun ColumnScope.KindFields(state: ClubEventEditState) {
    val send = state.eventSink
    ChipGroup(stringResource(Res.string.club_event_field_kind)) {
        state.kindOptions.forEach { kind ->
            AppFilterChip(
                selected = kind == state.kind,
                onClick = { send(ClubEventEditEvent.KindChanged(kind)) },
                label = { Text(ClubEventTexts.kind(kind).string()) },
            )
        }
    }
    ChipGroup(stringResource(Res.string.club_event_field_sport)) {
        state.sportOptions.forEach { sport ->
            AppFilterChip(
                selected = sport == state.sportGroup,
                onClick = { send(ClubEventEditEvent.SportChanged(sport)) },
                label = { Text(SegmentTexts.sportGroup(sport).string()) },
            )
        }
    }
}

/** A muted label over chips that wrap. */
@Composable
private fun ChipGroup(label: String, chips: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlexBox(
            config = {
                wrap(FlexWrap.Wrap)
                gap(8.dp)
            },
        ) {
            chips()
        }
    }
}

/** The date, start and duration. */
@Composable
private fun ColumnScope.WhenFields(state: ClubEventEditState) {
    val send = state.eventSink
    var picking by remember { mutableStateOf(false) }
    AppItemRow(
        title = { Text(stringResource(Res.string.club_event_field_date), style = MaterialTheme.typography.bodyLarge) },
        onClick = { picking = true },
        placement = HighlightPlacement.Bleed,
        trailing = { Text(state.dateText.string(), style = MaterialTheme.typography.bodyLarge) },
    )
    MenuField(
        shown = state.startText.string(),
        label = stringResource(Res.string.club_event_field_start),
        items =
            state.startOptions
                .map { minute ->
                    AppMenuItem(state.startLabel(minute).string(), checked = minute == state.startMinute) {
                        send(ClubEventEditEvent.StartChanged(minute))
                    }
                }
                .toImmutableList(),
        modifier = Modifier.fillMaxWidth(),
    )
    MenuField(
        shown = state.durationText.string(),
        label = stringResource(Res.string.club_event_field_duration),
        items =
            state.durationOptions
                .map { minutes ->
                    AppMenuItem(state.durationLabel(minutes).string(), checked = minutes == state.durationMinutes) {
                        send(ClubEventEditEvent.DurationChanged(minutes))
                    }
                }
                .toImmutableList(),
        modifier = Modifier.fillMaxWidth(),
    )
    if (picking) {
        val clock = LocalClock.current
        val zone = LocalTimeZone.current
        val future = remember(clock, zone) { DateBounds(minDateMillis = clock.todayIn(zone).toPickerMillis()) }
        AppDatePickerDialog(
            initialSelectedDateMillis = state.date.toPickerMillis(),
            selectableDates = future,
            onConfirm = { millis ->
                millis?.let { send(ClubEventEditEvent.DateChanged(pickedDate(it))) }
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}

/** A place search, its pin on the map, its name, and the time zone muted under them, changed only when asked. */
@Composable
private fun ColumnScope.MeetingFields(state: ClubEventEditState) {
    val send = state.eventSink
    AppTextField(
        state.placeSearch.query,
        Modifier.fillMaxWidth(),
        label = stringResource(Res.string.club_event_field_place_search),
        lineLimits = TextFieldLineLimits.SingleLine,
        trailingIcon = { if (state.placeSearch.searching) AppProgressIndicator(small = true) },
    )
    PlaceSearchResults(state.placeSearch)
    val circle = state.pinCircle
    val bounds = state.pinBounds
    if (circle != null && bounds != null) {
        CirclesMap(persistentListOf(circle), bounds, ClubEventTexts.meetHere.string(), height = 160.dp)
    }
    AppTextField(
        state.meetingName,
        Modifier.fillMaxWidth(),
        label = stringResource(Res.string.club_event_field_meeting_name),
        lineLimits = TextFieldLineLimits.SingleLine,
    )
    var changingZone by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            state.zoneLine.string(),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!changingZone) {
            AppTextButton({ changingZone = true }) { Text(stringResource(Res.string.club_event_zone_change)) }
        }
    }
    if (changingZone) {
        SearchableMenuField(
            selected = state.timeZone,
            label = stringResource(Res.string.club_event_field_zone),
            options = { typed -> state.zones.filter { typed.isNullOrBlank() || it.contains(typed, ignoreCase = true) } },
            optionLabel = { it },
            onPick = { send(ClubEventEditEvent.ZoneChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** No route, or one of the organiser's starred segments. */
@Composable
private fun RouteField(state: ClubEventEditState) {
    val send = state.eventSink
    MenuField(
        shown = state.routeText.string(),
        label = stringResource(Res.string.club_event_field_route),
        items =
            (listOf(AppMenuItem(state.routeNone.string(), checked = state.route == null) { send(ClubEventEditEvent.RouteChosen(null)) }) +
                    state.routes.map { route ->
                        AppMenuItem(route.name, checked = route.uri == state.route?.uri) { send(ClubEventEditEvent.RouteChosen(route.uri)) }
                    })
                .toImmutableList(),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** No cap, or how many may answer Going before the rest wait. */
@Composable
private fun CapField(state: ClubEventEditState) {
    val send = state.eventSink
    MenuField(
        shown = state.capText.string(),
        label = stringResource(Res.string.club_event_field_cap),
        items =
            (listOf(AppMenuItem(state.capNone.string(), checked = state.cap == null) { send(ClubEventEditEvent.CapChanged(null)) }) +
                    state.capOptions.map { cap ->
                        AppMenuItem(state.capChoice(cap).string(), checked = cap == state.cap) { send(ClubEventEditEvent.CapChanged(cap)) }
                    })
                .toImmutableList(),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The pace groups: a name and a pace each, Remove, and Add while fewer than the most. */
@Composable
private fun ColumnScope.PaceGroupFields(state: ClubEventEditState) {
    val send = state.eventSink
    val units = LocalUnitSystem.current
    state.paceGroups.forEachIndexed { index, group ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AppTextField(
                group.name,
                Modifier.weight(1f),
                label = stringResource(Res.string.club_event_field_pace_group_name),
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            AppIconButton(
                AppIcon.Close,
                stringResource(Res.string.club_event_field_pace_group_remove),
                { send(ClubEventEditEvent.RemovePaceGroup(index)) },
            )
        }
        MenuField(
            shown = state.paceLabel(group.pace, units).string(),
            label = stringResource(Res.string.club_event_field_pace),
            items =
                (listOf<Int?>(null) + state.paceOptions(units))
                    .map { pace ->
                        AppMenuItem(state.paceLabel(pace, units).string(), checked = pace == group.pace) {
                            send(ClubEventEditEvent.PaceChanged(index, pace))
                        }
                    }
                    .toImmutableList(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (state.canAddPaceGroup) {
        AppTextButton({ send(ClubEventEditEvent.AddPaceGroup) }) { Text(stringResource(Res.string.club_event_field_pace_group_add)) }
    }
}

private const val TITLE = "title"
private const val KIND = "kind"
private const val WHEN = "when"
private const val MEETING = "meeting"
private const val ROUTE = "route"
private const val PACE = "pace"
private const val CAP = "cap"

/** Save, naming what it posts: "Sat, Dec 6 · 2 pace groups · for members". */
@Composable
private fun SaveBar(state: ClubEventEditState) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).navigationBarsPadding().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(state.publishLine.string(), style = MaterialTheme.typography.titleSmall)
            Text(
                state.publishParts.string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppButton(onClick = { state.eventSink(ClubEventEditEvent.Save) }, enabled = state.canSave) {
            Text(stringResource(Res.string.club_event_save))
        }
    }
}
