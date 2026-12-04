package io.github.solcott.activitytracker.app.map

import io.github.solcott.activitytracker.app.ShownRoute
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport

object RouteMapSamples {
    /** A ride with its feed card's three figures (Distance, Time, Speed) in the card under the map. */
    private val content =
        RouteMapContent(
            ShownRoute(Fixed.POLYLINE, gaps = null, ends = null),
            "Morning Ride",
            ActivityType(Sport.RIDE),
            record = fakeActivityRecord(),
        )

    val all: Map<String, RouteMapState>
        get() = contentSamples(null, content) { RouteMapState(it) }

    /** A route the viewer may see without the ride's record: the map fills the page, with no card under it. */
    val noFigures: RouteMapState
        get() = RouteMapState(ContentStates.loaded(content.copy(record = null)))

    /** Every shared sample and the one without figures, for the native page's previews and snapshots. */
    val variants: Map<String, RouteMapState>
        get() = all + mapOf("noFigures" to noFigures)
}
