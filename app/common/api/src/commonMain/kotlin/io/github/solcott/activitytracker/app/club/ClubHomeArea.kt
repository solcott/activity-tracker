package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.lexicon.app.ClubArea
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.activitytracker.location.e7ToDegrees

/** A club's home area as a map draws it, on About (clubs/club-page). */
object ClubHomeArea {
    /** [area] as a route map draws it, with no start or end markers; null for a box with no extent. */
    fun map(area: ClubArea): RouteMap? = outline(area)?.let { RouteMap.of(it, ends = RouteEnds.HIDDEN) }

    /** [area]'s box as an encoded polyline (precision 5, closed); null for a box with no extent. */
    fun outline(area: ClubArea): String? {
        if (area.maxLat <= area.minLat || area.maxLng <= area.minLng) return null
        val south = area.minLat.e7ToDegrees()
        val west = area.minLng.e7ToDegrees()
        val north = area.maxLat.e7ToDegrees()
        val east = area.maxLng.e7ToDegrees()
        val corners =
            listOf(GeoPoint(south, west), GeoPoint(north, west), GeoPoint(north, east), GeoPoint(south, east), GeoPoint(south, west))
        return TrackMath.encodePoints(corners)
    }
}
