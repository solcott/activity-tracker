package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.e7ToDegrees
import io.github.solcott.activitytracker.location.toE7
import java.io.Writer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import org.locationtech.jts.geom.Envelope
import org.locationtech.jts.index.quadtree.Quadtree
import org.locationtech.jts.index.strtree.STRtree
import org.maplibre.spatialk.geojson.GeoJson
import org.maplibre.spatialk.geojson.Geometry
import org.maplibre.spatialk.geojson.Point

/** How a NOAA charted wreck is credited and licensed: NOAA chart data is a US government work, in the public domain. */
internal const val NOAA_ATTRIBUTION = "NOAA Office of Coast Survey, Electronic Navigational Charts"
private const val NOAA_LICENSE = "CC0-1.0"
private const val SOURCE_AGENCY = "agency"

/** The depth limit of a region that sets none, in metres of charted least depth. */
internal const val NOAA_DEFAULT_MAX_DEPTH_M = 60

/** How near an OSM dive site a NOAA wreck is the same site, so only the OSM one is kept, in meters. */
internal const val NOAA_DUPLICATE_M = 50.0

/** How far apart two points with agreeing names may be and still be one wreck: across chart scales, or NOAA's and OSM's, in meters. */
internal const val NOAA_SAME_NAME_M = 2000.0

/** S-57's object code for a wreck (WRECKS); an obstruction (OBSTRN) is 86. */
private const val OBJL_WRECK = 159

/** S-57's water level "always dry": a wreck standing above the water, not a dive. */
private const val WATLEV_ALWAYS_DRY = 2

/**
 * The ENC Direct scale band a wreck point was charted in, from the most detailed; the coarser the chart, the less precisely it places a
 * point, so the wider the site's [radius] (ENC Direct gives no position quality).
 */
internal enum class ChartBand(val key: String, val radius: Int) {
    HARBOUR("harbour", HARBOUR_RADIUS_M),
    APPROACH("approach", APPROACH_RADIUS_M),
    COASTAL("coastal", COASTAL_RADIUS_M),
    GENERAL("general", GENERAL_RADIUS_M);

    companion object {
        fun of(key: String): ChartBand =
            entries.firstOrNull { it.key == key }
                ?: throw IllegalArgumentException("an unknown chart band $key (${entries.map { it.key }})")
    }
}

private const val HARBOUR_RADIUS_M = 100
private const val APPROACH_RADIUS_M = 150
private const val COASTAL_RADIUS_M = 300
private const val GENERAL_RADIUS_M = 500

/** One ENC Direct wreck point as fetched (scripts/noaa-wrecks-fetch.sh): its S-57 attributes and the band its layer came from. */
internal data class NoaaWreck(
    /** S-57 OBJL: [OBJL_WRECK] for a wreck. */
    val objl: Int,
    /** OBJNAM, the chart name. */
    val name: String?,
    /** INFORM, the chart note. */
    val note: String?,
    /** VALSOU, the least depth over it in metres; negative when it dries. */
    val depth: Double?,
    /** WATLEV. */
    val waterLevel: Int?,
    val band: ChartBand,
    val at: GeoPoint,
)

private val json = Json { ignoreUnknownKeys = true }

/**
 * The wreck points in a GeoJSON text sequence's [lines] (sites/site-import), one feature a line with `properties.band` set by the fetch. A
 * feature without a point is skipped. Throws [IllegalArgumentException] when a feature has no OBJL or an unknown band, so a changed layer
 * fails loudly.
 */
