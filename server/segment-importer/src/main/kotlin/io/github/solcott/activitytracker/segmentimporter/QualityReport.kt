package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.DatasetAgreement
import io.github.solcott.activitytracker.lexicon.app.DatasetQuality
import io.github.solcott.activitytracker.lexicon.app.DetailCount
import io.github.solcott.activitytracker.lexicon.app.SegmentQualityReport
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.TrailDetail
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.medianOfLongs
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * An import run's quality report (segments/trail-data-quality), built from the run's data with every dataset loaded: per dataset its
 * features, completeness per detail, freshness and suspect lines, and agreement where OSM and a dataset share tread
 * ([SharedTread.agreement], filled while candidates are cut, so build this after them).
 */
@Suppress("TooManyFunctions") // Building, summarising, writing and reading the report, and the line tests it counts by.
internal object QualityReport {
    /** Lines longer than this with fewer than [MIN_POINTS_PER_KM] points per kilometre are sparse. */
    const val SPARSE_OVER_M = 500.0
    const val MIN_POINTS_PER_KM = 10.0

    /** A turn back by more than this, between points closer than [SPIKE_WITHIN_M], is a spike. */
    const val SPIKE_TURN_DEGREES = 150.0
    const val SPIKE_WITHIN_M = 20.0

    /** A dangling end within this of another trail line, but farther than [JOINED_M], missed a junction. */
    const val JUNCTION_NEAR_M = 10.0
    const val JOINED_M = PointSnapper.TOLERANCE_M

    /** How far back along a line from its end to look, to tell a line heading for another from one running beside it. */
    private const val APPROACH_BACK_M = 25.0

    /** How much nearer its end must be to the other line than the point [APPROACH_BACK_M] back, for the line to head for it. */
    private const val APPROACH_GAIN_M = 5.0

    fun of(data: OsmData, agency: List<AgencyDataset>, agencyData: AgencyData?, tread: SharedTread): SegmentQualityReport {
        val trailWays = data.ways.filter(::isTrailWay)
        val byDataset = trailWays.groupBy { datasetOf(it.rules) }
        val suspects = SuspectLines(data, trailWays)
        val datasets = buildList {
            if (DATASET_OSM in byDataset) add(DATASET_OSM)
            agency.map { it.rules.kind }.forEach { if (it !in this) add(it) }
        }
            .map { dataset ->
                val ways = byDataset[dataset].orEmpty()
                val rules = agency.firstOrNull { it.rules.kind == dataset }
                val counts = suspects.counts(ways)
                DatasetQuality(
                    dataset = dataset,
                    features = featuresOf(ways).size,
                    completeness = completeness(ways, rules?.rules).ifEmpty { null },
                    lastEdited = rules?.let(::layerEdited),
                    medianEdited =
                        if (rules == null) medianInstant(ways.mapNotNull { it.editedAt })
                        else medianInstant(agencyData?.editDates?.get(rules.rules).orEmpty()),
                    sparseLines = counts.sparse,
                    spikes = counts.spikes,
                    missedJunctions = counts.missedJunctions,
                )
            }
        val agreement =
            tread.agreement.map { (key, meters) ->
                DatasetAgreement(
                    key.dataset,
                    other = DATASET_OSM,
                    detail = key.detail,
                    sharedMeters = meters[0].roundToLong(),
                    agreedMeters = meters[1].roundToLong(),
                )
            }
        return SegmentQualityReport(datasets, agreement = agreement.ifEmpty { null })
    }

    /** One log line summarising [quality]. */
    fun summary(quality: DatasetQuality): String {
        val complete =
            quality.completeness.orEmpty().joinToString(", ") { "${it.detail} ${percent(it.given.toLong(), quality.features.toLong())}" }
        val edited = (quality.lastEdited ?: quality.medianEdited)?.toString()?.take(DATE_LENGTH) ?: "unknown"
        return "Quality ${quality.dataset}: ${quality.features} features" +
            (if (complete.isEmpty()) "" else "; $complete") +
            "; edited $edited; ${quality.sparseLines} sparse, ${quality.spikes} spikes, ${quality.missedJunctions} missed junctions"
    }

