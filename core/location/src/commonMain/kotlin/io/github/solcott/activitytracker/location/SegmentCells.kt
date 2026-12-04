package io.github.solcott.activitytracker.location

/**
 * The grid the AppView indexes segments and segment tracks by, to find which may meet: cells of 0.01° (about 1.1 km), each packed into one
 * `Long` as `latCell * 100_000 + lngCell`.
 */
object SegmentCells {
    const val CELLS_PER_DEGREE = 100

    /** How near a cell's edge a point must be for the neighbouring cell to count too, in meters. */
    const val MARGIN_M = 30.0

    private val grid = DegreeGrid(CELLS_PER_DEGREE)

    fun cellOf(lat: Double, lng: Double): Long = grid.cellOf(lat, lng)

    /** The cell of [point] and of each neighbour within [margin] meters of it. */
    fun cellsOf(point: GeoPoint, margin: Double = MARGIN_M): Set<Long> = grid.cellsOf(point, margin)

    /** The cells [line] passes through, sampled every [SegmentGeometry.REFERENCE_SPACING_M], each with its neighbours within [margin]. */
    fun cellsOf(line: List<GeoPoint>, margin: Double = MARGIN_M): Set<Long> =
        SegmentGeometry.resample(line).flatMapTo(mutableSetOf()) { cellsOf(it, margin) }

    /** Every cell a box in degrees covers. */
    fun cellsIn(minLat: Double, minLng: Double, maxLat: Double, maxLng: Double): List<Long> = grid.cellsIn(minLat, minLng, maxLat, maxLng)
}
