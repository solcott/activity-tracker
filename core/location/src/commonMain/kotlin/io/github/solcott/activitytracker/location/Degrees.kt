package io.github.solcott.activitytracker.location

// The flat approximations GeoBox, DegreeGrid and PathOverlap share. The AppView stores the cells DegreeGrid makes from them, so a change
// here would stop a stored cell matching. RouteCurve's mean-sphere degree is another figure, on purpose.

/** A degree of latitude's length in metres, and of longitude's at the equator. */
internal const val METERS_PER_DEGREE = 111_320.0

internal const val DEGREES_PER_HALF_TURN = 180.0

/** Near the poles a degree of longitude is taken as no shorter than this share of one at the equator. */
internal const val MIN_COS = 0.01
