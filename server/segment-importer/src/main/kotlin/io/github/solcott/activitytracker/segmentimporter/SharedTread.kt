package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.TrailDetail
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.ceil
import kotlin.math.max

/** What [SharedTread.agreement] counts by: an agency or mapped [dataset]'s kind, and a [TrailDetail]. */
internal data class AgreementKey(val dataset: String, val detail: String)

/** A piece of a trail's edge, [meters] long, along [lent], the other source's way on the same tread, or along none. */
internal class TreadPiece(val meters: Double, val lent: OsmWay?)

/**
 * Where OSM lines and agency or mapped-dataset lines follow one tread (segments/trail-attributes): each trail's edges are cut into pieces
 * at most [SAMPLE_M] long, and each piece lies along the nearest way of the other source within [NEAR_M] of its middle, ties to the lower
 * way id, when such pieces run along that way for at least [RUN_M] in a row. Crossings, junction approaches and parallel lines farther
 * apart lend nothing. Each source's ways are indexed by [StretchIndex], built once per extract and only when a trail of the other source
 * asks; OSM ways only where they come within [NEAR_M] of an agency way, since only agency trails look them up.
 */
internal class SharedTread(data: OsmData) {
    private val coords = data.coords
    private val agencyWays = data.ways.filter { it.rules is AgencyRules }

    /**
     * OSM ways that may carry a trail: not excluded and not a ski lift. Roads are excluded, so a road beside an agency trail never lends.
     */
    private val osmWays = data.ways.filter { it.rules !is AgencyRules && !it.rules.excluded(it.tags) && "aerialway" !in it.tags }

    private val agencyCells: StretchIndex<OsmWay> by lazy { index(agencyWays) { true } }
    private val osmCells: StretchIndex<OsmWay> by lazy { index(osmWays) { agencyCells.reaches(it) } }

    /** Trail metres lent between OSM and each agency dataset, by its kind, counted for the trails [piecesOf] was asked to count. */
    val sharedMeters: Map<String, Double>
        field = sortedMapOf<String, Double>()

    /**
     * Where OSM and each agency dataset share tread and both give a detail, by (dataset kind, detail): the shared metres and those where
     * the two values agree (segments/trail-data-quality), counted for the trails [piecesOf] was asked to count.
     */
    val agreement: Map<AgreementKey, DoubleArray>
        field = sortedMapOf<AgreementKey, DoubleArray>(compareBy({ it.dataset }, { it.detail }))

    private val waysById by lazy { data.ways.associateBy { it.id } }
    private val factsCache = HashMap<Pair<Long, String>, Map<String, Any>>()

    /** The agency edges (way, and its two nodes in order) whose agreement is counted, so a tread followed by several groups counts once. */
    private val agreedEdges = HashSet<Triple<Long, Long, Long>>()

    /** [ways]' stretches between nodes that both have coordinates, those [keep] keeps. */
    private fun index(ways: List<OsmWay>, keep: (Stretch<OsmWay>) -> Boolean): StretchIndex<OsmWay> =
        StretchIndex(ways.flatMap { way -> runsWithCoords(way).map { TaggedLine(way, it) } }, NEAR_M, keep)

    /** [way]'s points split where a node has no coordinates, so no stretch jumps the gap. */
    private fun runsWithCoords(way: OsmWay): List<List<GeoPoint>> {
        val runs = mutableListOf<List<GeoPoint>>()
        val run = mutableListOf<GeoPoint>()
        for (node in way.nodes) {
            val point = coords[node]
            if (point != null) {
                run += point
            } else if (run.isNotEmpty()) {
                runs += run.toList()
                run.clear()
            }
        }
        if (run.isNotEmpty()) runs += run.toList()
        return runs
    }

