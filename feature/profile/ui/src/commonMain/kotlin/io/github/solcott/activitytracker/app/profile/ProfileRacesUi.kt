package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ClubEventCard
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupRow
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.string

/**
 * A race organizer's races the viewer may see (clubs/organization-accounts), paged, as the club's event rows with their Race and Live
 * marks, past ones muted, with no answer, under a Past heading; "No races yet" with none.
 */
internal fun LazyListScope.racesSection(state: ProfileState) {
    val retry = { state.eventSink(ProfileEvent.RetryRaces) }
    pagedRefreshStatus(state.races, UiError.Kind.LoadClubEvents, retry)
    itemsIndexed(state.races.items, key = { _, race -> "race:${race.uri.value}" }) { index, race ->
        val now = LocalClock.current.now()
        Column {
            // "Past" over the first race that has ended, as a club's Events heads its past events.
            val heading = state.raceHeading(index, now)
            heading?.let { AppGroupHeader(it.string(), inset = 0.dp) }
            AppGroupRow(first = index == 0 || heading != null, inset = 0.dp) {
                ClubEventCard(
                    race,
                    onClick = { state.eventSink(ProfileEvent.OpenRace(race.uri.value)) },
                    past = state.isPastRace(race, now),
                )
            }
        }
    }
    pagedFooter(state.races, UiError.Kind.LoadClubEvents, retry) {
        Text(state.racesEmpty.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
