package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.MapBounds
import io.github.solcott.activitytracker.app.MapCircle
import io.github.solcott.activitytracker.app.MapFrame
import io.github.solcott.activitytracker.lexicon.app.PrivacyZone
import io.github.solcott.activitytracker.location.GeoPoint
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * Privacy zones' map (profile/privacy-zones): each zone as a [MapCircle] at its stored centre with its radius, labelled with its name, and
 * the [bounds] fitted to every circle whole. The stored centre is the offset one, which is exactly the area hidden from others; the place
 * the athlete chose isn't kept, so it's never shown. Both UIs draw it, the shared map and MapKit, with a drawn stand-in where no tiles
 * load.
 */
@Immutable
data class ZonesMap(val circles: ImmutableList<MapCircle>, val bounds: MapBounds) {
    /** The camera that shows every circle whole on a map [width] by [height]. */
    fun frame(width: Double, height: Double): MapFrame = MapFrame.fit(bounds, width, height)

    /** What changes the framing: the circles' centres and radii (a new label doesn't move the map). */
    val key: String
        get() = circles.joinToString(";") { "${it.center.lat},${it.center.lng},${it.radiusMeters}" }

    companion object {
        /** The map of [zones], or null for none, when the page leaves the map out. */
        fun of(zones: List<PrivacyZone>): ZonesMap? {
            if (zones.isEmpty()) return null
            val circles = zones.mapIndexed { index, zone ->
                MapCircle(GeoPoint(zone.latitudeE7 / E7, zone.longitudeE7 / E7), zone.radiusMeters, ZoneTexts.privacyZoneName(zone, index))
            }
            return ZonesMap(circles.toImmutableList(), MapBounds.of(circles.flatMap { it.ring() }))
        }

        private const val E7 = 1e7
    }
}
