package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.PlaceRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string

/** The keys of the items [sitesReached] adds, in order, so a page's keys follow its list. */
internal fun sitesReachedKeys(state: ActivityDetailPage): List<String> = buildList {
    if (SitesReachedTexts.crag(state.activity) != null) add(CRAG_KEY)
    if (!state.activity.ticks.isNullOrEmpty()) add(ROUTES_KEY)
    if (SitesReachedTexts.venue(state.activity) != null) add(VENUE_KEY)
    if (SitesReachedTexts.spot(state.activity) != null) add(SPOT_KEY) else if (state.canCreateSpot) add(SPOT_PROMPT_KEY)
    if (!state.activity.sitesReached.isNullOrEmpty()) add(SITES_REACHED_KEY)
}

/** The summits and passes the activity reached in a card after its segments (sites/summits); nothing when it reached none. */
internal fun LazyListScope.sitesReached(state: ActivityDetailPage) {
    // The crag climbed at, above Summits and passes (sites/crags).
    if (SitesReachedTexts.crag(state.activity) != null) item(key = CRAG_KEY) { CragCard(state) }
    // The routes ticked on it, under the crag, or alone when the viewer may see the ticks but not the map (climbing/route-ticks).
    if (!state.activity.ticks.isNullOrEmpty()) item(key = ROUTES_KEY) { RoutesCard(state) }
    // The indoor venue a session was at, in the same place (sites/venues).
    if (SitesReachedTexts.venue(state.activity) != null) item(key = VENUE_KEY) { VenueCard(state) }
    // The surf or swim spot a session visited, in the same place (sites/water-spots).
    if (SitesReachedTexts.spot(state.activity) != null) item(key = SPOT_KEY) { SpotCard(state) }
    // Its owner's spotless session or swim asks for one instead.
    else if (state.canCreateSpot) item(key = SPOT_PROMPT_KEY) { SpotPromptCard(state) }
    if (state.activity.sitesReached.isNullOrEmpty()) return
    item(key = SITES_REACHED_KEY) { SitesReachedCard(state) }
}

/**
 * The Summits and passes card under its heading, as the segments' and lifts' cards are: a place row per summit or pass in the order they
 * were reached, each with its granite mark, its name, what it is and how far in ("Summit · 1 h 52 min in"), and its elevation trailing; a
 * row opens the site's page.
 */
@Composable
internal fun SitesReachedCard(state: ActivityDetailPage, modifier: Modifier = Modifier) {
    val units = LocalUnitSystem.current
    val rows = remember(state.activity.sitesReached, units) { SitesReachedTexts.rows(state.activity, units) }
    Column(modifier.fillMaxWidth().testTag(SITES_REACHED_KEY)) {
        AppSectionHeader(SitesReachedTexts.title.string())
        AppCard {
            // The card's side padding, which each row's Fill highlight reaches past to the card's edges.
            Column(Modifier.padding(horizontal = CARD_PADDING, vertical = 8.dp)) {
                rows.forEach { row ->
                    PlaceRow(
                        row.name,
                        row.line,
                        Modifier.highlight(placement = HighlightPlacement.Fill)
                            .clickable(role = Role.Button) { state.eventSink(ActivityDetailEvent.OpenSite(row.uri)) }
                            .highlightInset(placement = HighlightPlacement.Fill),
                        mark = BrowseMark.Summit(pass = row.pass),
                        value = row.elevation,
                    )
                }
            }
        }
    }
}

/** The Crag card (sites/crags): the crag's place row with its sandstone mark, its name and its kicker and area; it opens the crag. */
@Composable
internal fun CragCard(state: ActivityDetailPage, modifier: Modifier = Modifier) {
    val row = remember(state.activity.site) { SitesReachedTexts.crag(state.activity) } ?: return
    Column(modifier.fillMaxWidth().testTag(CRAG_KEY)) {
        AppSectionHeader(SitesReachedTexts.cragTitle.string())
        AppCard {
            Column(Modifier.padding(horizontal = CARD_PADDING, vertical = 8.dp)) {
                PlaceRow(
                    row.name,
                    row.line,
                    Modifier.highlight(placement = HighlightPlacement.Fill)
                        .clickable(role = Role.Button) { state.eventSink(ActivityDetailEvent.OpenSite(row.uri)) }
                        .highlightInset(placement = HighlightPlacement.Fill),
                    mark = BrowseMark.Crag(boulder = SitesReachedTexts.isBoulderField(state.activity)),
                    value = row.elevation,
                )
            }
        }
    }
}

