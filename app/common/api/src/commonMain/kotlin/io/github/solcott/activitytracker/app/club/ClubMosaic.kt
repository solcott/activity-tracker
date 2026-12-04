package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.RouteEnds
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.lexicon.app.ClubArea
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.activitytracker.location.e7ToDegrees

/**
 * A club page's header mosaic (clubs/club-page, design D9), the activity page's laid out for a club: its [cover] photo as the large tile
 * and its home area's map beside it, or either alone filling the width. Both UIs lay the tiles out; this decides what they hold.
 *
 * @property cover the cover photo's URL, or null for none.
 * @property outline the home area's box as an encoded polyline (precision 5, closed), or null for none.
 */
@Immutable
data class ClubMosaic(val cover: String?, val outline: String?) {
    /** The home area as a route map draws it, with no start or end markers; null without an area. */
    val map: RouteMap?
        get() = outline?.let { RouteMap.of(it, ends = RouteEnds.HIDDEN) }

    /** Both tiles show, the cover two thirds wide. */
    val both: Boolean
        get() = cover != null && outline != null

    companion object {
        /** The mosaic of a club's [cover] and home [area]; null with neither, when the header is a plain card. */
        fun of(cover: String?, area: ClubArea?): ClubMosaic? {
            val outline = area?.takeIf { it.maxLat > it.minLat && it.maxLng > it.minLng }?.let(::outlineOf)
            val photo = cover?.takeIf { it.isNotBlank() }
            if (photo == null && outline == null) return null
            return ClubMosaic(photo, outline)
        }

        private fun outlineOf(area: ClubArea): String {
            val south = area.minLat.e7ToDegrees()
            val west = area.minLng.e7ToDegrees()
            val north = area.maxLat.e7ToDegrees()
            val east = area.maxLng.e7ToDegrees()
            val corners =
                listOf(GeoPoint(south, west), GeoPoint(north, west), GeoPoint(north, east), GeoPoint(south, east), GeoPoint(south, west))
            return TrackMath.encodePoints(corners)
        }
    }
}
