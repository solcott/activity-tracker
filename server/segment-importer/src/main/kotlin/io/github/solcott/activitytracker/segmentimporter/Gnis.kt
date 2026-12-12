package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentCells
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.e7ToDegrees
import io.github.solcott.activitytracker.location.toE7

/** How a GNIS summit is credited and licensed: USGS data is in the US public domain. */
internal const val GNIS_ATTRIBUTION = "U.S. Geological Survey, Geographic Names Information System"
private const val GNIS_LICENSE = "CC0-1.0"

/** How near an OSM summit a GNIS summit is the same peak, so only the OSM one is kept, in meters. */
internal const val GNIS_DUPLICATE_M = 100.0

private const val SUMMIT_CLASS = "Summit"

/**
 * The summits in a USGS GNIS Domestic Names file's [lines] (sites/site-import): pipe-delimited with a header row, whose columns are found
 * by name (`feature_id`, `feature_name`, `feature_class`, `prim_lat_dec`, `prim_long_dec`, per USGS's GNIS_file_format.pdf, and
 * `elev_in_m`, which the older national file had and today's doesn't), case ignored. A row of class Summit with a name and a position
 * becomes a `summit` under `gnis-<feature id>`, so a newer file keeps its id, with a 30 m radius, its elevation when given and in range,
 * and the USGS credit. Throws [IllegalArgumentException] when a column it needs is missing.
 */
internal fun readGnisSummits(lines: Sequence<String>): List<SiteEntry> {
    val iterator = lines.filter { it.isNotBlank() }.iterator()
    require(iterator.hasNext()) { "an empty GNIS file" }
    val header = iterator.next().removePrefix("﻿").split('|').map { it.trim().lowercase() }
    fun column(name: String) = header.indexOf(name).also { require(it >= 0) { "the GNIS file has no $name column" } }
    val id = column("feature_id")
    val name = column("feature_name")
    val featureClass = column("feature_class")
    val lat = column("prim_lat_dec")
    val lng = column("prim_long_dec")
    val elevation = header.indexOf("elev_in_m")
    val summits = mutableListOf<SiteEntry>()
    for (line in iterator) {
        val fields = line.split('|')
        fun field(i: Int) = fields.getOrNull(i)?.trim().orEmpty()
        val featureId = field(id).toLongOrNull().takeIf { field(featureClass) == SUMMIT_CLASS }
        val named = field(name).takeIf { it.isNotEmpty() }
        val at = featureId?.let { positionOf(field(lat), field(lng)) }
        if (featureId == null || named == null || at == null) continue
        summits +=
            SiteEntry(
                "gnis-$featureId",
                named,
                at.lat.toE7(),
                at.lng.toE7(),
                SiteKind.boundsOf(SiteKind.SUMMIT).default,
                SegmentSource.AGENCY,
                GNIS_LICENSE,
                kind = SiteKind.SUMMIT,
                elevation = if (elevation < 0) null else siteElevationOf(field(elevation)),
                attribution = GNIS_ATTRIBUTION,
            )
    }
    return summits
}

/** A position from GNIS's decimal degrees, or null when they're missing, out of range or GNIS's 0, 0 for an unknown one. */
private fun positionOf(lat: String, lng: String): GeoPoint? {
    val la = lat.toDoubleOrNull()
    val lo = lng.toDoubleOrNull()
    if (la == null || lo == null) return null
    val inRange = la in LATITUDES && lo in LONGITUDES
    val known = la != 0.0 || lo != 0.0
    return GeoPoint(la, lo).takeIf { inRange && known }
}

private val LATITUDES = -90.0..90.0
private val LONGITUDES = -180.0..180.0

/** [gnis]'s summits that no OSM summit in [osm] lies within [GNIS_DUPLICATE_M] of. */
internal fun gnisSummitsBesides(gnis: List<SiteEntry>, osm: List<SiteEntry>): List<SiteEntry> {
    val summits = osm.filter { it.kind == SiteKind.SUMMIT }.map { GeoPoint(it.lat.e7ToDegrees(), it.lon.e7ToDegrees()) }
    // The AppView's segment cells (0.01°), floored, so the cells either side of 0° stay apart; a GNIS summit looks in every cell within
    // GNIS_DUPLICATE_M of it.
    val grid = summits.groupBy { SegmentCells.cellOf(it.lat, it.lng) }
    return gnis.filter { entry ->
        val at = GeoPoint(entry.lat.e7ToDegrees(), entry.lon.e7ToDegrees())
        SegmentCells.cellsOf(at, GNIS_DUPLICATE_M).none { cell ->
            grid[cell].orEmpty().any { SegmentGeometry.distanceMeters(it, at) <= GNIS_DUPLICATE_M }
        }
    }
}
