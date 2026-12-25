package io.github.solcott.activitytracker.app.explore

import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.browse.MapPlaceMark
import io.github.solcott.activitytracker.app.segment.mapSegmentLines
import io.github.solcott.activitytracker.app.site.SiteBrowseTexts
import io.github.solcott.activitytracker.location.pointE7
import io.github.solcott.activitytracker.location.siteOutline

// How a map draws Explore's places (places/explore).

/** The place's lines on the map: a trail's own, or a site's radius as a closed outline. */
fun ExplorePlace.mapLines(): List<MapSegmentLine> =
    when (this) {
        is ExplorePlace.Trail -> row.mapSegmentLines()
        // Its mark at the centre holds a cave's line arrow, so the outline carries none (sites/cave-dive-sites).
        is ExplorePlace.Site ->
            listOf(MapSegmentLine(site.uri.value, siteOutline(site.record.lat, site.record.lng, site.record.radius), trail = false))
    }

/** A site's mark at its centre, the one its row leads with; null for a trail, whose line is its mark. */
fun ExplorePlace.mapMark(): MapPlaceMark? =
    (this as? ExplorePlace.Site)?.let { MapPlaceMark(key.value, pointE7(site.record.lat, site.record.lng), SiteBrowseTexts.mark(site)) }
