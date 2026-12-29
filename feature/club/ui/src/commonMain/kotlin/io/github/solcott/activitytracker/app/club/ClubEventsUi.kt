package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ClubEventCard
import io.github.solcott.activitytracker.app.ui.ClubEventDateRow
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.LoadMoreAtEnd
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.uistate.hasAnswer

// The club page's Events (clubs/club-events): New event, Upcoming with each series once, Past, and a series' dates in a sheet.

/**
 * Events under the control: New event for organisers, the upcoming events as rows (a weekly series once, at its next date, its row opening
 * the series' dates), then Past with the same rows muted; or, for a club without events, what a member is told and what an owner or admin
 * may do.
 */
internal fun LazyListScope.events(state: ClubState) {
    val note = state.eventsNote
    if (note != null) {
        item(key = "events-off") {
            ClubSpaceOff(
                note.string(),
                canTurnOn = state.canTurnOnEvents,
                needsClubSignIn = state.eventsNeedClubSignIn,
                signingIn = state.signingInAsClub,
                turningOn = state.turningOnEvents,
                turnOnLabel = ClubEventTexts.turnOn.string(),
                onTurnOn = { state.eventSink(ClubEvent.TurnOnEvents) },
                onSignIn = { state.eventSink(ClubEvent.SignInAsClub) },
            )
        }
        return
    }
    if (state.offersNewEvent || state.eventsNeedClubSignIn) {
        item(key = "new-event") { NewEvent(state) }
    }
    val retry = { state.eventSink(ClubEvent.RetryEvents) }
    item(key = "events-upcoming") { AppGroupHeader(ClubEventTexts.upcoming.string(), top = PageRhythm.GroupGap) }
    pagedRefreshStatus(state.events, UiError.Kind.LoadClubEvents, retry)
    itemsIndexed(state.events.items, key = { _, event -> "up-" + event.uri.value }) { index, event ->
        AppGroupRow(first = index == 0) {
            ClubEventCard(
                event,
                onClick = { state.eventSink(ClubEvent.OpenEvent(event.uri.value)) },
                onMoreDates = event.seriesId?.let { id -> { state.eventSink(ClubEvent.OpenSeries(id)) } },
            )
        }
    }
    pagedFooter(state.events, UiError.Kind.LoadClubEvents, onRetry = retry) { EmptyListText(ClubEventTexts.empty.string()) }
    if (!state.events.endReached) return
    item(key = "events-past") { AppGroupHeader(ClubEventTexts.past.string()) }
    itemsIndexed(state.pastEvents.items, key = { _, event -> "past-" + event.uri.value }) { index, event ->
        AppGroupRow(first = index == 0) {
            ClubEventCard(event, onClick = { state.eventSink(ClubEvent.OpenEvent(event.uri.value)) }, past = true)
        }
    }
    val past = state.pastEvents
    pagedFooter(
        past.hasAnswer,
        past.items.isEmpty(),
        past.refresh,
        past.append,
        UiError.Kind.LoadClubEvents,
        retry,
        empty = { EmptyListText(ClubEventTexts.pastEmpty.string()) },
        endReached = past.endReached,
        key = "past",
    )
}

/** New event for organisers, or the sign-in as the club it waits on. */
@Composable
private fun NewEvent(state: ClubState) {
    if (state.eventsNeedClubSignIn) {
        ClubSignInNote(state.signingInAsClub, onSignIn = { state.eventSink(ClubEvent.SignInAsClub) })
    } else {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
            AppButton(onClick = { state.eventSink(ClubEvent.NewEvent) }) { Text(ClubEventTexts.newEvent.string()) }
        }
    }
}

/** A weekly series' dates ("7 more dates"): compact rows, cancelled dates kept with their badge, each opening that date's event. */
@Composable
internal fun ClubEventSeriesSheet(state: ClubState) {
    val series = state.openSeries ?: return
    val close = { state.eventSink(ClubEvent.CloseSeries) }
    AppBottomSheet(onDismiss = close, sheetState = rememberAppSheetState()) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp)) {
            Text(series.name, style = MaterialTheme.typography.titleLarge)
            ClubEventTexts.seriesEvery(series)?.let {
                Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val list = rememberLazyListState()
        val retry = { state.eventSink(ClubEvent.LoadMoreSeries) }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = SHEET_LIST_MAX), list) {
            pagedRefreshStatus(state.seriesDates, UiError.Kind.LoadClubEvents, retry)
            items(state.seriesDates.items, key = { it.uri.value }) { date ->
                ClubEventDateRow(
                    date,
                    onClick = { state.eventSink(ClubEvent.OpenEvent(date.uri.value)) },
                    placement = HighlightPlacement.Gutter,
                )
            }
            pagedFooter(state.seriesDates, UiError.Kind.LoadClubEvents, onRetry = retry) {}
        }
        LoadMoreAtEnd(list, state.seriesDates.canLoadMore) { state.eventSink(ClubEvent.LoadMoreSeries) }
    }
}

private val SHEET_LIST_MAX = 480.dp
