package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import org.maplibre.spatialk.geojson.GeoJson
import org.maplibre.spatialk.geojson.Geometry
import org.maplibre.spatialk.geojson.LineString
import org.maplibre.spatialk.geojson.MultiLineString

/**
 * What the importer keeps of a run's agency datasets: their trail lines as ways, the points those join at, every line's open and closed
 * groups for the [ClosureFilter], and what it skipped.
 */
@Suppress("LongParameterList") // Each part of a run's agency data, read in one pass.
internal class AgencyData(
    /** One way per qualifying LineString or MultiLineString part, with negative ids. */
    val ways: List<OsmWay>,
    /** Each point's coordinates, by its negative id. */
    val points: Map<Long, GeoPoint>,
    /** Features with no stable feature id, or no line, per dataset. */
    val skipped: Map<AgencyRules, Int>,
    /** Each keyed LineString or part that is open or closed to some group, named or not, in feature-key order. */
    val lines: List<AgencyLine> = emptyList(),
    /** Per mapped dataset, how many features held each (field, value) its mapping's value tables don't list ([MappedRules.unmatched]). */
    val unmatched: Map<AgencyRules, Map<UnmatchedValue, Int>> = emptyMap(),
    /** Per mapped dataset, how many features its mapping left out ([MappedRules.excludes]). */
    val leftOut: Map<AgencyRules, Int> = emptyMap(),
    /** Every keyed line of a mapped dataset's features, trail or not, for [FeatureMatcher] (segments/trail-candidates). */
    val featureLines: List<FeatureLine> = emptyList(),
    /**
     * Per mapped dataset whose mapping names an edit date field, its read features' edit dates in epoch milliseconds, for the run's
     * freshness report (segments/trail-data-quality); unreadable dates are left out.
     */
    val editDates: Map<AgencyRules, List<Long>> = emptyMap(),
    /** Each read mapped feature's media, by `<dataset id>:<key>`, when its mapping opts in ([MappedRules.mediaOf], segments/path-media). */
    val media: Map<String, FeatureMedia> = emptyMap(),
)

/** One agency line as published, unsnapped: the groups its feature is open to ([AgencyRules.groupsOf]) and closed to. */
internal class AgencyLine(val open: Set<String>, val closed: Set<String>, val points: List<GeoPoint>)

/**
 * Reads agency datasets, GeoJSON text sequences of features in WGS 84 (segments/trail-candidates), into [AgencyData]: one line at a time,
 * so a large file never sits in memory as a tree. Features that qualify as trails are snapped together in feature-key order, so the same
 * data always gives the same ids.
 */
internal object AgencyReader {
    @Suppress("LongParameterList") // A feature as read: its id, name, groups, lines and attribute fields.
    private class Feature(
        val rules: AgencyRules,
        val key: String,
        val name: String,
        val groups: Set<String>,
        val closed: Set<String>,
        val lines: List<List<GeoPoint>>,
        /** Its trail attribute fields ([AgencyRules.attributeFields]) that hold anything, as `agency:<field>` tags. */
        val attributes: Map<String, String> = emptyMap(),
    )

    fun read(datasets: List<AgencyDataset>): AgencyData {
        val features = mutableListOf<Feature>()
        val skipped = mutableMapOf<AgencyRules, Int>()
        val unmatched = mutableMapOf<AgencyRules, MutableMap<UnmatchedValue, Int>>()
        val leftOut = mutableMapOf<AgencyRules, Int>()
        val editDates = mutableMapOf<AgencyRules, MutableList<Long>>()
        val media = mutableMapOf<String, FeatureMedia>()
        for ((rules, file) in datasets) {
            file.bufferedReader().useLines { lines ->
                for (line in lines) {
                    val text = line.trim { it.isWhitespace() || it == RECORD_SEPARATOR }
                    if (text.isEmpty()) continue
                    val json = Json.parseToJsonElement(text) as? JsonObject
                    val kept = rules !is MappedRules || json == null || mappedKeeps(rules, propertiesOf(json), unmatched)
                    val read = if (kept) feature(rules, json) else null
                    when {
                        !kept -> leftOut.merge(rules, 1, Int::plus)
                        read == null -> skipped.merge(rules, 1, Int::plus)
                        else -> {
                            features += read
                            editDateOf(rules, json)?.let { editDates.getOrPut(rules) { mutableListOf() } += it }
                            (rules as? MappedRules)?.mediaOf(propertiesOf(requireNotNull(json)))?.let {
                                media["${rules.kind}:${read.key}"] = it
                            }
                        }
                    }
                }
            }
        }

        val sorted = features.sortedBy { "${it.rules.kind}:${it.key}" }
        val snapper = PointSnapper()
        val ways = waysOf(sorted.filter { it.name.isNotEmpty() && it.groups.isNotEmpty() }, snapper)
        val lines =
            sorted
                .filter { it.groups.isNotEmpty() || it.closed.isNotEmpty() }
                .flatMap { feature -> feature.lines.map { AgencyLine(feature.groups, feature.closed, it) } }
        val featureLines =
            sorted
                .filter { it.rules is MappedRules }
                .flatMap { feature -> feature.lines.map { FeatureLine("${feature.rules.kind}:${feature.key}", it) } }
        return AgencyData(ways, snapper.points, skipped, lines, unmatched, leftOut, featureLines, editDates, media)
    }

