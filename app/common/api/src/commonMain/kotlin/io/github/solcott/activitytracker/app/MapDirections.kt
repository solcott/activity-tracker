package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.location.GeoPoint

/**
 * A link that opens directions to a point in the platform's maps (a club event's meeting point, an amenity, places/amenities): Google Maps'
 * `dir` URL, which Google Maps, Apple Maps' handoff and a browser all answer.
 */
object MapDirections {
    /** Directions to [point]. */
    fun to(point: GeoPoint): String = to(point.lat, point.lng)

    /** Directions to [lat], [lng] in degrees. */
    fun to(lat: Double, lng: Double): String = "https://www.google.com/maps/dir/?api=1&destination=$lat,$lng"
}
