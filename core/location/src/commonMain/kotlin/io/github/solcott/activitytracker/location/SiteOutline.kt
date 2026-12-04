package io.github.solcott.activitytracker.location

private const val OUTLINE_POINTS = 48

/**
 * A site's radius as maps draw it: a closed precision-5 polyline of [OUTLINE_POINTS] points [radius] meters around ([latE7], [lngE7]), in
 * 1e-7 degrees ([TrackMath.circleRing]).
 */
fun siteOutline(latE7: Int, lngE7: Int, radius: Int): String =
    SegmentGeometry.toPrecision5(TrackMath.circleRing(pointE7(latE7, lngE7), radius.toDouble(), OUTLINE_POINTS))