internal fun readNoaaWrecks(lines: Sequence<String>): List<NoaaWreck> =
    lines
        .filter { it.isNotBlank() }
        .mapNotNull { line ->
            val feature = json.parseToJsonElement(line.removePrefix("\u001e")).jsonObject
            val props = feature["properties"] as? JsonObject ?: JsonObject(emptyMap())
            val at = pointOf(feature["geometry"]) ?: return@mapNotNull null
            fun text(key: String) = (props[key] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull?.trim()?.ifEmpty { null }
            fun number(key: String) = (props[key] as? JsonPrimitive)?.doubleOrNull
            NoaaWreck(
                objl = number("OBJL")?.toInt() ?: throw IllegalArgumentException("a NOAA feature with no OBJL: $line"),
                name = text("OBJNAM"),
                note = text("INFORM"),
                depth = number("VALSOU"),
                waterLevel = number("WATLEV")?.toInt(),
                band = ChartBand.of(text("band") ?: throw IllegalArgumentException("a NOAA feature with no band: $line")),
                at = at,
            )
        }
        .toList()

/** A GeoJSON Point's position, read by spatialk, or null for another geometry, none, a malformed one, or coordinates out of range. */
private fun pointOf(geometry: JsonElement?): GeoPoint? {
    val obj = geometry as? JsonObject
    val point = obj?.let { runCatching { GeoJson.jsonFormat.decodeFromJsonElement(Geometry.serializer(), it) }.getOrNull() } as? Point
    val lng = point?.coordinates?.longitude?.takeIf { it in LONGITUDES }
    val lat = point?.coordinates?.latitude?.takeIf { it in LATITUDES }
    return if (lat != null && lng != null) GeoPoint(lat, lng) else null
}

private val LATITUDES = -90.0..90.0
private val LONGITUDES = -180.0..180.0

/**
 * [wreck]'s site name (sites/site-import): its chart name, unwrapped from `Wreck "X"`, or else the vessel its note names first, a vessel
 * prefix followed by capitalised words within the note's first [NOTE_HEAD] characters. A name in capitals is title-cased, its prefix kept.
 * Null for a generic name or one with fewer than three letters or digits.
 */
internal fun noaaWreckName(wreck: NoaaWreck): String? {
    val raw = wreck.name?.let { WRAPPED.matchEntire(it)?.groupValues?.get(1)?.trim() ?: it } ?: vesselIn(wreck.note)
    val name =
        raw?.replace(SPACES, " ")?.trim()?.takeIf { candidate ->
            val plain = candidate.lowercase().replace(NOT_LETTERS, " ").trim().replace(SPACES, " ")
            plain !in GENERIC && candidate.count { it.isLetterOrDigit() } >= MIN_LETTERS_OR_DIGITS
        }
    return name?.let { if (it.any(Char::isLowerCase)) it else titleCase(it) }
}

private fun vesselIn(note: String?): String? {
    val match = note?.let { VESSEL.find(it) }?.takeIf { it.range.first < NOTE_HEAD } ?: return null
    val prefix = match.groupValues[1].replace('\\', '/')
    return "$prefix ${match.groupValues[2].trimEnd('.', ',', ';', ':')}"
}

/** Each word of an all-capitals [name] with only its first letter capital, but vessel prefixes and Roman numerals kept. */
private fun titleCase(name: String): String =
    name.split(' ').joinToString(" ") { word ->
        if (word in PREFIXES || ROMAN.matches(word)) word else word.lowercase().replace(WORD_START) { it.value.uppercase() }
    }

private const val NOTE_HEAD = 40
private const val MIN_LETTERS_OR_DIGITS = 3
private val PREFIXES = setOf("F/V", "M/V", "S/V", "S/S", "R/V", "T/V", "USS", "USCGC", "SS")
private val VESSEL =
    Regex("""\b(F[/\\]V|M/V|S/V|S/S|R/V|T/V|USCGC|USS)\s+([A-Z0-9][\p{L}\p{N}'.&-]*(?:\s+[A-Z0-9][\p{L}\p{N}'.&-]*){0,3})""")
private val WRAPPED = Regex("""(?i)(?:ship)?wreck\s+["“'](.+)["”']""")
private val GENERIC =
    setOf(
        "unknown",
        "unknown wreck",
        "unknown vessel",
        "wreck",
        "wrecks",
        "shipwreck",
        "wreckage",
        "obstruction",
        "unidentified",
        "unidentified wreck",
    )
private val ROMAN = Regex("""[IVX]+""")
private val WORD_START = Regex("""(^|[-'(])\p{L}""")
private val NOT_LETTERS = Regex("""[^\p{L}\p{N}]+""")
private val SPACES = Regex("""\s+""")

/**
 * [wrecks]' dive sites (sites/site-import): named wrecks that aren't always dry or deeper than [maxDepthM] (a wreck with no charted depth
 * is kept), radius by chart band, one per wreck charted at several scales (points whose names agree through [names] within
 * [NOAA_SAME_NAME_M], the most detailed band's kept), under an id from the kept point's position.
 */
internal fun noaaWreckSites(wrecks: List<NoaaWreck>, maxDepthM: Int, names: NameAgreement): List<SiteEntry> {
    val named =
        wrecks
            .filter { it.objl == OBJL_WRECK && it.waterLevel != WATLEV_ALWAYS_DRY && (it.depth == null || it.depth <= maxDepthM) }
            .mapNotNull { wreck -> noaaWreckName(wreck)?.let { wreck to it } }
            .sortedWith(compareBy({ it.first.band.ordinal }, { idOf(it.first.at) }))
    val kept = mutableListOf<Pair<NoaaWreck, String>>()
    // Kept wrecks by position, grown as they're kept, so a candidate is compared only with those near it.
    val keptIndex = Quadtree()
    for (candidate in named) {
        val (wreck, name) = candidate
        val same =
            keptIndex.query(NearBox.around(wreck.at, NOAA_SAME_NAME_M)).any { i ->
                val (other, otherName) = kept[i as Int]
                near(other.at, wreck.at, NOAA_SAME_NAME_M) && names.agree(name, otherName)
            }
        if (!same) {
            keptIndex.insert(Envelope(wreck.at.lng, wreck.at.lng, wreck.at.lat, wreck.at.lat), kept.size)
            kept += candidate
        }
    }
    return kept.map { (wreck, name) ->
        SiteEntry(
            idOf(wreck.at),
            name,
            wreck.at.lat.toE7(),
            wreck.at.lng.toE7(),
            wreck.band.radius,
            SOURCE_AGENCY,
            NOAA_LICENSE,
            kind = SiteKind.DIVE,
            attribution = NOAA_ATTRIBUTION,
        )
    }
}

/** A NOAA wreck's id from its position alone, to 1e-5 degrees (about a metre): `noaa-<lat>_<lon>`, a valid record key. */
private fun idOf(at: GeoPoint): String = "noaa-${(at.lat * POSITION_SCALE).roundToInt()}_${(at.lng * POSITION_SCALE).roundToInt()}"

private const val POSITION_SCALE = 1e5

/** A NOAA wreck left out for review: an OSM dive site of an agreeing name lies [meters] away, further than [NOAA_DUPLICATE_M]. */
internal data class WreckReview(val wreck: SiteEntry, val osm: SiteEntry, val meters: Int)

/** What [noaaWrecksBesides] keeps, and what it leaves out for an operator to review. */
internal data class WreckSplit(val kept: List<SiteEntry>, val duplicates: Int, val review: List<WreckReview>)

/**
 * Splits NOAA [wrecks] against the extract's [osm] dive sites (sites/site-import): one within [NOAA_DUPLICATE_M] of an OSM dive site is
 * left to OSM; one within [NOAA_SAME_NAME_M] of an OSM dive site whose name agrees through [names] is left out for review, with the nearest
 * such site; the rest are kept.
 */
internal fun noaaWrecksBesides(wrecks: List<SiteEntry>, osm: List<SiteEntry>, names: NameAgreement): WreckSplit {
    val dives = osm.filter { it.kind == SiteKind.DIVE }.map { it to it.point() }
    val divesIndex =
        STRtree().apply {
            dives.forEachIndexed { i, (_, p) -> insert(Envelope(p.lng, p.lng, p.lat, p.lat), i) }
            build()
        }
    val kept = mutableListOf<SiteEntry>()
    val review = mutableListOf<WreckReview>()
    var duplicates = 0
    for (wreck in wrecks) {
        val at = wreck.point()
        val nearby =
            divesIndex
                .query(NearBox.around(at, NOAA_SAME_NAME_M))
                .map { it as Int }
                .sorted()
                .map(dives::get)
                .filter { (_, p) -> near(p, at, NOAA_SAME_NAME_M) }
                .map { (site, p) -> site to SegmentGeometry.distanceMeters(p, at) }
                .filter { it.second <= NOAA_SAME_NAME_M }
        when {
            nearby.any { it.second <= NOAA_DUPLICATE_M } -> duplicates++
            else -> {
                val sameName = nearby.filter { names.agree(it.first.name, wreck.name) }.minByOrNull { it.second }
                if (sameName != null) review += WreckReview(wreck, sameName.first, sameName.second.roundToInt()) else kept += wreck
            }
        }
    }
    return WreckSplit(kept, duplicates, review)
}

/** The review report: a header, then one tab-separated row per wreck left out, in the order given. */
internal fun writeWreckReview(out: Writer, review: List<WreckReview>) {
    out.appendLine(listOf("noaa_id", "noaa_name", "noaa_lat", "noaa_lon", "osm_id", "osm_name", "meters").joinToString("\t"))
    for ((wreck, osm, meters) in review) {
        val row = listOf(wreck.id, wreck.name, wreck.lat.e7ToDegrees(), wreck.lon.e7ToDegrees(), osm.id, osm.name, meters)
        out.appendLine(row.joinToString("\t") { it.toString().replace('\t', ' ') })
    }
}

private fun SiteEntry.point() = GeoPoint(lat.e7ToDegrees(), lon.e7ToDegrees())

/** A cheap box test before the distance: whether [a] and [b] are within about [meters] in latitude and longitude. */
private fun near(a: GeoPoint, b: GeoPoint, meters: Double): Boolean {
    val dLat = abs(a.lat - b.lat) * METERS_PER_DEGREE
    val dLng = abs(a.lng - b.lng) * METERS_PER_DEGREE * cos(Math.toRadians((a.lat + b.lat) / 2))
    return dLat <= meters && dLng <= meters && SegmentGeometry.distanceMeters(a, b) <= meters
}

private const val METERS_PER_DEGREE = 111_320.0
