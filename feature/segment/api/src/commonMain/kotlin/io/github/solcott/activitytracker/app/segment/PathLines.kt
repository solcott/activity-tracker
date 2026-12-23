package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.location.SegmentGeometry

// How a trail, road or segment is drawn on a map of many lines, for Explore (places/explore) and a Trail page (segments/path-page).

/** A segment's precision-6 [line] at precision 5, for the maps; null when it doesn't decode. */
fun mapLine(line: String): String? = SegmentGeometry.decodePolyline(line)?.let(SegmentGeometry::toPrecision5)

/** [this] row's lines as a map draws them, each keyed by the row: a path's pieces, or a group's shown segment's line. */
fun BrowseRow.mapSegmentLines(): List<MapSegmentLine> =
    when (this) {
        is BrowseRow.Path ->
            path.lines.mapNotNull { piece ->
                mapLine(piece)?.let { MapSegmentLine(key.value, it, rating = rating, downstream = path.kind == PathKind.RIVER) }
            }
        is BrowseRow.Group -> listOfNotNull(group.shown.mapSegmentLine())
    }

/** [this] segment as a map draws it; null when its line doesn't decode. */
fun SegmentView.mapSegmentLine(): MapSegmentLine? =
    mapLine(record.line)?.let {
        MapSegmentLine(uri.value, it, lift = SegmentKind.of(record.kind) == SegmentKind.LIFT, rating = TrailRating.of(this))
    }