    /**
     * Whether [rules]' mapping keeps the feature with [properties] ([MappedRules.excludes]); a kept feature's values its value tables don't
     * list are counted in [unmatched].
     */
    private fun mappedKeeps(
        rules: MappedRules,
        properties: Map<String, String?>,
        unmatched: MutableMap<AgencyRules, MutableMap<UnmatchedValue, Int>>,
    ): Boolean {
        if (rules.excludes(properties)) return false
        for (value in rules.unmatched(properties)) unmatched.getOrPut(rules) { java.util.TreeMap() }.merge(value, 1, Int::plus)
        return true
    }

    /** A mapped feature's edit date ([MappedRules.editDateField]); null without one, or for a dataset whose mapping names none. */
    private fun editDateOf(rules: AgencyRules, json: JsonObject?): Long? =
        (rules as? MappedRules)?.editDateField?.let { field -> json?.let { editDate(propertiesOf(it)[field]) } }

    /** One way per line of the trail [features], in order, their points snapped together by [snapper]. */
    private fun waysOf(features: List<Feature>, snapper: PointSnapper): List<OsmWay> {
        val ways = mutableListOf<OsmWay>()
        var nextWay = -1L
        for (feature in features) {
            val tags =
                feature.attributes +
                    mapOf(AgencyRules.NAME to feature.name, AgencyRules.GROUPS to feature.groups.sorted().joinToString(","))
            for ((part, points) in feature.lines.withIndex()) {
                val ids = points.map(snapper::idOf)
                val nodes = ids.filterIndexed { i, id -> i == 0 || id != ids[i - 1] }
                if (nodes.size < 2) continue
                val key = "${feature.rules.kind}:${feature.key}" + if (part > 0) "#$part" else ""
                ways += OsmWay(nextWay--, tags + (AgencyRules.KEY to key), nodes.toLongArray(), feature.rules)
            }
        }
        return ways
    }

    /**
     * A feature's key, name, open and closed groups and lines; null when it has no stable feature id or no line. A feature that isn't a
     * trail is returned with an empty name or no groups, so it isn't counted as skipped and its lines can still close the ground.
     */
    @Suppress("ReturnCount") // Each way a feature can lack an id or a line.
    private fun feature(rules: AgencyRules, json: JsonObject?): Feature? {
        if (json == null) return null
        val properties = propertiesOf(json)
        val key = rules.featureKey(properties) ?: return null
        val geometry = json["geometry"] as? JsonObject ?: return null
        val lines = (linesOf(geometry) ?: lenientLinesOf(geometry) ?: return null).filter { it.size >= 2 }
        if (lines.isEmpty()) return null
        val attributes =
            rules.attributeFields
                .mapNotNull { field -> properties[field]?.trim()?.takeIf { it.isNotEmpty() }?.let { "${AgencyRules.FIELD}$field" to it } }
                .toMap()
        return Feature(
            rules,
            key,
            rules.nameFrom(properties).orEmpty(),
            rules.groupsOf(properties),
            rules.closedTo(properties),
            lines,
            attributes,
        )
    }

    /** A feature's properties by lower-cased field name, each as text; null for JSON null or a nested value. */
    private fun propertiesOf(json: JsonObject): Map<String, String?> =
        (json["properties"] as? JsonObject).orEmpty().entries.associate { (k, v) ->
            k.lowercase() to (v as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content
        }

    /**
     * A well-formed LineString's or MultiLineString's lines, read by spatialk, each without its positions out of range; null when the
     * geometry isn't one that spatialk reads, which [lenientLinesOf] then tries.
     */
    private fun linesOf(geometry: JsonObject): List<List<GeoPoint>>? {
        val parts =
            when (val read = runCatching { GeoJson.jsonFormat.decodeFromJsonElement(Geometry.serializer(), geometry) }.getOrNull()) {
                is LineString -> listOf(read.coordinates)
                is MultiLineString -> read.coordinates
                else -> return null
            }
        return parts.map { part -> part.mapNotNull { inRange(it.latitude, it.longitude) } }
    }

    /**
     * A malformed LineString's or MultiLineString's lines, as agency exports hold now and then: each position that isn't one (a missing or
     * non-numeric coordinate) is left out rather than the whole feature; null when it isn't a line geometry at all.
     */
    @Suppress("ReturnCount") // Each way a geometry can fail to be a line.
    private fun lenientLinesOf(geometry: JsonObject): List<List<GeoPoint>>? {
        val coordinates = geometry["coordinates"] as? JsonArray ?: return null
        val parts =
            when ((geometry["type"] as? JsonPrimitive)?.content) {
                "LineString" -> listOf(coordinates)
                "MultiLineString" -> coordinates.map { it as? JsonArray ?: return null }
                else -> return null
            }
        return parts.map { part -> part.mapNotNull(::position) }
    }

    private fun inRange(lat: Double, lng: Double): GeoPoint? =
        GeoPoint(lat, lng).takeIf { lat in -MAX_LAT..MAX_LAT && lng in -MAX_LNG..MAX_LNG }

    /** A GeoJSON position, `[longitude, latitude]` with an optional height, or null when it isn't one in range. */
    @Suppress("ReturnCount") // Each way a position can be malformed.
    private fun position(json: JsonElement): GeoPoint? {
        val values = (json as? JsonArray)?.takeIf { it.size >= 2 } ?: return null
        val lng = (values[0] as? JsonPrimitive)?.doubleOrNull ?: return null
        val lat = (values[1] as? JsonPrimitive)?.doubleOrNull ?: return null
        return inRange(lat, lng)
    }

    /** RFC 8142's record separator, which GDAL writes before each feature of a `.geojsons` file. */
    private const val RECORD_SEPARATOR = '\u001e'
    private const val MAX_LAT = 90.0
    private const val MAX_LNG = 180.0
}

/**
 * Gives every position within [TOLERANCE_M] of an earlier one that one's id, else a new negative id, so agency lines that meet share a
 * point as OSM ways share a node. Points are hashed into cells about [TOLERANCE_M] wide, and a position is compared with the points in its
 * cell and the eight around it, taking the nearest.
 */
internal class PointSnapper {
    /** Each point's coordinates, by id, in the order they were made. */
    val points: Map<Long, GeoPoint>
        field = LinkedHashMap<Long, GeoPoint>()

