package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentQualityReport
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentClimb
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.terrain.TerrainTiles
import java.io.File
import java.io.Writer
import kotlin.math.roundToLong
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The candidates file's format; bump it when what a line holds changes, so a reader can refuse a file it doesn't know. */
internal const val IMPORTER_VERSION = 12

/** The dataset of OSM lines (segments/trail-data-quality); an agency or mapped dataset is its [AgencyRules.kind]. */
internal const val DATASET_OSM = "osm"

/** The dataset of lines read with [rules]. */
internal fun datasetOf(rules: TrailRules): String = (rules as? AgencyRules)?.kind ?: DATASET_OSM

/** The licence of OSM-derived lines, on every candidate and on the segments published from them. */
internal const val LICENSE_OSM = "ODbL-1.0"

/** The licence of US federal agencies' trail data, which they publish in the public domain; a mapped dataset names its own. */
internal const val LICENSE_CC0 = "CC0-1.0"

/** The first line of a candidates file. */
@Serializable
internal data class CandidatesHeader(
    val region: String,
    /** When the OSM extract's data was current, from its header; null when it doesn't say or there's no OSM extract. */
    val extractTimestamp: Instant?,
    val importerVersion: Int,
)

/** Each later line: one candidate segment (segments/trail-candidates). */
@Serializable
internal data class CandidateEntry(
    val id: String,
    val region: String,
    val sport: String,
    val name: String,
    /** Encoded as a `feed.segment` line: a polyline at precision 6. */
    val line: String,
    val lengthMeters: Long,
    val source: String,
    val license: String,
    /** Who to credit for an agency candidate's data. */
    val attribution: String? = null,
    /** The OSM ways an OSM candidate follows. */
    val osmWays: List<Long>? = null,
    /** The agency features an agency candidate follows, as `<kind>:<feature key>`. */
    val agencyFeatures: List<String>? = null,
    /**
     * The mapped datasets' features it lies along, whatever its source, as `<dataset id>:<key>` in its direction of travel
     * (segments/trail-candidates); null for none.
     */
    val features: List<String>? = null,
    /** A `feed.segment` kind; null for a run. */
    val kind: String? = null,
    /** Its sport group may travel it only this way (segments/segment-direction); null when it goes both ways. */
    val oneWay: Boolean? = null,
    /**
     * A `feed.segment#climb` value: whether it climbs or descends as its trail does, by terrain (segments/trail-candidates); null for none.
     */
    val climb: String? = null,
    /** What its ways say about its trail (segments/trail-attributes); null when nothing is known. */
    val trail: TrailAttributes? = null,
    /** The dataset its line came from (segments/trail-data-quality); null in files from before datasets. */
    val dataset: String? = null,
    /** A lap track's `feed.defs#trackType` (segments/trail-candidates); null for every other kind. */
    val trackType: String? = null,
)

private val json = Json { explicitNulls = false }

/**
 * Reads [pbf], if given, and each of the [agency] datasets, and writes [region]'s candidates from all of them to [out] and the run's
 * quality report beside it ([QualityReport.fileFor]), logging a summary line per dataset, how many each sport group got, how many OSM
 * candidates of each group agency closures left out, how many agency features were skipped, and when [words] has no list for the region's
 * language.
 */
