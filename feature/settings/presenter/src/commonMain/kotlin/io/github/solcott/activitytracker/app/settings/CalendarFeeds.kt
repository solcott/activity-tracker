package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.lexicon.Did

/**
 * Calendar feed in Settings → Clubs (clubs/club-events): opening a club's fetches its private feed URL (the AppView makes one the first
 * time), and Reset replaces it once the athlete says yes, so calendars subscribed to the old one stop getting the club's events.
 */
@Composable
fun rememberCalendarFeeds(events: ClubEventRepository): CalendarFeedFields {
    val flights = rememberSingleFlight()
    var open by rememberRetained { mutableStateOf<String?>(null) }
    var url by rememberRetained { mutableStateOf<String?>(null) }
    var confirming by rememberRetained { mutableStateOf(false) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }

    fun fetch(club: String, reset: Boolean) {
        error = null
        flights.launch(Fetching) {
            runSuspendCatching { if (reset) events.resetCalendarFeed(Did(club)) else events.calendarFeed(Did(club)) }
                .onSuccess { if (open == club) url = it }
                .onFailure {
                    if (open == club) error = uiErrorOf(if (reset) UiError.Kind.ResetCalendarFeed else UiError.Kind.LoadCalendarFeed, it)
                }
        }
    }

    return CalendarFeedFields(
        open = open,
        url = url,
        loading = flights.isRunning(Fetching),
        confirmingReset = confirming,
        error = error,
    ) { event ->
        when (event) {
            is CalendarFeedEvent.Toggle ->
                if (open == event.club) {
                    open = null
                } else {
                    open = event.club
                    url = null
                    fetch(event.club, reset = false)
                }
            CalendarFeedEvent.AskReset -> if (url != null) confirming = true
            is CalendarFeedEvent.ConfirmReset -> {
                confirming = false
                if (event.yes) open?.let { fetch(it, reset = true) }
            }
            CalendarFeedEvent.Retry -> open?.let { fetch(it, reset = false) }
        }
    }
}

/** A fetch or reset on its way. */
private object Fetching
