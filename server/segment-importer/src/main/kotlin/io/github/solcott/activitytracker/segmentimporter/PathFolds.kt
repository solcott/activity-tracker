package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.PathSection
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PathCandidate
import io.github.solcott.activitytracker.location.PathOverlap
import io.github.solcott.activitytracker.location.SegmentGeometry
import kotlin.math.roundToLong

/**
 * Which agency trail paths another path stands for (segments/path-import, [TrailPaths.folded]): one that follows it for
 * [PathOverlap.IMPORTED_SHARE] of its length, or, into an OSM path whose name or one of whose sections' names agrees, for [NAMED_SHARE] and
 * [NAMED_MIN_METERS]; and the sections an OSM path gains from the agency paths it stands for.
 */
internal object PathFolds {
    /** The least share of an agency path that must follow an OSM path whose name agrees, for the OSM path to stand for it. */
    const val NAMED_SHARE = 0.6

    /** And the least it must follow it for, in meters, so a short spur of a similar name stays its own path. */
    const val NAMED_MIN_METERS = 150.0

    private const val PERCENT = 100

    /** Which of the other paths a path follows enough to be dropped into it, how far, and whether only because their names agree. */
    data class Cover(val into: String, val share: Double, val meters: Double, val named: Boolean)

    /** The agency paths OSM paths stand for, as agency path id to OSM path id, and the OSM paths' sections that gained candidates. */
    class OsmFolds(val into: Map<String, String>, val sections: Map<String, List<PathSection>>)

    /**
     * Which of [agency]'s paths an [osm] path stands for, by geometry or, with [names], by an agreeing name too, printing each fold made on
     * names; and, with [names], the sections that gain the [members] (candidate ids) of agency paths whose names agree with theirs.
     */
    @Suppress("LongParameterList") // The two sources' paths, their decoded lines, and how names and candidates are matched.
    fun intoOsm(
        agency: List<PathEntry>,
        osm: List<PathEntry>,
        lines: Map<String, List<List<GeoPoint>>>,
        boxes: Map<String, PathBox>,
        names: NameAgreement?,
        members: Map<String, List<String>>,
    ): OsmFolds {
        val agreeing = names?.let { n -> { path: PathEntry, other: PathEntry -> agrees(n, path, other) } }
        val osmById = osm.associateBy { it.id }
        val folds = agency.mapNotNull { path -> covering(path, osm, lines, boxes, agreeing)?.let { path to it } }
        for ((path, cover) in folds.filter { it.second.named }) {
            val percent = (cover.share * PERCENT).roundToLong()
            val into = osmById.getValue(cover.into).name
            println("Folded ${path.name} into $into by name: $percent% followed, ${cover.meters.roundToLong()} m")
        }
        val sections = names?.let { sectionJoins(folds.map { (path, cover) -> path to osmById.getValue(cover.into) }, it, members) }
        return OsmFolds(folds.associate { (path, cover) -> path.id to cover.into }, sections.orEmpty())
    }

    /**
     * The one of [others]' paths that at least [PathOverlap.IMPORTED_SHARE] of [path] follows, else, by [agrees], the one whose name agrees
     * that it follows furthest, at least [NAMED_SHARE] of its length and [NAMED_MIN_METERS]; null for neither.
     */
    fun covering(
        path: PathEntry,
        others: List<PathEntry>,
        lines: Map<String, List<List<GeoPoint>>>,
        boxes: Map<String, PathBox>,
        agrees: ((PathEntry, PathEntry) -> Boolean)? = null,
    ): Cover? {
        val (length, most) = followed(path, others, lines, boxes) ?: return null
        val byGeometry =
            most
                .firstOrNull()
                ?.takeIf { it.value >= length * PathOverlap.IMPORTED_SHARE }
                ?.let { Cover(it.key, it.value / length, it.value, false) }
        val byId = others.associateBy { it.id }
        val byName = agrees?.let { agree ->
            most
                .firstOrNull { (id, meters) ->
                    meters >= length * NAMED_SHARE && meters >= NAMED_MIN_METERS && agree(path, byId.getValue(id))
                }
                ?.let { Cover(it.key, it.value / length, it.value, true) }
        }
        return byGeometry ?: byName
    }