@Suppress("LongParameterList") // The inputs, the region and the two outputs.
internal fun extract(
    pbf: File?,
    agency: List<AgencyDataset>,
    region: String,
    out: File,
    words: GenericWords = GenericWords.ENGLISH,
    paths: File? = null,
    terrain: TerrainTiles? = null,
    refBridgeM: Double = TrailBuilder.DEFAULT_REF_BRIDGE_M,
) {
    val osm = readOsm(pbf)
    val agencyData = agency.ifEmpty { null }?.let { ImportProgress.step("Reading ${it.size} agency datasets") { AgencyReader.read(it) } }
    // Ways take the access, operator and website tags of their route relations once, before trails are built (segments/trail-attributes).
    val data = RouteInheritance.applied(agencyData?.let { osm + it } ?: osm)
    val closures = ClosureFilter(data.agencyLines)
    val tread = SharedTread(data)
    val precedence = DatasetPrecedence.of(agency)
    val matcher = FeatureMatcher(agencyData?.featureLines.orEmpty())
    val candidates =
        withFeatures(candidatesOf(data, closures, words, terrain?.let(::climbByTerrain), refBridgeM, tread, precedence), matcher)
    ImportProgress.step("Writing candidates") { out.bufferedWriter().use { write(it, region, data.timestamp, candidates) } }
    val counts = candidates.groupingBy { it.group }.eachCount().toSortedMap()
    println("Wrote ${candidates.size} candidates for $region to $out: ${counts.entries.joinToString { (g, n) -> "$n $g" }}")
    for ((group, n) in closures.leftOut) println("Left out $n $group candidates along agency closures")
    for ((rules, skipped) in agencyData?.skipped.orEmpty()) println("Skipped $skipped ${rules.kind} features with no feature id or no line")
    for ((rules, n) in agencyData?.leftOut.orEmpty()) println("Left out $n ${rules.kind} features by their mapping")
    for (line in unmatchedReport(agencyData)) println(line)
    for ((kind, meters) in tread.sharedMeters) println("Shared ${meters.roundToLong()} trail metres of tread between OSM and $kind")
    writeQuality(QualityReport.of(data, agency, agencyData, tread), out)
    println(QualityReport.winterSummary(data))
    println(QualityReport.trackSummary(data))
    paths?.let { file ->
        val media = agencyData?.media.orEmpty()
        val climbOf = terrain?.let(::climbByTerrain)
        val entries = withFeatures(pathsOf(data, words, refBridgeM, candidates, tread, precedence, media, climbOf), matcher)
        file.bufferedWriter().use { writePaths(it, region, entries) }
        val kinds = entries.groupingBy { it.kind }.eachCount().toSortedMap()
        println("Wrote ${entries.size} paths for $region to $file: ${kinds.entries.joinToString { (k, n) -> "$n $k" }}")
    }
    if (!words.known) println("No generic words for the language '${words.language}': names are kept as their source has them")
}

/** [pbf]'s OSM data, or none without one. */
private fun readOsm(pbf: File?): OsmData =
    pbf?.let { ImportProgress.step("Reading ${it.name}") { OsmReader.read(it) } }
        ?: OsmData(emptyList(), emptyList(), NodeCoords(LongArray(0)))

/** Writes [quality] beside the candidates file [out] (segments/trail-data-quality), logging a summary line per dataset. */
private fun writeQuality(quality: SegmentQualityReport, out: File) {
    val file = QualityReport.fileFor(out)
    QualityReport.write(file, quality)
    for (dataset in quality.datasets) println(QualityReport.summary(dataset))
    println("Wrote the run's quality report to $file")
}

/** One line per mapped field whose values its mapping doesn't list, with how many features held each (segments/trail-datasets). */
internal fun unmatchedReport(data: AgencyData?): List<String> =
    data?.unmatched.orEmpty().flatMap { (rules, values) ->
        values.entries.groupBy({ it.key.field }, { "${it.key.value} (${it.value})" }).map { (field, counts) ->
            "Unmatched ${rules.kind} $field values: ${counts.joinToString()}"
        }
    }

/**
 * Whether a line clearly climbs or descends by [terrain] (segments/segment-direction), counted as the AppView counts terrain elevation:
 * sampled, smoothed and counted along its whole line; null when the tiles don't cover all of it.
 */
internal fun climbByTerrain(terrain: TerrainTiles): (List<GeoPoint>) -> SegmentClimb? = { points ->
    terrain.terrainOf(points)?.let { SegmentClimb.of(it.gain, it.loss, SegmentGeometry.lengthMeters(points).roundToLong()) }
}