    /**
     * One log line counting the run's winter trails (segments/trail-candidates), so a preset's run can be checked before publishing: OSM
     * ways that are snowmobile or sled trails on their own, snowmobile and sled route relations, and ways marked as snowshoe routes.
     */
    fun winterSummary(data: OsmData): String {
        val ways = data.ways.filter { it.rules == TrailTags }
        fun ways(group: String) = ways.count { group in TrailTags.wayGroups(it.tags) }
        fun routes(group: String) = data.relations.count { group in TrailTags.relationGroups(it.tags) }
        val snowshoe = ways.count { TrailTags.isSnowshoeRoute(it.tags) }
        val snowmobile = SegmentSportGroup.SNOWMOBILE
        val sled = SegmentSportGroup.SLED
        return "Winter osm: ${ways(snowmobile)} snowmobile ways, ${routes(snowmobile)} snowmobile routes, " +
            "${ways(sled)} sled ways, ${routes(sled)} sled routes, $snowshoe snowshoe ways"
    }

    /**
     * One log line counting the run's lap tracks (segments/trail-candidates): OSM track ways, the candidates they gave, and the ways left
     * out, by why ([TrackCandidates.Skip]): mapped as an area or a building, indoors, not closed, or unnamed in no named venue.
     */
    fun trackSummary(data: OsmData): String {
        val read = TrackCandidates.read(data)
        val ways = data.ways.count { it.rules == TrailTags && TrailTags.isTrack(it.tags) }
        fun skipped(skip: TrackCandidates.Skip) = read.skipped[skip] ?: 0
        return "Tracks osm: $ways track ways gave ${read.candidates.size} candidates; skipped " +
            "${skipped(TrackCandidates.Skip.AREA)} areas, ${skipped(TrackCandidates.Skip.INDOOR)} indoor, " +
            "${skipped(TrackCandidates.Skip.UNCLOSED)} unclosed, ${skipped(TrackCandidates.Skip.UNNAMED)} unnamed outside any named venue"
    }

    /** The quality report file beside [candidates]: `<name>-quality.json`. */
    fun fileFor(candidates: File): File = File(candidates.absoluteFile.parentFile, "${candidates.nameWithoutExtension}-quality.json")

    fun write(file: File, report: SegmentQualityReport) = file.writeText(AtJson.encodeToString(SegmentQualityReport.serializer(), report))

    /** The report in [file], or null when there's none. */
    fun read(file: File): SegmentQualityReport? =
        file.takeIf { it.isFile }?.let { AtJson.decodeFromString(SegmentQualityReport.serializer(), it.readText()) }

    /** A trail line of the run: every agency way, and OSM ways that are trails for some sport group on their own. */
    fun isTrailWay(way: OsmWay): Boolean = way.rules is AgencyRules || way.rules.wayGroups(way.tags).isNotEmpty()

    /** Each feature's first way: an agency feature's parts are one feature; each OSM way is one. */
    private fun featuresOf(ways: List<OsmWay>): List<OsmWay> = ways.distinctBy { way ->
        way.tags[AgencyRules.KEY]?.substringBefore('#') ?: way.id.toString()
    }

    /**
     * Per detail, how many features gave it, for the details any feature gave and those [rules]' mapping maps, in [TrailDetail.all] order.
     */
    private fun completeness(ways: List<OsmWay>, rules: AgencyRules?): List<DetailCount> {
        val given = mutableMapOf<String, Int>()
        for (way in featuresOf(ways)) {
            val group = groupOf(way)
            for (detail in detailValues(way.rules.facts(way.tags, group)).keys) given.merge(detail, 1, Int::plus)
        }
        val mapped = (rules as? MappedRules)?.mapping?.attributes?.keys.orEmpty()
        return TrailDetail.all.filter { it in given || it in mapped }.map { DetailCount(it, given = given[it] ?: 0) }
    }