    /**
     * [path]'s length and how far it follows each of [others]' paths near it, furthest first; null when it has no length or none is near.
     */
    private fun followed(
        path: PathEntry,
        others: List<PathEntry>,
        lines: Map<String, List<List<GeoPoint>>>,
        boxes: Map<String, PathBox>,
    ): Pair<Double, List<Map.Entry<String, Double>>>? {
        val pieces = lines.getValue(path.id).filter { it.size >= 2 }
        val length = pieces.sumOf(SegmentGeometry::lengthMeters)
        val box = boxes.getValue(path.id)
        val candidates =
            others
                .filter { boxes.getValue(it.id).near(box, SegmentGeometry.CORRIDOR_M) }
                .map { PathCandidate(it.id, lines.getValue(it.id)) }
        if (length <= 0.0 || candidates.isEmpty()) return null
        val followed = mutableMapOf<String, Double>()
        for (piece in pieces) PathOverlap.overlaps(piece, candidates).forEach { (id, m) -> followed.merge(id, m, Double::plus) }
        return length to followed.entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
    }

    /** Whether [path]'s name agrees with [other]'s or with one of [other]'s sections' names. */
    private fun agrees(names: NameAgreement, path: PathEntry, other: PathEntry): Boolean =
        names.agree(path.name, other.name) || other.sections.orEmpty().any { names.agree(path.name, it.name) }

    /**
     * The sections of each OSM path in [folds] once the agency paths dropped into it join the first of its sections whose name theirs
     * agrees with by [names], unless theirs agrees with the OSM path's own name: their [members] in that section, each candidate in only
     * one section, within the record's limits. Only paths whose sections change are listed.
     */
    private fun sectionJoins(
        folds: List<Pair<PathEntry, PathEntry>>,
        names: NameAgreement,
        members: Map<String, List<String>>,
    ): Map<String, List<PathSection>> =
        folds
            .groupBy({ it.second }, { it.first })
            .mapNotNull { (osm, absorbed) ->
                val sections = osm.sections.orEmpty()
                val listed = sections.flatMapTo(mutableSetOf()) { it.segments }
                val added = mutableMapOf<Int, MutableSet<String>>()
                val joining =
                    absorbed
                        .sortedBy { it.id }
                        .filterNot { names.agree(it.name, osm.name) }
                        .mapNotNull { path ->
                            sections.indexOfFirst { names.agree(path.name, it.name) }.takeIf { it >= 0 }?.let { path to it }
                        }
                for ((path, at) in joining) {
                    val fresh = members[path.id].orEmpty().filter { listed.add(it) }
                    if (fresh.isNotEmpty()) added.getOrPut(at) { mutableSetOf() } += fresh
                }
                added
                    .takeIf { it.isNotEmpty() }
                    ?.let { more ->
                        osm.id to
                            sections.mapIndexed { i, section ->
                                more[i]?.let {
                                    section.copy(segments = (section.segments + it).distinct().sorted().take(PathSection.MAX_SEGMENTS))
                                } ?: section
                            }
                    }
            }
            .toMap()

    /** The ids of the kept candidates that follow only [trails]' agency features, sorted. */
    fun membersOf(trails: List<Trail>, byFeature: Map<String, List<Candidate>>, agencyKeys: Map<Long, String>): List<String> {
        val features = trails.flatMap { it.ways }.mapNotNullTo(mutableSetOf(), agencyKeys::get)
        return features
            .flatMap { byFeature[it].orEmpty() }
            .filter { features.containsAll(it.agencyFeatures) }
            .map { it.id }
            .distinct()
            .sorted()
    }
}
