package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.FinishAmenities
import io.github.solcott.activitytracker.lexicon.app.PutAmenities
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidateRejection
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.StagedAmenity
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.e7ToDegrees
import io.github.solcott.activitytracker.location.toE7
import java.io.File
import java.io.Writer
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlinx.serialization.Serializable
import org.locationtech.jts.geom.Envelope
import org.locationtech.jts.index.strtree.STRtree

/**
 * How near what a region imports an amenity must lie to be kept (places/amenities): [LINE_M] of a segment candidate's or path's line;
 * parking, which lines every street, only [PARKING_END_M] of a line's end or a kept trailhead; and anything within a site's reach for its
 * kind ([of]). The AppView serves amenities by the same reaches, from the amenities kept here.
 */
internal object AmenityReach {
    const val LINE_M = 500.0
    const val PARKING_END_M = 300.0
    const val DIVE_FACILITY_M = 20_000.0
    const val DIVE_PARKING_M = 500.0
    const val TRAIL_SITE_M = 3_000.0

    /** The kinds a summit, pass or crag reaches. */
    val TRAIL_KINDS =
        setOf(
            AmenityKind.TRAILHEAD,
            AmenityKind.PARKING,
            AmenityKind.DRINKING_WATER,
            AmenityKind.TOILETS,
            AmenityKind.SHELTER,
            AmenityKind.HUT,
        )

    /** How far a site of [siteKind] reaches for an amenity of [kind], in meters; null when it doesn't. */
    fun of(siteKind: String, kind: String): Double? =
        when (siteKind) {
            SiteKind.DIVE ->
                when (kind) {
                    AmenityKind.DIVE_CENTRE,
                    AmenityKind.SLIPWAY -> DIVE_FACILITY_M
                    AmenityKind.PARKING -> DIVE_PARKING_M
                    else -> null
                }
            SiteKind.SUMMIT,
            SiteKind.PASS,
            SiteKind.CRAG -> TRAIL_SITE_M.takeIf { kind in TRAIL_KINDS }
            else -> null
        }

    /** The farthest a site of [siteKind] reaches for any kind; null when it reaches for none. */
    fun widest(siteKind: String): Double? = AmenityKind.all.mapNotNull { of(siteKind, it) }.maxOrNull()
}

/** A site an amenity may be kept for: its [kind] and centre. */
internal data class AmenitySite(val kind: String, val at: GeoPoint)

/**
 * What a region imports, for [keptAmenities]: the [lines] of its segment candidates and paths (each path piece a line of its own), its
 * [sites], and of those lines the ones open to `paddle` ([paddleLines]).
 */
internal data class RegionPlaces(
    val lines: List<List<GeoPoint>>,
    val sites: List<AmenitySite>,
    val paddleLines: List<List<GeoPoint>> = emptyList(),
)

/**
 * [amenities] that are useful to something [places] holds, in their order: any within [AmenityReach.LINE_M] of a line, but parking only
 * within [AmenityReach.PARKING_END_M] of a line's end or of a trailhead kept here, and the whitewater kinds only within
 * [AmenityReach.LINE_M] of a line open to `paddle` (not of a bike path along the river); and any within a site's reach for its kind.
 */
internal fun keptAmenities(amenities: List<OsmAmenity>, places: RegionPlaces): List<OsmAmenity> {
    val lines = places.lines.filter { it.size >= 2 }
    val nearLine = StretchIndex(lines.mapIndexed { i, line -> TaggedLine(i, line) }, AmenityReach.LINE_M)
    val paddleLines = places.paddleLines.filter { it.size >= 2 }
    val nearPaddle =
        if (paddleLines.isEmpty()) null else StretchIndex(paddleLines.mapIndexed { i, line -> TaggedLine(i, line) }, AmenityReach.LINE_M)
    fun nearPaddleLine(amenity: OsmAmenity) = nearPaddle?.within(amenity.at, AmenityReach.LINE_M)?.isNotEmpty() == true
    val sites = Reaches(places.sites.mapNotNull { site -> AmenityReach.widest(site.kind)?.let { Reach(site.at, it, site) } })
    fun nearSite(amenity: OsmAmenity) =
        sites.any(amenity.at) { site, meters ->
            AmenityReach.of(site.kind, amenity.kind)?.let { meters <= it } == true
        }
    val kept =
        amenities.filterTo(mutableSetOf()) {
            when (it.kind) {
                AmenityKind.PARKING -> false
                in AmenityTags.WHITEWATER_KINDS -> nearPaddleLine(it)
                else -> nearLine.within(it.at, AmenityReach.LINE_M).isNotEmpty() || nearSite(it)
            }
        }
    val anchors = lines.flatMap { listOf(it.first(), it.last()) } + kept.filter { it.kind == AmenityKind.TRAILHEAD }.map { it.at }
    val parkingReach = Reaches(anchors.map { Reach(it, AmenityReach.PARKING_END_M, Unit) })
    return amenities.filter { amenity ->
        amenity in kept ||
            amenity.kind == AmenityKind.PARKING &&
                (parkingReach.any(amenity.at) { _, meters -> meters <= AmenityReach.PARKING_END_M } || nearSite(amenity))
    }
}