    private fun groupOf(way: OsmWay): String? =
        way.tags[AgencyRules.GROUPS]?.split(',')?.firstOrNull { it.isNotEmpty() } ?: way.rules.wayGroups(way.tags).minOrNull()

    /** The layer's last edit from `<kind>.meta.json` beside its file, as the fetch script writes it; null when there's none. */
    private fun layerEdited(dataset: AgencyDataset): Instant? {
        val meta = File(dataset.file.absoluteFile.parentFile, "${dataset.rules.kind}.meta.json").takeIf { it.isFile } ?: return null
        val json = runCatching { Json.parseToJsonElement(meta.readText()) as? JsonObject }.getOrNull()
        return (json?.get("lastEditDate") as? JsonPrimitive)?.longOrNull?.let(Instant::fromEpochMilliseconds)
    }

    /** The median of [millis] as an instant; an even count takes the mean of the middle two, rounded down. */
    private fun medianInstant(millis: List<Long>): Instant? = medianOfLongs(millis)?.let(Instant::fromEpochMilliseconds)

    private fun percent(part: Long, whole: Long): String = if (whole == 0L) "-" else "${(part * PERCENT + whole / 2) / whole}%"

    private const val PERCENT = 100L
    private const val DATE_LENGTH = 10

    /** Suspect-line counts for one dataset. */
    class Counts(val sparse: Int, val spikes: Int, val missedJunctions: Int)

    /**
     * Finds suspect lines among the run's trail lines ([trailWays]): sparse lines, spikes, and dangling ends heading for another trail line
     * they stop short of. A node shared with any way of [data] (roads included) is a junction.
     */
    class SuspectLines(data: OsmData, private val trailWays: List<OsmWay>) {
        private val coords = data.coords
        private val degree =
            HashMap<Long, Int>().apply { for (way in data.ways) for (node in way.nodes.distinct()) merge(node, 1, Int::plus) }
        private val cells: StretchIndex<OsmWay> by lazy { StretchIndex(trailWays.map { TaggedLine(it, pointsOf(it)) }, JUNCTION_NEAR_M) }

        fun counts(ways: List<OsmWay>): Counts {
            var sparse = 0
            var spikes = 0
            var missed = 0
            for (way in ways) {
                val points = pointsOf(way)
                if (points.size < 2) continue
                if (isSparse(points)) sparse++
                if (hasSpike(points)) spikes++
                missed +=
                    listOf(way.nodes.first() to points, way.nodes.last() to points.asReversed()).count { (node, fromEnd) ->
                        degree[node] == 1 && missesJunction(way, fromEnd)
                    }
            }
            return Counts(sparse, spikes, missed)
        }

        private fun pointsOf(way: OsmWay): List<GeoPoint> = way.nodes.asList().mapNotNull { coords[it] }

        /** Whether the end at [fromEnd]'s first point heads for another trail line and stops between [JOINED_M] and [JUNCTION_NEAR_M]. */
        private fun missesJunction(way: OsmWay, fromEnd: List<GeoPoint>): Boolean {
            val end = fromEnd.first()
            val back = pointBack(fromEnd)
            // Every stretch that could decide it: within JUNCTION_NEAR_M of the end, or near enough the point back to rule an approach out.
            val near = cells.within(end, JUNCTION_NEAR_M + APPROACH_BACK_M + APPROACH_GAIN_M).filter { it.tag !== way }.groupBy { it.tag }
            return near.values.any { stretches ->
                val atEnd = stretches.minOf { SegmentGeometry.toSegmentMeters(end, it.a, it.b) }
                atEnd > JOINED_M &&
                    atEnd <= JUNCTION_NEAR_M &&
                    stretches.minOf { SegmentGeometry.toSegmentMeters(back, it.a, it.b) } > atEnd + APPROACH_GAIN_M
            }
        }

