package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.PlaceRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string

/** The summits and passes the activity reached in a card after its segments (sites/summits); nothing when it reached none. */
internal fun LazyListScope.sitesReached(state: ActivityDetailPage) {
    // The crag climbed at, above Summits and passes (sites/crags).
    if (SitesReachedTexts.crag(state.activity) != null) item(key = CRAG_KEY) { CragCard(state) }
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

/** Where the Crag card sits in the page's list, and where tests find it. */
internal const val CRAG_KEY = "crag"

/** Where the card sits in the page's list, and where tests find it. */
internal const val SITES_REACHED_KEY = "sites-reached"
