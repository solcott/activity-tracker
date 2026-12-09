package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

class NearBoxTest {
    @Test
    fun holdsEveryPointWithinTheDistanceByEitherMetric() {
        val random = Random(7)
        repeat(20_000) {
            val lat = random.nextDouble(-89.0, 89.0)
            val center = GeoPoint(lat, random.nextDouble(-179.0, 179.0))
            val meters = random.nextDouble(0.5, 60.0)
            val box = NearBox.around(center, meters)
            // A point just inside the distance, in a random direction, by an overshooting guess and then the exact metrics.
            val bearing = random.nextDouble(0.0, 2 * PI)
            val scale = random.nextDouble(0.9, 1.0) * meters / 111_000.0
            val other = GeoPoint(lat + scale * cos(bearing), center.lng + scale * sin(bearing) / cos(lat * PI / 180).coerceAtLeast(1e-6))
            val near =
                SegmentGeometry.distanceMeters(center, other) <= meters || SegmentGeometry.toSegmentMeters(center, other, other) <= meters
            if (near) assertTrue(box.contains(other.lng, other.lat), "$center $other $meters")
        }
    }
}
