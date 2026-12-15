package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.StatusBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.ImmutableList

// The club page's Our trails (clubs/trail-stewards): the trails and segments a steward club looks after in a Closed card then an Open
// card, then a race organizer's granted races' courses under each race's name (segments/trail-updates), each row opening the trail's page
// and, for a member who may post, its status pill opening the status sheet on it.

internal fun LazyListScope.trails(state: ClubState) {
    val retry = { state.eventSink(ClubEvent.RetryTrails) }
    item(key = "trails-head") {
        ContentStateLayout(state.trails, UiError.Kind.LoadClubTrails, retry) { groups ->
            Column {
                RefreshStatus(state.trails, UiError.Kind.LoadClubTrails, retry, Modifier.padding(horizontal = 16.dp))
                if (groups.isEmpty) {
                    EmptyListText(ClubStewardTexts.noTrails.string(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    val groups = state.trailGroups
    if (groups.closed.isNotEmpty()) {
        item(key = "trails-closed") { TrailGroup(state, groups.closedHeading.string(), groups.closed, first = true) }
    }
    if (groups.open.isNotEmpty()) {
        item(key = "trails-open") { TrailGroup(state, groups.openHeading.string(), groups.open, first = groups.closed.isEmpty()) }
    }
    // A race organizer's granted races, each course under the race's name (segments/trail-updates).
    groups.races.forEach { race -> item(key = "trails-race-${race.event}") { RaceGroup(state, race) } }
}

/** A race's course: its name and window as the heading, with Post for the course for posters, over its card of segment rows. */
@Composable
private fun RaceGroup(state: ClubState, race: ClubRaceTrails) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        AppSectionHeader(
            race.name,
            help = race.line.string(),
            trailing =
                if (state.canPostTrails) {
                    {
                        AppTextButton(onClick = { state.eventSink(ClubEvent.PostForRace(race.event)) }) { Text(race.post.string()) }
                    }
                } else null,
        )
        AppStripCard(race.rows) { _, row -> TrailRow(state, row) }
    }
}

/** A group's heading, with Post to several trailing the first for posters, over its card of rows. */
@Composable
private fun TrailGroup(state: ClubState, heading: String, rows: ImmutableList<ClubTrailRow>, first: Boolean) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        AppSectionHeader(
            heading,
            trailing =
                if (first && state.canPostTrails && state.trailGroups.hasStewardTrails) {
                    {
                        AppTextButton(onClick = { state.eventSink(ClubEvent.PostToSeveral) }) {
                            Text(ClubStewardTexts.postToSeveral.string())
                        }
                    }
                } else null,
        )
        AppStripCard(rows) { _, row -> TrailRow(state, row) }
    }
}

@Composable
private fun TrailRow(state: ClubState, row: ClubTrailRow) {
    val description = row.spoken.string()
    val change = row.changeStatus.string()
    val poster = state.canPostTrails
    AppListRow(
        title = row.name,
        summary = row.line.string(),
        onClick = { state.eventSink(ClubEvent.OpenTrail(row)) },
        placement = HighlightPlacement.Fill,
        // One stop for a screen reader: the row's sentence, and for posters a "Change status" action in place of the pill.
        modifier =
            Modifier.clearAndSetSemantics {
                contentDescription = description
                onClick { state.eventSink(ClubEvent.OpenTrail(row)).let { true } }
                if (poster) {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(change) {
                                state.eventSink(ClubEvent.ChangeTrailStatus(row.uri, row.race)).let { true }
                            },
                        )
                }
            },
        trailing = { TrailStatus(state, row) },
    )
}

/**
 * The row's status as a status badge (Closed in the error tint, Open with the check); for a poster it opens the status sheet ("Change
 * status"), with the touch target around it.
 */
@Composable
private fun TrailStatus(state: ClubState, row: ClubTrailRow) {
    if (state.canPostTrails) {
        Box(
            Modifier.minimumInteractiveComponentSize().clickable(role = Role.Button) {
                state.eventSink(ClubEvent.ChangeTrailStatus(row.uri, row.race))
            },
            contentAlignment = Alignment.Center,
        ) {
            StatusBadge(row.statusMark)
        }
    } else {
        StatusBadge(row.statusMark)
    }
}