    /** Each edge of [trail]'s pieces, in order, their metres summing to the edge's; adds the lent metres to [sharedMeters] when [count]. */
    fun piecesOf(trail: Trail, count: Boolean = false): List<List<TreadPiece>> {
        val agency = trail.rules is AgencyRules
        val other = if (agency) osmWays else agencyWays
        val edges = 0 until trail.nodes.lastIndex
        val lengths = edges.map { SegmentGeometry.distanceMeters(trail.points[it], trail.points[it + 1]) }
        if (other.isEmpty()) return edges.map { listOf(TreadPiece(lengths[it], null)) }
        val cells = if (agency) osmCells else agencyCells
        val edgeOf = mutableListOf<Int>()
        val samples = mutableListOf<TreadPiece>()
        for (edge in edges) {
            val (a, b) = trail.points[edge] to trail.points[edge + 1]
            val n = max(1, ceil(lengths[edge] / SAMPLE_M).toInt())
            for (k in 0 until n) {
                val f = (k + HALF) / n
                val middle = GeoPoint(a.lat + (b.lat - a.lat) * f, a.lng + (b.lng - a.lng) * f)
                edgeOf += edge
                samples += TreadPiece(lengths[edge] / n, cells.nearest(middle, BY_ID))
            }
        }
        dropShortRuns(samples)
        if (count) {
            // The edges this trail counts agreement for: every sample of an edge it was first to reach.
            val ownEdges = HashSet<Triple<Long, Long, Long>>()
            samples.forEachIndexed { i, sample ->
                val lent = sample.lent ?: return@forEachIndexed
                val kind = ((if (agency) trail.rules else lent.rules) as AgencyRules).kind
                sharedMeters.merge(kind, sample.meters, Double::plus)
                // Counted from the dataset's side only, and each edge once whichever groups' trails follow it, so shared metres are the
                // dataset's.
                val edge = edgeOf[i]
                val key =
                    Triple(
                        trail.edgeWays[edge],
                        minOf(trail.nodes[edge], trail.nodes[edge + 1]),
                        maxOf(trail.nodes[edge], trail.nodes[edge + 1]),
                    )
                if (agency && (key in ownEdges || agreedEdges.add(key))) {
                    ownEdges += key
                    waysById[trail.edgeWays[edge]]?.let { own -> countAgreement(kind, own, lent, trail.group, sample.meters) }
                }
            }
        }
        val perEdge = edges.map { mutableListOf<TreadPiece>() }
        samples.forEachIndexed { i, sample -> perEdge[edgeOf[i]] += sample }
        return perEdge.map(::joined)
    }

    /** Adds [meters] of [own] lying along [lent] to [agreement] for each detail both give, and to its agreed metres when they're equal. */
    private fun countAgreement(kind: String, own: OsmWay, lent: OsmWay, group: String, meters: Double) {
        val mine = detailsOf(own, group)
        val theirs = detailsOf(lent, group)
        for ((detail, value) in mine) {
            val other = theirs[detail] ?: continue
            val counts = agreement.getOrPut(AgreementKey(kind, detail)) { DoubleArray(2) }
            counts[0] += meters
            if (value == other) counts[1] += meters
        }
    }

    private fun detailsOf(way: OsmWay, group: String): Map<String, Any> =
        factsCache.getOrPut(way.id to group) { detailValues(way.rules.facts(way.tags, group)) }

    /** Clears the lent way of every run of [samples] along one way shorter than [RUN_M]. */
    private fun dropShortRuns(samples: MutableList<TreadPiece>) {
        var start = 0
        while (start < samples.size) {
            val way = samples[start].lent
            var end = start
            var meters = 0.0
            while (end < samples.size && samples[end].lent === way) meters += samples[end++].meters
            if (way != null && meters < RUN_M) for (i in start until end) samples[i] = TreadPiece(samples[i].meters, null)
            start = end
        }
    }

    /** [pieces] with neighbours along the same way (or none) joined. */
    private fun joined(pieces: List<TreadPiece>): List<TreadPiece> =
        pieces.fold(mutableListOf()) { out, piece ->
            val last = out.lastOrNull()
            if (last != null && last.lent === piece.lent) out[out.lastIndex] = TreadPiece(last.meters + piece.meters, piece.lent)
            else out += piece
            out
        }

