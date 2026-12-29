package io.github.solcott.activitytracker.app.layout

/** The fills of a route map's markers, as ARGB, the same on every map and line preview. */
object RouteMarkerColors {
    const val START: Long = 0xFF43A047

    const val END: Long = 0xFFE53935

    /** A break in the line: apart from the route's colour, the start's and the end's. */
    const val BREAK: Long = 0xFFFFA000
}
