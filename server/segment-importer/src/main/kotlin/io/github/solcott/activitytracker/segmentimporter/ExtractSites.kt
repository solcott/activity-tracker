package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SiteAccess
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.SiteWater
import io.github.solcott.activitytracker.lexicon.app.boundsOf
import io.github.solcott.activitytracker.lexicon.app.isWater
import io.github.solcott.activitytracker.location.toE7
import java.io.File
import java.io.Writer
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The sites file's format, apart from the candidates file's; bump it when what a line holds changes. 2 added [SiteEntry.kind], 3
 * [SiteEntry.elevation] and [SiteEntry.attribution] (sites/summits), 4 [SiteEntry.diveType] and [SiteEntry.access] (cave-dive-sites), 5
 * [SiteEntry.climbing] (climbing-crags), 6 [SiteEntry.water] (water-spots), 7 [SiteEntry.routes] (climbing-route-ticks), 8
 * [SiteEntry.venue] (indoor-venues).
 */
internal const val SITES_VERSION = 8

/** The oldest sites file format this importer still reads: version 1's lines have no kind, and are dive sites. */
private const val OLDEST_SITES_VERSION = 1

/**
 * The radius of an OSM dive site [DiveSiteRadius] can't size, in meters: wide enough for a boat's drift or a late GPS fix at the surface.
 */
internal const val OSM_SITE_RADIUS_M = 150

/** The first line of a sites file. */
@Serializable
internal data class SitesHeader(
    val region: String,
    /** When the OSM extract's data was current, from its header; null when it doesn't say. */
    val extractTimestamp: Instant?,
    val sitesVersion: Int,
)

/** Each later line: one site, to publish as a `feed.site` of its [kind] under [id]. */
@Serializable
internal data class SiteEntry(
    /** From the OSM element's type and id alone, so a re-extract keeps it; a record key. */
    val id: String,
    val name: String,
    /** The centre, in degrees times 1e7. */
    val lat: Int,
    val lon: Int,
    /** In meters. */
    val radius: Int,
    val source: String,
    val license: String,
    /** The site's kind (sites/site-kinds); `dive` for a dive site, and for a line from a version 1 file, which has none. */
    val kind: String = SiteKind.DIVE,
    /** A summit's or pass's elevation in whole metres, when its source gives one; none for other kinds. */
    val elevation: Int? = null,
    /** The credit its source asks for, when it's an agency's (a GNIS summit's USGS credit). */
    val attribution: String? = null,
    /** A dive site's overhead type, `cave` or `cavern`, when its tags give one; none for other kinds. */
    val diveType: String? = null,
    /** How to get in (a fee, a permit, the operator), when its tags say. */
    val access: SiteAccess? = null,
    /** A crag's climbing details (styles, routes, grades, rock, area), when its tags give any; none for other kinds. */
    val climbing: SiteClimbing? = null,
    /** A surf or swim spot's water details (sports, break, water), when its tags give any; none for other kinds. */
    val water: SiteWater? = null,
    /** A crag's routes (climbing/route-records), published after it; none for other kinds. */
    val routes: List<RouteEntry>? = null,
    /** A venue's facilities and pool length (sites/venues); none for other kinds. */
    val venue: SiteVenue? = null,
)

private val json = Json { explicitNulls = false }

/**
 * Reads [pbf]'s dive sites, summits, passes, crags, surf and swim spots and indoor venues, adds [gnis]'s summits that no OSM summit already
 * covers and [wrecks]' NOAA charted wrecks that no OSM dive site already covers, no deeper than [wrecksMaxDepthM] (sites/site-import), and
 * writes them for [region] to [out]. With [wrecks], the NOAA wrecks left out for an OSM dive site of an agreeing name are listed in
 * [wreckReviewOf] ([out]).
 */
@Suppress("LongParameterList") // The extract and each optional source with its settings, as the command line gives them.
internal fun extractSites(
    pbf: File,
    region: String,
    out: File,
    gnis: File? = null,
    wrecks: File? = null,
    wrecksMaxDepthM: Int = NOAA_DEFAULT_MAX_DEPTH_M,
) {
    val data = OsmReader.readDiveSites(pbf)
    val dives = data.diveSites().map(::entryOf)
    val peaks = data.peaks().map(::entryOf)
    val osmCrags = data.crags()
    val routes = data.routes(osmCrags)
    val crags = entriesOf(osmCrags, routes)
    val spots = data.waterSpots().map(::entryOf)
    val venues = data.indoorVenues().map(::entryOf)
    val agency = gnis?.let { file -> file.bufferedReader().useLines { gnisSummitsBesides(readGnisSummits(it), peaks) } }.orEmpty()
    val names = NameAgreement(GenericWords.WRECKS)
    val noaa = wrecks?.let { file ->
        val sites = noaaWreckSites(file.bufferedReader().useLines { readNoaaWrecks(it) }, wrecksMaxDepthM, names)
        noaaWrecksBesides(sites, dives, names)
    }
    out.bufferedWriter().use {
        writeSites(it, region, data.timestamp, withDistinctIds(dives + peaks + crags + spots + venues + agency + noaa?.kept.orEmpty()))
    }
    if (noaa != null) wreckReviewOf(out).bufferedWriter().use { writeWreckReview(it, noaa.review) }
    println(
        "Wrote ${dives.size} dive sites, ${peaks.size} OSM summits and passes, ${crags.size} crags, " +
            "${spots.count { it.kind == SiteKind.SURF }} surf spots, ${spots.count { it.kind == SiteKind.SWIM }} swim spots, " +
            "${venues.size} venues" +
            (if (gnis != null) ", ${agency.size} GNIS summits" else "") +
            (if (noaa != null) " and ${noaa.kept.size} NOAA wrecks" else "") +
            " for $region to $out",
    )
    println("Kept ${routes.count} routes under ${routes.routes.size} crags; left out ${routes.orphans} routes under no crag")
    if (noaa != null) {
        println("Left ${noaa.duplicates} NOAA wrecks to OSM dive sites within 50 m")
        println("Left out ${noaa.review.size} NOAA wrecks near an OSM dive site of the same name, for review in ${wreckReviewOf(out)}")
    }
}