    companion object {
        /** How long a sampled piece of a trail is at most, in meters. */
        const val SAMPLE_M = ClosureFilter.SAMPLE_M

        /** How near the other source's way a piece's middle must be to lie on it: [ClosureFilter]'s tolerance, proved on Utah data. */
        const val NEAR_M = ClosureFilter.NEAR_M

        /** How far pieces must run along one way to share its tread, as far as a difficulty must run to count. */
        const val RUN_M = TrailAttributeCombiner.HARDEST_ALONG_M

        private const val HALF = 0.5

        /** The nearest way's tie-break: the lower id, so what a trail lies along, and the ids derived from it, are deterministic. */
        private val BY_ID = compareBy<OsmWay> { it.id }

        /** The details whose agency or dataset value wins over OSM's: the land manager sets access; OSM wins every other. */
        val AGENCY_FIRST = setOf(TrailDetail.DOG, TrailDetail.HORSE, TrailDetail.WHEELCHAIR, TrailDetail.OPERATOR)

        /** [own] facts of a stretch lying along [lent], the other source's way's facts, merged by [merge]; [own] alone without [lent]. */
        fun merged(own: WayFacts, lent: WayFacts?, ownIsAgency: Boolean): WayFacts =
            when {
                lent == null -> own
                ownIsAgency -> merge(osm = lent, agency = own)
                else -> merge(osm = own, agency = lent)
            }

        /**
         * One stretch's facts from an OSM way's and an agency way's along the same tread (segments/trail-attributes): per detail, the
         * [AGENCY_FIRST] ones from [agency] when it gives one, every other from [osm] when it gives one, else from whichever does; each
         * keeps the source it came from. The season (seasonal, seasons, open dates) is one detail, taken whole from one side.
         */
        fun merge(osm: WayFacts, agency: WayFacts): WayFacts {
            if (agency == WayFacts.NONE || osm == WayFacts.NONE) return if (agency == WayFacts.NONE) osm else agency
            val sources = mutableMapOf<String, String>()
            fun <T : Any> pick(detail: String, fromOsm: T?, fromAgency: T?): T? {
                val sides = listOf(fromOsm to osm, fromAgency to agency).let { if (detail in AGENCY_FIRST) it.reversed() else it }
                val (value, side) = sides.firstOrNull { it.first != null } ?: return null
                side.sourceOf(detail)?.let { sources[detail] = it }
                return value
            }
            fun WayFacts.hasSeason() = seasonal != null || seasons != null || open != null
            val season = pick(TrailDetail.SEASON, osm.takeIf { it.hasSeason() }, agency.takeIf { it.hasSeason() })
            return WayFacts(
                    surface = pick(TrailDetail.SURFACE, osm.surface, agency.surface),
                    smoothness = pick(TrailDetail.SMOOTHNESS, osm.smoothness, agency.smoothness),
                    sacScale = pick(TrailDetail.SAC_SCALE, osm.sacScale, agency.sacScale),
                    mtbScale = pick(TrailDetail.MTB_SCALE, osm.mtbScale, agency.mtbScale),
                    mtbScaleImba = pick(TrailDetail.MTB_SCALE_IMBA, osm.mtbScaleImba, agency.mtbScaleImba),
                    mtbScaleUphill = pick(TrailDetail.MTB_SCALE_UPHILL, osm.mtbScaleUphill, agency.mtbScaleUphill),
                    pisteDifficulty = pick(TrailDetail.PISTE_DIFFICULTY, osm.pisteDifficulty, agency.pisteDifficulty),
                    pisteGrooming = pick(TrailDetail.PISTE_GROOMING, osm.pisteGrooming, agency.pisteGrooming),
                    trailClass = pick(TrailDetail.TRAIL_CLASS, osm.trailClass, agency.trailClass),
                    difficulty = pick(TrailDetail.DIFFICULTY, osm.difficulty, agency.difficulty),
                    visibility = pick(TrailDetail.VISIBILITY, osm.visibility, agency.visibility),
                    widthCm = pick(TrailDetail.WIDTH, osm.widthCm, agency.widthCm),
                    gradePercent = pick(TrailDetail.GRADE, osm.gradePercent, agency.gradePercent),
                    lit = pick(TrailDetail.LIT, osm.lit, agency.lit),
                    dog = pick(TrailDetail.DOG, osm.dog, agency.dog),
                    horse = pick(TrailDetail.HORSE, osm.horse, agency.horse),
                    wheelchair = pick(TrailDetail.WHEELCHAIR, osm.wheelchair, agency.wheelchair),
                    snowshoe = osm.snowshoe ?: agency.snowshoe,
                    seasonal = season?.seasonal,
                    seasons = season?.seasons,
                    open = season?.open,
                    operator = pick(TrailDetail.OPERATOR, osm.operator, agency.operator),
                    website = pick(TrailDetail.WEBSITE, osm.website, agency.website),
                    detailSources = sources,
                )
                .withWhitewaterOf(if (osm.whitewaterClass != null) osm else agency)
        }
    }
}

/** These facts with [from]'s whitewater class and hardest rapid, which come together from one side. */
private fun WayFacts.withWhitewaterOf(from: WayFacts): WayFacts =
    copy(whitewaterClass = from.whitewaterClass, whitewaterHardest = from.whitewaterHardest)