/** A point reaching [meters] around [at], carrying [tag]. */
private class Reach<T>(val at: GeoPoint, val meters: Double, val tag: T)

/** [reaches] in an STR-tree by the boxes they reach ([NearBox]), so a point is measured only against those whose box holds it. */
private class Reaches<T>(private val reaches: List<Reach<T>>) {
    private val tree =
        STRtree().apply {
            reaches.forEachIndexed { i, reach -> insert(NearBox.around(reach.at, reach.meters), i) }
            build()
        }

    /** Whether [test] holds for a reach whose box holds [point], given its tag and its distance from [point] in meters. */
    fun any(point: GeoPoint, test: (T, Double) -> Boolean): Boolean =
        reaches.isNotEmpty() &&
            tree.query(Envelope(point.lng, point.lng, point.lat, point.lat)).any { i ->
                val reach = reaches[i as Int]
                test(reach.tag, SegmentGeometry.distanceMeters(reach.at, point))
            }
}

/** The amenities file's format; bump it when what a line holds changes. */
internal const val AMENITIES_VERSION = 1

/** The first line of an amenities file. */
@Serializable
internal data class AmenitiesHeader(
    val region: String,
    /** When the OSM extract's data was current, from its header; null when it doesn't say. */
    val extractTimestamp: Instant? = null,
    val amenitiesVersion: Int,
)

/** An amenities file: its region and its amenities, each a line after the header as `putAmenities` takes it. */
internal data class AmenitiesFile(val region: String, val amenities: List<StagedAmenity>, val extractTimestamp: Instant? = null)

internal fun stagedOf(amenity: OsmAmenity): StagedAmenity =
    StagedAmenity(
        amenity.key,
        kind = amenity.kind,
        lat = amenity.at.lat.toE7(),
        lng = amenity.at.lng.toE7(),
        name = amenity.name,
        details = amenity.details,
    )

internal fun writeAmenities(out: Writer, file: AmenitiesFile) {
    out.appendLine(
        AtJson.encodeToString(AmenitiesHeader.serializer(), AmenitiesHeader(file.region, file.extractTimestamp, AMENITIES_VERSION)),
    )
    for (amenity in file.amenities) out.appendLine(AtJson.encodeToString(StagedAmenity.serializer(), amenity))
}

/** Reads an amenities file's [lines]; throws [IllegalArgumentException] for an empty file or one of another format version. */
internal fun readAmenities(lines: Sequence<String>): AmenitiesFile {
    val iterator = lines.filter { it.isNotBlank() }.iterator()
    require(iterator.hasNext()) { "an empty amenities file" }
    val header = AtJson.decodeFromString(AmenitiesHeader.serializer(), iterator.next())
    require(header.amenitiesVersion == AMENITIES_VERSION) {
        "an amenities file of format version ${header.amenitiesVersion}; this importer reads version $AMENITIES_VERSION"
    }
    val amenities = iterator.asSequence().map { AtJson.decodeFromString(StagedAmenity.serializer(), it) }.toList()
    return AmenitiesFile(header.region, amenities, header.extractTimestamp)
}

/**
 * Where a region's files are: `<dir>/<region>.ndjson`, `-paths.ndjson`, `-sites.ndjson`, and the `-amenities.ndjson` written beside them.
 */
internal data class RegionFiles(val dir: File, val region: String) {
    val candidates: File
        get() = File(dir, "$region.ndjson")

    val paths: File
        get() = File(dir, "$region-paths.ndjson")

    val sites: File
        get() = File(dir, "$region-sites.ndjson")

    val amenities: File
        get() = File(dir, "$region-amenities.ndjson")
}

/**
 * What [files] hold of [region]'s lines and sites: those of the candidates, paths and sites files that exist. Throws
 * [IllegalArgumentException] when none does, or one is of another region, before anything is read from the extract.
 */