        /** The point [APPROACH_BACK_M] along [fromEnd] from its first point, or its last when it's shorter. */
        private fun pointBack(fromEnd: List<GeoPoint>): GeoPoint = SegmentGeometry.pointAlong(fromEnd, APPROACH_BACK_M) ?: fromEnd.last()
    }

    /** Whether a line over [SPARSE_OVER_M] has fewer than [MIN_POINTS_PER_KM] points per kilometre. */
    fun isSparse(points: List<GeoPoint>): Boolean {
        val meters = SegmentGeometry.lengthMeters(points)
        return meters > SPARSE_OVER_M && points.size / (meters / METERS_PER_KM) < MIN_POINTS_PER_KM
    }

    /** Whether a line turns back by more than [SPIKE_TURN_DEGREES] at a point whose neighbours are both within [SPIKE_WITHIN_M]. */
    fun hasSpike(points: List<GeoPoint>): Boolean =
        (1 until points.lastIndex).any { i ->
            val (a, b, c) = Triple(points[i - 1], points[i], points[i + 1])
            SegmentGeometry.distanceMeters(a, b) < SPIKE_WITHIN_M &&
                SegmentGeometry.distanceMeters(b, c) < SPIKE_WITHIN_M &&
                turnDegrees(a, b, c) > SPIKE_TURN_DEGREES
        }

    /** How far the heading changes at [b] from [a] to [c], 0 to 180 degrees. */
    private fun turnDegrees(a: GeoPoint, b: GeoPoint, c: GeoPoint): Double {
        val scale = cos(b.lat * PI / HALF_TURN)
        val first = atan2(b.lat - a.lat, (b.lng - a.lng) * scale)
        val second = atan2(c.lat - b.lat, (c.lng - b.lng) * scale)
        val turn = abs(second - first) * HALF_TURN / PI
        return if (turn > HALF_TURN) FULL_TURN - turn else turn
    }

    private const val METERS_PER_KM = 1000.0
    private const val HALF_TURN = 180.0
    private const val FULL_TURN = 360.0
}

/** [facts]' value for each [TrailDetail] it gives, comparable with `==`; the season is one detail, its three fields together. */
internal fun detailValues(facts: WayFacts): Map<String, Any> = buildMap {
    put(TrailDetail.SURFACE, facts.surface)
    put(TrailDetail.SMOOTHNESS, facts.smoothness)
    put(TrailDetail.SAC_SCALE, facts.sacScale)
    put(TrailDetail.MTB_SCALE, facts.mtbScale)
    put(TrailDetail.MTB_SCALE_IMBA, facts.mtbScaleImba)
    put(TrailDetail.MTB_SCALE_UPHILL, facts.mtbScaleUphill)
    put(TrailDetail.PISTE_DIFFICULTY, facts.pisteDifficulty)
    put(TrailDetail.PISTE_GROOMING, facts.pisteGrooming)
    put(TrailDetail.TRAIL_CLASS, facts.trailClass)
    put(TrailDetail.DIFFICULTY, facts.difficulty)
    put(TrailDetail.VISIBILITY, facts.visibility)
    put(TrailDetail.WIDTH, facts.widthCm)
    put(TrailDetail.GRADE, facts.gradePercent)
    put(TrailDetail.LIT, facts.lit)
    put(TrailDetail.DOG, facts.dog)
    put(TrailDetail.HORSE, facts.horse)
    put(TrailDetail.WHEELCHAIR, facts.wheelchair)
    if (facts.seasonal != null || facts.seasons != null || facts.open != null) {
        put(TrailDetail.SEASON, Triple(facts.seasonal, facts.seasons, facts.open))
    }
    put(TrailDetail.OPERATOR, facts.operator)
    put(TrailDetail.WEBSITE, facts.website)
}
    .filterValues { it != null }
    .mapValues { checkNotNull(it.value) }