    private val cells = HashMap<Pair<Long, Long>, MutableList<Long>>()
    private var next = -1L

    fun idOf(point: GeoPoint): Long {
        val (row, col) = cellOf(point)
        var nearest: Long? = null
        var nearestM = TOLERANCE_M
        for (dr in -1L..1L) {
            for (dc in -1L..1L) {
                for (id in cells[(row + dr) to (col + dc)].orEmpty()) {
                    val meters = SegmentGeometry.distanceMeters(points.getValue(id), point)
                    if (meters <= nearestM) {
                        nearest = id
                        nearestM = meters
                    }
                }
            }
        }
        if (nearest != null) return nearest
        val id = next--
        points[id] = point
        cells.getOrPut(row to col) { mutableListOf() } += id
        return id
    }

    private fun cellOf(point: GeoPoint): Pair<Long, Long> {
        val size = TOLERANCE_M / METERS_PER_DEGREE
        return floor(point.lat / size).toLong() to floor(point.lng * cos(point.lat * PI / HALF_TURN) / size).toLong()
    }

    companion object {
        /** How close two positions must be to be one point: well under GPS error, above typical GIS snapping tolerance. */
        const val TOLERANCE_M = 1.0

        private const val METERS_PER_DEGREE = 111_195.0
        private const val HALF_TURN = 180.0
    }
}

/**
 * A feature's edit date field read as epoch milliseconds: a number (milliseconds, as ArcGIS gives dates, or seconds when it's too small to
 * be those), an ISO-8601 instant, or a date and optional time with `-` or `/` and a space or `T`, taken as UTC; null when it's none of
 * them.
 */
internal fun editDate(value: String?): Long? {
    val text = value?.trim().orEmpty()
    val number = text.toLongOrNull()
    return when {
        text.isEmpty() -> null
        number != null -> if (number < SECONDS_UNTIL) number * MILLIS_PER_SECOND else number
        else -> runCatching { Instant.parse(text).toEpochMilliseconds() }.getOrNull() ?: DATE_TIME.matchEntire(text)?.let(::utcMillis)
    }
}

/** A [DATE_TIME] match as UTC epoch milliseconds; null when it isn't a real date and time. */
private fun utcMillis(match: MatchResult): Long? {
    val parts = match.groupValues.drop(1).map { it.ifEmpty { "0" }.toInt() }
    val (year, month, day) = parts
    val (hour, minute, second) = parts.drop(TIME_FIELDS)
    return runCatching {
        java.time.LocalDateTime.of(year, month, day, hour, minute, second).toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
    }
        .getOrNull()
}

/** How many of [DATE_TIME]'s groups are the date, before the time's. */
private const val TIME_FIELDS = 3

/** `yyyy-mm-dd` or `yyyy/mm/dd`, then an optional `hh:mm[:ss]` after a space or `T`, and anything after (a fraction or zone, ignored). */
private val DATE_TIME = Regex("""(\d{4})[-/](\d{1,2})[-/](\d{1,2})(?:[ T](\d{1,2}):(\d{2})(?::(\d{2}))?.*)?""")

/** Epoch numbers below this are seconds (before 5138 CE), above it milliseconds (after 1973). */
private const val SECONDS_UNTIL = 100_000_000_000L
private const val MILLIS_PER_SECOND = 1000L

/** An agency dataset to read: the [rules] for its kind, and the [file] holding it. */
internal data class AgencyDataset(val rules: AgencyRules, val file: File)