/** Every candidate [data] gives, named without [words], those [closures] leave out and then duplicates dropped, sorted by id. */
@Suppress("LongParameterList") // The data, its closures, and the options each step takes.
internal fun candidatesOf(
    data: OsmData,
    closures: ClosureFilter,
    words: GenericWords = GenericWords.ENGLISH,
    climbOf: ((List<GeoPoint>) -> SegmentClimb?)? = null,
    refBridgeM: Double = TrailBuilder.DEFAULT_REF_BRIDGE_M,
    tread: SharedTread = SharedTread(data),
    precedence: DatasetPrecedence = DatasetPrecedence.NONE,
): List<Candidate> {
    val cutter = CandidateCutter(data, words, climbOf, tread)
    val built = ImportProgress.step("Building trails") { TrailBuilder.build(data, words, refBridgeM, climbOf) }
    val trails = RouteClimbs.inherit(built.mapCounted("Cutting trails into candidates", cutter::cut).flatten())
    // A track is one way's own loop, so it is never deduplicated: a two-way circuit's two candidates follow one line.
    val tracks = TrackCandidates.of(data).filter(closures::keep)
    return (CandidateDedup.dedup((trails + LiftCandidates.of(data)).filter(closures::keep), precedence) + tracks).sortedBy { it.id }
}

/**
 * [data]'s trail paths and road paths (segments/path-import), sorted by id; a road and a trail never share an id. Trail paths list the
 * sections of the kept [candidates] on them. Whitewater sections run downstream by their waterways, else by [climbOf]'s terrain
 * (segments/trail-candidates).
 */
@Suppress("LongParameterList") // The data, the options trails are built with, and what paths are read against.
internal fun pathsOf(
    data: OsmData,
    words: GenericWords = GenericWords.ENGLISH,
    refBridgeM: Double = TrailBuilder.DEFAULT_REF_BRIDGE_M,
    candidates: List<Candidate> = emptyList(),
    tread: SharedTread = SharedTread(data),
    precedence: DatasetPrecedence = DatasetPrecedence.NONE,
    media: Map<String, FeatureMedia> = emptyMap(),
    climbOf: ((List<GeoPoint>) -> SegmentClimb?)? = null,
): List<PathEntry> {
    val agencyKeys = data.ways.mapNotNull { way -> way.tags[AgencyRules.KEY]?.let { way.id to it } }.toMap()
    val ways = data.ways.associateBy { it.id }
    val trails = ImportProgress.step("Building trails for paths") { TrailBuilder.build(data, words, refBridgeM, climbOf) }
    val rapids = data.rapids()
    return ImportProgress.step("Building paths") {
            TrailPaths.of(trails, agencyKeys, candidates, ways, tread, precedence, media, words, rapids) + RoadPaths.of(data)
        }
        .distinctBy { it.id }
        .sortedBy { it.id }
}

/** [candidates], each listing the mapped features it lies along ([FeatureMatcher]). */
internal fun withFeatures(candidates: List<Candidate>, matcher: FeatureMatcher): List<Candidate> =
    candidates.mapCounted("Matching candidates to features") {
        it.copy(features = matcher.featuresOf(it.points, FeatureMatcher.MAX_ON_SEGMENT))
    }

/** [paths], each listing the mapped features its pieces lie along ([FeatureMatcher]); null for none. */
@JvmName("pathsWithFeatures")
internal fun withFeatures(paths: List<PathEntry>, matcher: FeatureMatcher): List<PathEntry> =
    paths.mapCounted("Matching paths to features") { path ->
        val pieces = path.lines.mapNotNull(SegmentGeometry::decodePolyline)
        path.copy(features = matcher.featuresOfPieces(pieces, FeatureMatcher.MAX_ON_PATH).ifEmpty { null })
    }

/** The candidates file: a header line, then one line per candidate, in the order given. */
internal fun write(out: Writer, region: String, timestamp: Instant?, candidates: List<Candidate>) {
    out.appendLine(json.encodeToString(CandidatesHeader.serializer(), CandidatesHeader(region, timestamp, IMPORTER_VERSION)))
    for (c in candidates) {
        val entry =
            CandidateEntry(
                c.id,
                region,
                c.group,
                c.name,
                c.line,
                c.lengthMeters,
                c.source,
                c.license,
                c.attribution,
                c.osmWays.ifEmpty { null },
                c.agencyFeatures.ifEmpty { null },
                c.features.ifEmpty { null },
                c.segmentKind.takeIf { it != SegmentKind.RUN },
                true.takeIf { c.oneWay },
                c.climb?.word,
                c.trail,
                c.dataset,
                c.trackType,
            )
        out.appendLine(json.encodeToString(CandidateEntry.serializer(), entry))
    }
}