/**
 * The Spot card (sites/water-spots): the spot's place row with its sea-glass mark, its name, its kicker and break or water, and the time
 * spent inside trailing ("1 h 48 min in"); it opens the spot.
 */
@Composable
internal fun SpotCard(state: ActivityDetailPage, modifier: Modifier = Modifier) {
    val row = remember(state.activity.site, state.activity.siteInside) { SitesReachedTexts.spot(state.activity) } ?: return
    Column(modifier.fillMaxWidth().testTag(SPOT_KEY)) {
        AppSectionHeader(SitesReachedTexts.spotTitle.string())
        AppCard {
            Column(Modifier.padding(horizontal = CARD_PADDING, vertical = 8.dp)) {
                PlaceRow(
                    row.name,
                    row.line,
                    Modifier.highlight(placement = HighlightPlacement.Fill)
                        .clickable(role = Role.Button) { state.eventSink(ActivityDetailEvent.OpenSite(row.uri)) }
                        .highlightInset(placement = HighlightPlacement.Fill),
                    mark = BrowseMark.Water(SitesReachedTexts.spotGlyph(state.activity)),
                    value = row.elevation,
                )
            }
        }
    }
}

/**
 * The owner's prompt on a board session or open-water swim that visits no spot (sites/water-spots): Not at a spot yet, why to add one, and
 * Add spot, which opens the new spot form.
 */
@Composable
internal fun SpotPromptCard(state: ActivityDetailPage, modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth().testTag(SPOT_PROMPT_KEY)) {
        Column(Modifier.padding(CARD_PADDING), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                ActivityPageTexts.spotPromptTitle.string(),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(ActivityPageTexts.spotPromptLine(state.activity).string(), style = MaterialTheme.typography.bodyMedium)
            AppSecondaryButton(onClick = { state.eventSink(ActivityDetailEvent.CreateSpot) }) { Text(ActivityPageTexts.addSpot.string()) }
        }
    }
}

/** Where the prompt sits in the page's list, and where tests find it. */
internal const val SPOT_PROMPT_KEY = "spot-prompt"

/**
 * The Venue card (sites/venues): the venue's place row with its steel mark and lead facility's glyph, its name, its facilities, and for its
 * owner which of their sessions there it is trailing ("14th" over "your session"); it opens the venue.
 */
@Composable
internal fun VenueCard(state: ActivityDetailPage, modifier: Modifier = Modifier) {
    val row = remember(state.activity.site, state.activity.siteSession) { SitesReachedTexts.venue(state.activity) } ?: return
    Column(modifier.fillMaxWidth().testTag(VENUE_KEY)) {
        AppSectionHeader(SitesReachedTexts.venueTitle.string())
        AppCard {
            Column(Modifier.padding(horizontal = CARD_PADDING, vertical = 8.dp)) {
                PlaceRow(
                    row.name,
                    row.line,
                    Modifier.highlight(placement = HighlightPlacement.Fill)
                        .clickable(role = Role.Button) { state.eventSink(ActivityDetailEvent.OpenSite(row.uri)) }
                        .highlightInset(placement = HighlightPlacement.Fill),
                    mark = BrowseMark.Venue(SitesReachedTexts.venueGlyph(state.activity)),
                    value = row.elevation,
                )
            }
        }
    }
}

/** Where the Venue card sits in the page's list, and where tests find it. */
internal const val VENUE_KEY = "venue"

/** Where the Spot card sits in the page's list, and where tests find it. */
internal const val SPOT_KEY = "spot"

/** Where the Crag card sits in the page's list, and where tests find it. */
internal const val CRAG_KEY = "crag"

/** Where the card sits in the page's list, and where tests find it. */
internal const val SITES_REACHED_KEY = "sites-reached"
