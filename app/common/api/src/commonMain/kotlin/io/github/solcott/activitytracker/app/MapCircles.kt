package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TrackMath
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * A circle on a map, such as a privacy zone's: its [center], its [radiusMeters] on the ground, and the [label] drawn at its centre. Both
 * UIs draw it dashed in ink, the shared map as its [ring] of points and the native one as MapKit's `MapCircle`.
 */
@Immutable
data class MapCircle(val center: GeoPoint, val radiusMeters: Int, val label: AppText) {
    /** The circle as [steps] points around it on the ground, the first repeated last so a line through them closes. */
    fun ring(steps: Int = RING_STEPS): ImmutableList<GeoPoint> =
        TrackMath.circleRing(center, radiusMeters.toDouble(), steps).toImmutableList()

    private companion object {
        const val RING_STEPS = 64
    }
}

/** A place on a drawn map, in its units (dp, points) from its top-left corner. */
@Immutable data class MapOffset(val x: Double, val y: Double)
