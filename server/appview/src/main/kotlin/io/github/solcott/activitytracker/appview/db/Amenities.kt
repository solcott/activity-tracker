package io.github.solcott.activitytracker.appview.db

import org.jetbrains.exposed.v1.core.Table

/**
 * OpenStreetMap amenities (places/amenities): public reference data the segment importer stages per region (`importer.putAmenities`,
 * `finishAmenities`; `AmenityStore`), never records and with no author. A row is one [dataset]'s (the region's) OSM element [key] of one
 * known [kind]; [revision] is the import run that last staged it. [cell] is its position's `SegmentCells.cellOf`, [details] the known tags
 * as `feed.defs#amenityDetails` JSON (null when none), [importedAt] when the run that staged it began, in epoch millis.
 */
object Amenities : Table("amenities") {
    val dataset = varchar("dataset", 64)
    val revision = varchar("revision", 64)
    val key = varchar("osm_key", 32)
    /** A known `feed.defs#amenityKind` value. */
    val kind = varchar("kind", 32)
    val name = varchar("amenity_name", 1000).nullable()
    val latE7 = integer("lat_e7")
    val lngE7 = integer("lng_e7")
    val cell = long("cell")
    val details = text("details").nullable()
    val dataSource = varchar("data_source", 1000)
    val license = varchar("license", 64)
    val importedAt = long("imported_at")
    override val primaryKey = PrimaryKey(dataset, key, kind)
}