internal fun regionPlaces(files: RegionFiles): RegionPlaces {
    val present = listOf(files.candidates, files.paths, files.sites).filter { it.isFile }
    require(present.isNotEmpty()) {
        "none of ${files.candidates}, ${files.paths} or ${files.sites}: run extract, extract --paths or extract-sites first"
    }
    fun checkRegion(file: File, region: String) = require(region == files.region) { "$file is of $region, not ${files.region}" }
    val lines = mutableListOf<List<GeoPoint>>()
    val paddleLines = mutableListOf<List<GeoPoint>>()
    if (files.candidates.isFile) {
        val read = files.candidates.bufferedReader().useLines { readCandidates(it) }
        checkRegion(files.candidates, read.region)
        for (candidate in read.candidates) {
            val line = SegmentGeometry.decodePolyline(candidate.line) ?: continue
            lines += line
            if (candidate.sport == SegmentSportGroup.PADDLE) paddleLines += line
        }
    }
    if (files.paths.isFile) {
        val read = files.paths.bufferedReader().useLines { readPaths(it) }
        checkRegion(files.paths, read.region)
        for (path in read.paths) {
            val pieces = path.lines.mapNotNull { SegmentGeometry.decodePolyline(it) }
            lines += pieces
            if (SegmentSportGroup.PADDLE in path.sports.orEmpty()) paddleLines += pieces
        }
    }
    val sites =
        if (files.sites.isFile) {
            val read = files.sites.bufferedReader().useLines { readSites(it) }
            checkRegion(files.sites, read.region)
            read.sites.map { AmenitySite(it.kind, GeoPoint(it.lat.e7ToDegrees(), it.lon.e7ToDegrees())) }
        } else emptyList()
    return RegionPlaces(lines, sites, paddleLines)
}

/**
 * `extract-amenities`: reads [pbf]'s amenities ([OsmReader.readAmenities]), keeps those near what [files]' region imports
 * ([keptAmenities]), and writes them to its amenities file.
 */
internal fun extractAmenities(pbf: File, files: RegionFiles) {
    val places = regionPlaces(files)
    val data = OsmReader.readAmenities(pbf)
    val all = data.amenities()
    val kept = keptAmenities(all, places)
    files.amenities.bufferedWriter().use { writeAmenities(it, AmenitiesFile(files.region, kept.map(::stagedOf), data.timestamp)) }
    val byKind = kept.groupingBy { it.kind }.eachCount()
    println(
        "Wrote ${kept.size} of ${all.size} amenities near ${places.lines.size} lines (${places.paddleLines.size} open to paddle) and " +
            "${places.sites.size} sites for ${files.region} " +
            "to ${files.amenities}: " +
            AmenityKind.all.joinToString { "${byKind[it] ?: 0} $it" },
    )
}

/** What OSM amenities are credited to, and their licence. */
internal const val AMENITY_SOURCE = "OpenStreetMap"

/** The dataset a region's amenities are staged as: `osm-<region>`. */
internal fun amenityDatasetOf(region: String): String = "osm-$region"

/** The run's revision: when it started, in UTC. */
private val AMENITY_REVISION = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)

/** What a finished `stage-amenities` run did. */
internal data class AmenityStageResult(
    val dataset: String,
    val revision: String,
    val staged: Int,
    val rejected: List<SegmentCandidateRejection>,
    val removed: Int,
)

/**
 * Stages [file] as one run of its region's dataset (places/amenities): every amenity in batches of [PutAmenities.MAX_AMENITIES] under one
 * revision, then the finish that removes the dataset's amenities of earlier runs. A failed batch throws before the finish, so a partial run
 * never removes anything; staging the whole file again replaces it.
 */
internal suspend fun stageAmenities(clients: Clients, file: AmenitiesFile, clock: Clock = Clock.System): AmenityStageResult {
    val dataset = amenityDatasetOf(file.region)
    require(dataset.length <= PutAmenities.MAX_DATASET_LENGTH) {
        "region ${file.region} makes a dataset id over ${PutAmenities.MAX_DATASET_LENGTH}"
    }
    val revision = AMENITY_REVISION.format(clock.now().toJavaInstant())
    val rejected = mutableListOf<SegmentCandidateRejection>()
    val finished = clients.asImporter {
        for (batch in file.amenities.chunked(PutAmenities.MAX_AMENITIES)) {
            rejected +=
                clients.appView
                    .procedure(
                        PutAmenities.method,
                        PutAmenities.Input(dataset, revision = revision, source = AMENITY_SOURCE, license = LICENSE_OSM, amenities = batch),
                    )
                    .rejected
        }
        clients.appView.procedure(FinishAmenities.method, FinishAmenities.Input(dataset, revision = revision))
    }
    return AmenityStageResult(dataset, revision, file.amenities.size - rejected.size, rejected, finished.removed)
}

/** Reads and stages [path], printing what happened. */
internal suspend fun stageAmenitiesFile(clients: Clients, path: File) {
    val file = path.bufferedReader().useLines { readAmenities(it) }
    val result = stageAmenities(clients, file)
    for (r in result.rejected) println("Rejected ${r.id}: ${r.reason}")
    println(
        "Staged ${result.staged} amenities for ${result.dataset} (revision ${result.revision}), ${result.rejected.size} rejected, " +
            "${result.removed} from earlier runs removed",
    )
}
