package io.github.solcott.activitytracker.app.explore

import io.github.solcott.activitytracker.app.MapSegmentLine
import io.github.solcott.activitytracker.app.browse.MapPlaceMark
import io.github.solcott.activitytracker.app.segment.BrowseRow
import io.github.solcott.activitytracker.app.segment.SurfaceClass
import io.github.solcott.activitytracker.app.segment.mapSegmentLines
import io.github.solcott.activitytracker.app.site.SiteBrowseTexts
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.pointE7
import io.github.solcott.activitytracker.location.siteOutline
import kotlin.math.roundToInt

// Where Explore's places are, how a map draws them, and the order they're listed in (places/explore).

/** What a place is ordered by among equally near ones, and matched by. */
internal val ExplorePlace.sortName: String
    get() =
        when (this) {
            is ExplorePlace.Trail ->
                when (val row = row) {
                    is BrowseRow.Path -> row.path.name
                    is BrowseRow.Group -> row.group.shown.currentName
                }
            is ExplorePlace.Site -> site.currentName
        }

/** Whether the place is of [surface]: only a trail has one, so every place is when it's null. */
internal fun ExplorePlace.hasSurface(surface: SurfaceClass?): Boolean =
    surface == null || (this as? ExplorePlace.Trail)?.row?.hasSurface(surface) == true

/** The place with its trail's row [transform]ed; a site as it is. */
internal fun ExplorePlace.mapRow(transform: (BrowseRow) -> BrowseRow): ExplorePlace =
    if (this is ExplorePlace.Trail) copy(row = transform(row)) else this

/** The place's lines on the map: a trail's own, or a site's radius as a closed outline. */
internal fun ExplorePlace.mapLines(): List<MapSegmentLine> =
    when (this) {
        is ExplorePlace.Trail -> row.mapSegmentLines()
        // Its mark at the centre holds a cave's line arrow, so the outline carries none (sites/cave-dive-sites).
        is ExplorePlace.Site ->
            listOf(MapSegmentLine(site.uri.value, siteOutline(site.record.lat, site.record.lng, site.record.radius), trail = false))
    }

/** A site's mark at its centre, the one its row leads with; null for a trail, whose line is its mark. */
internal fun ExplorePlace.mapMark(): MapPlaceMark? =
    (this as? ExplorePlace.Site)?.let { MapPlaceMark(key.value, site.centre, SiteBrowseTexts.mark(site)) }

/** Every position of the place, for framing it on the map; null when its line doesn't decode. */
internal fun ExplorePlace.points(): List<GeoPoint>? =
    when (this) {
        is ExplorePlace.Trail ->
            when (val row = row) {
                is BrowseRow.Path -> row.path.lines.flatMap { SegmentGeometry.decodePolyline(it).orEmpty() }.takeIf { it.isNotEmpty() }
                is BrowseRow.Group -> SegmentGeometry.decodePolyline(row.group.shown.record.line)
            }
        is ExplorePlace.Site -> listOf(site.centre)
    }

/**
 * How close the place comes to [centre] in metres, the same in its row and on its card: a trail by the nearest point of all its lines, not
 * only of the segments an area read, and a segment group by its nearest run. A line that doesn't decode is furthest.
 */
internal fun ExplorePlace.metersTo(centre: GeoPoint): Int {
    val group = ((this as? ExplorePlace.Trail)?.row as? BrowseRow.Group)?.group
    if (group != null) return group.members.minOf { it.metersTo(centre) }
    return points()?.minOfOrNull { SegmentGeometry.distanceMeters(it, centre) }?.roundToInt() ?: Int.MAX_VALUE
}

/** How close [this] segment's line comes to [centre], to its nearest point; unknown lines are furthest. */
internal fun SegmentView.metersTo(centre: GeoPoint): Int =
    SegmentGeometry.decodePolyline(record.line)?.minOfOrNull { SegmentGeometry.distanceMeters(it, centre) }?.roundToInt() ?: Int.MAX_VALUE

internal fun SiteView.metersTo(centre: GeoPoint): Int = SegmentGeometry.distanceMeters(this.centre, centre).roundToInt()

private val SiteView.centre: GeoPoint
    get() = pointE7(record.lat, record.lng)

/** Nearest first, and by name among equally near ones. */
internal fun List<FoundPlace>.nearestFirst(): List<FoundPlace> =
    sortedWith(compareBy<FoundPlace> { it.metersAway ?: Int.MAX_VALUE }.thenBy { it.place.sortName })

/**
 * One page of name results from both searches' own, each already in the AppView's order: how well its name matches [q] ([matchRank]), then
 * how near [centre] it is. Each search keeps its own order, and at every step the better of the two next ones comes first; a trail before a
 * site when they tie.
 */
internal fun mergeNamed(trails: List<ExplorePlace>, sites: List<ExplorePlace>, q: String, centre: GeoPoint?): List<ExplorePlace> {
    if (trails.isEmpty() || sites.isEmpty()) return trails + sites
    val order = compareBy<Ranked>({ it.match }, { it.away })
    fun ranked(places: List<ExplorePlace>) =
        ArrayDeque(places.map { Ranked(it, matchRank(it.sortName, q), if (centre == null) 0 else it.metersTo(centre)) })
    val left = ranked(trails)
    val right = ranked(sites)
    return buildList {
        while (left.isNotEmpty() && right.isNotEmpty()) {
            val next = if (order.compare(left.first(), right.first()) <= 0) left else right
            add(next.removeAt(0).place)
        }
        (left + right).mapTo(this) { it.place }
    }
}

private class Ranked(val place: ExplorePlace, val match: Int, val away: Int)

/** How well [name] matches [q], as the AppView orders matches: 0 the whole name, 1 its start, 2 a word's start, 3 anywhere. */
internal fun matchRank(name: String, q: String): Int {
    val text = name.lowercase()
    val query = q.trim().lowercase()
    return when {
        text == query -> 0
        text.startsWith(query) -> 1
        text.contains(" $query") -> 2
        else -> ANYWHERE
    }
}

/** The weakest match: the query is somewhere inside a word. */
private const val ANYWHERE = 3
