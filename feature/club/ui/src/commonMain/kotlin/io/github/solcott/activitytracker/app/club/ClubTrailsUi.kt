package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.StatusBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppRowGroup
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.underTabs
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.ImmutableList

// The club page's Our trails (clubs/trail-stewards): the trails and segments a steward club looks after, the closed then the
// open, then a race organizer's granted races' courses under each race's name (segments/trail-updates), each row opening the trail's page
// and, for a member who may post, its status pill opening the status sheet on it.

internal fun LazyListScope.trails(state: ClubState) {
    val retry = { state.eventSink(ClubEvent.RetryTrails) }
    item(key = "trails-head") {
        ContentStateLayout(state.trails, UiError.Kind.LoadClubTrails, retry, spinnerTop(state.trails)) { groups ->
            Column {
                RefreshStatus(
                    state.trails,
                    UiError.Kind.LoadClubTrails,
                    retry,
                    Modifier.padding(start = 16.dp, top = PageRhythm.UnderTabs, end = 16.dp),
                )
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
    val racesLead = groups.closed.isEmpty() && groups.open.isEmpty()
    groups.races.forEachIndexed { index, race ->
        item(key = "trails-race-${race.event}") { RaceGroup(state, race, first = racesLead && index == 0) }
    }
}

/** A race's course: its name and window as the heading, with Post for the course for posters, over its segment rows. */
@Composable
private fun RaceGroup(state: ClubState, race: ClubRaceTrails, first: Boolean) {
    AppRowGroup(
        race.rows,
        title = race.name,
        help = race.line.string(),
        trailing =
            if (state.canPostTrails) {
                { AppGroupAction(race.post.string(), onClick = { state.eventSink(ClubEvent.PostForRace(race.event)) }) }
            } else null,
        top = trailsTop(first, beside = state.canPostTrails),
    ) { _, row ->
        TrailRow(state, row)
    }
}

/** A group's heading, with Post to several trailing the first for posters, over its rows. */
@Composable
private fun TrailGroup(state: ClubState, heading: String, rows: ImmutableList<ClubTrailRow>, first: Boolean) {
    val posts = first && state.canPostTrails && state.trailGroups.hasStewardTrails
    AppRowGroup(
        rows,
        title = heading,
        trailing =
            if (posts) {
                { AppGroupAction(ClubStewardTexts.postToSeveral.string(), onClick = { state.eventSink(ClubEvent.PostToSeveral) }) }
            } else null,
        top = trailsTop(first, beside = posts),
    ) { _, row ->
        TrailRow(state, row)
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
        placement = HighlightPlacement.Row,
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

/** Over a group's heading: the [first] stands under the tabs, and a button [beside] a heading is the taller of the two. */
@Composable
@ReadOnlyComposable
private fun trailsTop(first: Boolean, beside: Boolean): Dp =
    when {
        !first -> PageRhythm.SectionGap
        beside -> underTabs(HEADING)
        else -> PageRhythm.UnderTabs
    }

private val HEADING = 26.dp
