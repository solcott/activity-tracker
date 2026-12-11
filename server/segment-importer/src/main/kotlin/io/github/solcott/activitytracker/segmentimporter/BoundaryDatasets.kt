package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.Boundary
import io.github.solcott.activitytracker.lexicon.app.FinishBoundaries
import io.github.solcott.activitytracker.lexicon.app.PutBoundaries
import io.github.solcott.activitytracker.lexicon.app.SegmentCandidateRejection
import io.github.solcott.activitytracker.traildatasets.ALLOWED_DATASET_LICENSES
import io.github.solcott.activitytracker.traildatasets.GeoJsonPolygons
import java.io.File
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Clock
import kotlin.time.toJavaInstant
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.PrecisionModel
import org.locationtech.jts.precision.GeometryPrecisionReducer
import org.locationtech.jts.simplify.TopologyPreservingSimplifier

/**
 * A boundary dataset's mapping (`scripts/boundary-datasets/<id>.json`; clubs/organization-accounts): a public layer of jurisdictions
 * (counties, cities, national forests) and how its fields give each one's key and name, for the admin site's land-manager boundary picker.
 */
@Serializable
internal data class BoundaryMapping(
    val id: String,
    val title: String,
    /** One of [ALLOWED_DATASET_LICENSES]. */
    val license: String,
    val attribution: String? = null,
    /** What each boundary is: county, city, nationalForest, state or other. */
    val kind: String,
    val name: NameRule,
    /** The field holding a stable id for each feature; without it the key is the name's slug. */
    val keyField: String? = null,
    /** Where `scripts/boundary-fetch.sh` reads it; the importer doesn't. */
    val service: Service? = null,
) {
    /** [field] read as written, in title case when [case] is `title`, with [prefix] and [suffix] around it. */
    @Serializable data class NameRule(val field: String, val case: String? = null, val prefix: String? = null, val suffix: String? = null)

    @Serializable data class Service(val type: String, val url: String, val where: String? = null)

    /** Thrown for a mapping that can't be used: a malformed id, an empty title, or a licence that isn't open. */
    class Invalid(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val ID = Regex("[a-z0-9-]{1,64}")

        private const val MAX_TEXT = PutBoundaries.MAX_TITLE_LENGTH
        private val KINDS = setOf("county", "city", "nationalForest", "state", "other")

        /** [file] read and checked, within `putBoundaries`' limits so a run is never refused whole; [Invalid] when it can't be used. */
        fun read(file: File): BoundaryMapping {
            val mapping =
                try {
                    // The reified form: detekt can't see the plugin's generated serializer() and would call what follows unreachable.
                    json.decodeFromString<BoundaryMapping>(file.readText())
                } catch (e: SerializationException) {
                    throw Invalid("${file.name}: ${e.message}", e)
                }
            problemOf(mapping)?.let { throw Invalid("${file.name}: $it") }
            return mapping
        }

        /** Why [mapping] can't be used, or null. */
        private fun problemOf(mapping: BoundaryMapping): String? =
            when {
                !ID.matches(mapping.id) -> "an id is lower-case letters, digits and dashes"
                mapping.title.isBlank() || mapping.title.length > MAX_TEXT -> "a title is 1 to $MAX_TEXT characters"
                (mapping.attribution?.length ?: 0) > PutBoundaries.MAX_ATTRIBUTION_LENGTH ->
                    "an attribution is at most ${PutBoundaries.MAX_ATTRIBUTION_LENGTH} characters"
                mapping.kind !in KINDS -> "a kind is one of ${KINDS.joinToString()}"
                mapping.license !in ALLOWED_DATASET_LICENSES ->
                    "licence ${mapping.license} isn't one the importer accepts (${ALLOWED_DATASET_LICENSES.joinToString()})"
                else -> null
            }
    }
}

/** What reading a dataset's features gave: the boundaries, and the features skipped with why. */
internal data class BoundaryRead(val boundaries: List<Boundary>, val skipped: List<String>)

private val FACTORY = GeometryFactory()

/** About 20 m at the equator: finer than any trail decision a boundary makes, and far smaller than most jurisdictions' files. */
internal const val BOUNDARY_TOLERANCE_DEGREES = 0.0002

/**
 * How many times [fitted] doubles the tolerance before it gives a feature up: simplifying never drops a ring, so a shape of many islands
 * may never fit however coarse, and 12 doublings take 20 m past 80 km.
 */
internal const val MAX_FIT_STEPS = 12

/** Positions snapped to the decimals written ([GeoJsonPolygons.DECIMALS]). */
private val PRECISION = PrecisionModel(1e6)

/**
 * Reads [lines], a GeoJSON text sequence of Polygon or MultiPolygon features in WGS 84 (made by `scripts/boundary-fetch.sh`), into one
 * boundary per key: features sharing a key are joined, each simplified to [tolerance] degrees keeping its topology (coarser, doubling,
 * until it fits a boundary's geometry, at most [MAX_FIT_STEPS] times), and written to 6 decimals. Features with no name or no polygon, and
 * boundaries that never fit [maxGeometry], are skipped and listed.
 */