/** The NOAA wreck review report beside the sites file [out]: `<out without .ndjson>-wreck-review.tsv`. */
internal fun wreckReviewOf(out: File): File = File(out.absoluteFile.parentFile, "${out.name.removeSuffix(".ndjson")}-wreck-review.tsv")

/** The sites file: a header line, then one line per site, in the order given. */
internal fun writeSites(out: Writer, region: String, timestamp: Instant?, sites: List<SiteEntry>) {
    out.appendLine(json.encodeToString(SitesHeader.serializer(), SitesHeader(region, timestamp, SITES_VERSION)))
    for (site in sites) out.appendLine(json.encodeToString(SiteEntry.serializer(), site))
}

internal fun entryOf(peak: OsmPeak): SiteEntry =
    SiteEntry(
        siteIdOf(OsmMember.Type.NODE, peak.id),
        peak.name,
        peak.at.lat.toE7(),
        peak.at.lng.toE7(),
        SiteKind.boundsOf(peak.kind).default,
        SegmentSource.OSM,
        LICENSE_OSM,
        kind = peak.kind,
        elevation = peak.elevation,
    )

internal fun entryOf(site: OsmDiveSite): SiteEntry =
    SiteEntry(
        siteIdOf(site.type, site.id),
        site.name,
        site.at.lat.toE7(),
        site.at.lng.toE7(),
        site.radius,
        SegmentSource.OSM,
        LICENSE_OSM,
        kind = SiteKind.DIVE,
        diveType = site.diveType,
        access = site.access,
    )

internal fun entryOf(crag: OsmCrag): SiteEntry =
    SiteEntry(
        siteIdOf(crag.type, crag.id),
        crag.name,
        crag.at.lat.toE7(),
        crag.at.lng.toE7(),
        crag.radius,
        SegmentSource.OSM,
        LICENSE_OSM,
        kind = SiteKind.CRAG,
        climbing = crag.climbing.takeIf { it != SiteClimbing() },
    )

internal fun entryOf(spot: OsmWaterSpot): SiteEntry =
    SiteEntry(
        siteIdOf(spot.type, spot.id) + if (spot.kind == SiteKind.SWIM) SWIM_ID_SUFFIX else "",
        spot.name,
        spot.at.lat.toE7(),
        spot.at.lng.toE7(),
        spot.radius,
        SegmentSource.OSM,
        LICENSE_OSM,
        kind = spot.kind,
        water = spot.water.takeIf { SiteKind.isWater(spot.kind) },
    )

internal fun entryOf(venue: OsmIndoorVenue): SiteEntry =
    SiteEntry(
        siteIdOf(venue.type, venue.id),
        venue.name,
        venue.at.lat.toE7(),
        venue.at.lng.toE7(),
        venue.radius,
        SegmentSource.OSM,
        LICENSE_OSM,
        kind = SiteKind.VENUE,
        venue = venue.venue,
    )

/** What a swim spot's id adds to its element's, so an element that is a surf spot too gives two records. */
internal const val SWIM_ID_SUFFIX = "-swim"

/**
 * [sites] with one key each: an element that makes sites of two kinds (a peak tagged a crag, a dive site that's also a surf spot or a dive
 * pool) keeps its id for the first in [sites]' order, the kind it was published under before (dive sites, then summits and passes, crags,
 * water spots and venues, as each kind arrived), and the later ones take `-<kind>`, as a swim spot takes [SWIM_ID_SUFFIX].
 */
internal fun withDistinctIds(sites: List<SiteEntry>): List<SiteEntry> {
    val seen = mutableSetOf<String>()
    return sites.map { site -> if (seen.add(site.id)) site else site.copy(id = "${site.id}-${site.kind}").also { seen += it.id } }
}

/** A site's id: `osm-node-<id>`, `osm-way-<id>` or `osm-relation-<id>`, which are valid record keys. */
internal fun siteIdOf(type: OsmMember.Type, id: Long): String = "osm-${type.name.lowercase()}-$id"

/** A sites file: its [region] and its sites, in file order. */
internal data class SitesFile(val region: String, val sites: List<SiteEntry>)

/** Reads a sites file's [lines]; throws [IllegalArgumentException] for an empty file or one of another format version. */
internal fun readSites(lines: Sequence<String>): SitesFile {
    val iterator = lines.filter { it.isNotBlank() }.iterator()
    require(iterator.hasNext()) { "an empty sites file" }
    val header = json.decodeFromString(SitesHeader.serializer(), iterator.next())
    require(header.sitesVersion in OLDEST_SITES_VERSION..SITES_VERSION) {
        "a sites file of format version ${header.sitesVersion}; this importer reads versions $OLDEST_SITES_VERSION to $SITES_VERSION"
    }
    val sites = mutableListOf<SiteEntry>()
    for (line in iterator) sites += json.decodeFromString(SiteEntry.serializer(), line)
    return SitesFile(header.region, sites)
}