internal fun readBoundaries(
    mapping: BoundaryMapping,
    lines: Sequence<String>,
    tolerance: Double = BOUNDARY_TOLERANCE_DEGREES,
    maxGeometry: Int = Boundary.MAX_GEOMETRY_LENGTH,
): BoundaryRead {
    val names = linkedMapOf<String, String>()
    val shapes = linkedMapOf<String, MutableList<Geometry>>()
    val skipped = mutableListOf<String>()
    lines
        .filter { it.isNotBlank() }
        .forEachIndexed { index, line ->
            val feature = Json.parseToJsonElement(line).jsonObject
            val properties = feature["properties"] as? JsonObject ?: JsonObject(emptyMap())
            val raw = properties.text(mapping.name.field)
            val shape = (feature["geometry"] as? JsonObject)?.let(GeoJsonPolygons::read)
            if (raw == null || shape == null) {
                skipped += "feature ${index + 1}: ${if (raw == null) "no ${mapping.name.field}" else "no polygon"}"
                return@forEachIndexed
            }
            val name = nameOf(raw, mapping.name)
            val key = mapping.keyField?.let { properties.text(it) }?.let(::keyOf) ?: keyOf(name)
            if (key.isEmpty()) {
                skipped += "feature ${index + 1}: no key"
                return@forEachIndexed
            }
            names.putIfAbsent(key, name)
            shapes.getOrPut(key) { mutableListOf() } += shape
        }
    val boundaries = shapes.mapNotNull { (key, parts) ->
        val joined = if (parts.size == 1) parts.single() else FACTORY.buildGeometry(parts).union()
        val geometry = fitted(joined, tolerance, maxGeometry)
        if (geometry == null) skipped += "boundary $key: over $maxGeometry characters however simplified"
        geometry?.let { Boundary(key, name = checkNotNull(names[key]), kind = mapping.kind, geometry = it) }
    }
    return BoundaryRead(boundaries, skipped)
}

/**
 * [shape] simplified to [tolerance], or coarser until its GeoJSON fits [maxGeometry], and snapped to the 6 decimals written, valid; null
 * when it still doesn't fit after [MAX_FIT_STEPS] doublings.
 */
private fun fitted(shape: Geometry, tolerance: Double, maxGeometry: Int): String? {
    var step = tolerance
    repeat(MAX_FIT_STEPS + 1) {
        // Snapped to the positions written, which keeps polygons valid where rounding a simplified outline could make one cross itself.
        val simple = GeometryPrecisionReducer.reduce(TopologyPreservingSimplifier.simplify(shape, step), PRECISION)
        val text = GeoJsonPolygons.write(simple)
        if (text.length <= maxGeometry) return text
        step *= 2
    }
    return null
}

private fun JsonObject.text(field: String): String? =
    when (val value = get(field)) {
        null,
        JsonNull -> null
        is JsonPrimitive -> value.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        else -> null
    }

/** [raw] as the mapping names it: title case when asked, with its prefix and suffix. */
internal fun nameOf(raw: String, rule: BoundaryMapping.NameRule): String {
    val cased =
        if (rule.case == "title") {
            raw.lowercase(Locale.ROOT).split(' ').joinToString(" ") { word ->
                word.split('-').joinToString("-") { part -> part.replaceFirstChar { it.titlecase(Locale.ROOT) } }
            }
        } else raw
    return "${rule.prefix.orEmpty()}$cased${rule.suffix.orEmpty()}"
}

/** [text] as a boundary key: letters and digits kept, every other run a dash, at most 64 characters. */
internal fun keyOf(text: String): String =
    text.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-').take(Boundary.MAX_KEY_LENGTH).trimEnd('-')

/** The run's revision: when it started, in UTC. */
private val REVISION = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)

/** What a finished `stage-boundaries` run did for one dataset. */
internal data class BoundaryStageResult(
    val dataset: String,
    val revision: String,
    val staged: Int,
    val rejected: List<SegmentCandidateRejection>,
    val removed: Int,
)

/** Stages [read] as one run of [mapping]'s dataset, in batches, then finishes it, removing the dataset's boundaries of earlier runs. */
internal suspend fun stageBoundaries(
    clients: Clients,
    mapping: BoundaryMapping,
    read: BoundaryRead,
    clock: Clock = Clock.System,
): BoundaryStageResult {
    val revision = REVISION.format(clock.now().toJavaInstant())
    val rejected = mutableListOf<SegmentCandidateRejection>()
    val finished = clients.asImporter {
        for (batch in read.boundaries.chunked(BOUNDARY_BATCH)) {
            rejected +=
                clients.appView
                    .procedure(
                        PutBoundaries.method,
                        PutBoundaries.Input(
                            dataset = mapping.id,
                            revision = revision,
                            title = mapping.title,
                            license = mapping.license,
                            attribution = mapping.attribution,
                            boundaries = batch,
                        ),
                    )
                    .rejected
        }
        clients.appView.procedure(FinishBoundaries.method, FinishBoundaries.Input(mapping.id, revision = revision))
    }
    return BoundaryStageResult(mapping.id, revision, read.boundaries.size - rejected.size, rejected, finished.removed)
}

/** Each dataset's boundaries are uploaded this many at a time: a county's simplified outline is tens of kilobytes. */
private const val BOUNDARY_BATCH = 20

/** Reads and stages each mapping's file, printing what happened. */
internal suspend fun stageBoundaryFiles(clients: Clients, datasets: List<BoundaryDataset>) {
    for (dataset in datasets) {
        val read = dataset.file.bufferedReader().useLines { readBoundaries(dataset.mapping, it) }
        read.skipped.forEach { println("Skipped ${dataset.mapping.id} $it") }
        val result = stageBoundaries(clients, dataset.mapping, read)
        result.rejected.forEach { println("Rejected ${result.dataset}/${it.id}: ${it.reason}") }
        println(
            "Staged ${result.staged} boundaries for ${result.dataset} (revision ${result.revision}), ${result.rejected.size} rejected, " +
                "${result.removed} from earlier runs removed",
        )
    }
}

/** A boundary dataset's mapping and the GeoJSON text sequence `scripts/boundary-fetch.sh` wrote for it. */
internal data class BoundaryDataset(val mapping: BoundaryMapping, val file: File)
