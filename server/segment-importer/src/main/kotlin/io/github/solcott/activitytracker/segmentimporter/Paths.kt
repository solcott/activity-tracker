package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.atproto.crypto.base32
import io.github.solcott.activitytracker.lexicon.app.OfficialText
import io.github.solcott.activitytracker.lexicon.app.PathCredit
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathRecord
import io.github.solcott.activitytracker.lexicon.app.PathSection
import io.github.solcott.activitytracker.lexicon.app.RiverGauge
import io.github.solcott.activitytracker.lexicon.app.SegmentSource
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PathOverlap
import io.github.solcott.activitytracker.location.SegmentGeometry
import java.io.Writer
import java.security.MessageDigest
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToLong
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The paths file's format; bump it when what a line holds changes. */
internal const val PATHS_VERSION = 11

/** The first line of a paths file. */
@Serializable internal data class PathsHeader(val region: String, val pathsVersion: Int)

/** Each later line: one trail or road a region's segments may lie on (segments/path-import). */
@Serializable
internal data class PathEntry(
    /** The record key it's published under: stable across extracts ([PathIds]). */
    val id: String,
    /** A [PathKind] value. */
    val kind: String,
    val name: String,
    /** Its line in pieces, each encoded as a `feed.segment` line, at most [PathRecord.MAX_LINES]. */
    val lines: List<String>,
    val lengthMeters: Long,
    val source: String,
    val license: String,
    val attribution: String? = null,
    /** The sport groups it is open to; null for any, as a road. */
    val sports: List<String>? = null,
    /**
     * The sections of its trail family that the extract's kept candidates on it are named after, by name, each with those candidates' ids
     * sorted (segments/path-import); null for none. Files written before sections read as none.
     */
    val sections: List<PathSection>? = null,
    /**
     * The ids of the extract's kept candidates on it that none of its [sections] lists (segments/path-import): its family's candidates
     * whose ways are on it and the members of agency paths written only as it, sorted, at most [PathRecord.MAX_SEGMENTS]; null for none.
     * Files written before members read as none.
     */
    val segments: List<String>? = null,
    /**
     * What its ways say about it, combined over all of them across its sport groups (segments/trail-attributes); null when nothing is
     * known.
     */
    val trail: TrailAttributes? = null,
    /**
     * The mapped datasets' features its line lies along, as `<dataset id>:<key>` (segments/path-import), at most
     * [FeatureMatcher.MAX_ON_PATH]; null for none.
     */
    val features: List<String>? = null,
    /** Its land manager's description, credited to its dataset (segments/path-media); null for none. */
    val description: OfficialText? = null,
    /** Where its land manager's photo is published, credited to its dataset (segments/path-media); null for none. */
    val photo: PhotoSource? = null,
    /**
     * Where the land manager's photo of each of its [sections] is published, by section name, from the agency trail folded into it
     * (segments/path-import); null for none. A section's description is on the section itself, and [sections] never hold a photo here.
     */
    val sectionPhotos: Map<String, PhotoSource>? = null,
    /**
     * The credits of its [lines] pieces whose data came from another source than its own: the stretches of agency paths folded into it
     * (segments/path-import, [PathStretches]); null for none. Files written before credits read as none.
     */
    val credits: List<PathCredit>? = null,
    /**
     * The OSM elements of the whitewater sections it was made from, `r<id>` or `w<id>` (segments/whitewater-sections), which a gauge
     * mapping file names a section by; null for any other path. Files written before sections read as none.
     */
    val sectionElements: List<String>? = null,
    /**
     * A river path's gauge and runnable range (segments/whitewater-sections), from the region's gauge mapping file at `publish-paths`
     * ([RiverGauges]); never written to a paths file.
     */
    val river: RiverGauge? = null,
)

/**
 * A path's official photo as a paths file holds it (segments/path-media): the [url] its dataset publishes it at, which `publish-paths`
 * downloads and re-hosts and no record ever holds, and its credit.
 */
@Serializable internal data class PhotoSource(val url: String, val attribution: String, val license: String)

private val json = Json { explicitNulls = false }

/** The paths file: a header line, then one line per path, in the order given. */
internal fun writePaths(out: Writer, region: String, paths: List<PathEntry>) {
    out.appendLine(json.encodeToString(PathsHeader.serializer(), PathsHeader(region, PATHS_VERSION)))
    for (path in paths) out.appendLine(json.encodeToString(PathEntry.serializer(), path))
}

/** A paths file read back: its region and its paths. */
internal data class PathsFile(val region: String, val paths: List<PathEntry>)

internal fun readPaths(lines: Sequence<String>): PathsFile {
    val iterator = lines.filter { it.isNotBlank() }.iterator()
    require(iterator.hasNext()) { "an empty paths file" }
    val header = json.decodeFromString(PathsHeader.serializer(), iterator.next())
    require(header.pathsVersion == PATHS_VERSION) {
        "a paths file of format version ${header.pathsVersion}; this importer reads version $PATHS_VERSION"
    }
    return PathsFile(header.region, iterator.asSequence().map { json.decodeFromString(PathEntry.serializer(), it) }.toList())
}

/** Stable path ids: from the kind, the name and the source features at the two ends, whichever way the line runs. */
internal object PathIds {
    private const val ID_CHARS = 26

    fun of(kind: String, name: String, endA: String, endB: String): String {
        val (first, last) = listOf(endA, endB).sorted()
        val key = "$kind|$name|$first|$last"
        return MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).base32().take(ID_CHARS)
    }
}

/** A path's line as pieces that each fit a record: split into at most [PathRecord.MAX_LINES] stretches, each simplified. */
internal object PathPieces {
    /** The longest stretch one piece holds before the line is split further, in meters. */
    private const val PIECE_M = 40_000.0

    fun of(points: List<GeoPoint>): List<String> {
        if (points.size < 2) return emptyList()
        val length = SegmentGeometry.lengthMeters(points)
        val count = ceil(length / max(PIECE_M, length / PathRecord.MAX_LINES)).toInt().coerceIn(1, PathRecord.MAX_LINES)
        val target = length / count
        val pieces = mutableListOf<List<GeoPoint>>()
        var start = 0
        var along = 0.0
        for (i in 1 until points.size) {
            along += SegmentGeometry.distanceMeters(points[i - 1], points[i])
            if (along >= target && pieces.size < count - 1 && i < points.lastIndex) {
                pieces += points.subList(start, i + 1)
                start = i
                along = 0.0
            }
        }
        pieces += points.subList(start, points.size)
        return pieces.map { SegmentGeometry.encodePolyline(CandidateCutter.simplified(it)) }
    }

    fun lengthOf(lines: List<String>): Long =
        lines.sumOf { SegmentGeometry.lengthMeters(SegmentGeometry.decodePolyline(it).orEmpty()) }.roundToLong()
}

/**
 * A region's trail paths (segments/path-import): one for each trail family, the trails of one name or of one family of sections (a parent
 * trail's family, else the name before " - ") whose ways touch, across every sport group. Each is named after its family, open to its
 * trails' sport groups, and holds each of its ways once, in as few pieces as its trails allow. An agency trail that OSM also maps gives
 * only OSM's path ([folded]).
 */
internal object TrailPaths {
    /**
     * [trails]' paths, each listing the sections of the kept [candidates] on it ([sectionsOf]) and holding what its [ways] say about it
     * ([attributesOf]).
     */
    @Suppress("LongParameterList") // The trails, and what each path is read against.
    fun of(
        trails: List<Trail>,
        agencyKeys: Map<Long, String>,
        candidates: List<Candidate> = emptyList(),
        ways: Map<Long, OsmWay> = emptyMap(),
        tread: SharedTread? = null,
        precedence: DatasetPrecedence = DatasetPrecedence.NONE,
        media: Map<String, FeatureMedia> = emptyMap(),
        words: GenericWords = GenericWords.ENGLISH,
        rapids: List<RapidPoint> = emptyList(),
    ): List<PathEntry> {
        // Each agency candidate by the first feature it follows, so an agency path finds the ones on it ([PathFolds.membersOf]).
        val byFeature = candidates.filter { it.agencyFeatures.isNotEmpty() }.groupBy { it.agencyFeatures.first() }
        val members = mutableMapOf<String, List<String>>()
        // By dataset, not source, so two agency datasets' trails of one name stay apart and precedence picks between them ([folded]).
        val byFamily =
            candidates
                .filter { it.family != null }
                .groupBy { it.family to (it.agencyFeatures.firstOrNull()?.substringBefore(':') ?: it.source) }
        val sectioned = byFamily.mapValues { (_, family) -> family.filter { it.section != null } }
        val kinds = mutableMapOf<String, String>()
        val entries =
            trails
                // A river is a path of its own, never folded with a same-named trail or with a section that couldn't be oriented.
                .groupBy { trail -> Triple(trail.familyKey, (trail.rules as? AgencyRules)?.kind ?: trail.rules.source, trail.river) }
                .flatMap { (triple, family) ->
                    val key = triple.first to triple.second
                    touching(family).mapNotNull { near ->
                        val sections = PathMemberLists.sectionsOf(near, sectioned[key].orEmpty(), agencyKeys)
                        val path =
                            entry(key.first, near, agencyKeys)
                                ?.let { path ->
                                    path.copy(
                                        sections = sections,
                                        segments = PathMemberLists.unsectionedOf(near, byFamily[key].orEmpty(), agencyKeys, sections),
                                        trail = attributesOf(near, ways, tread).withRapidsOf(path, near, rapids),
                                    )
                                }
                                ?.withMediaOf(near, agencyKeys, media)
                        (near.first().rules as? AgencyRules)?.let { rules ->
                            path?.let {
                                kinds[it.id] = rules.kind
                                members[it.id] = PathFolds.membersOf(near, byFeature, agencyKeys)
                            }
                        }
                        path
                    }
                }
        val pointsOf = candidates.associate { it.id to it.points }
        return folded(entries, kinds, precedence, NameAgreement(words), members).map { PathMemberLists.onItsLine(it, pointsOf) }
    }

    /**
     * What [trails]' ways say about their path (segments/trail-attributes): each way once, along the trail it runs longest on, weighted by
     * its length there, read for the most open of its trails' sport groups, the one whose use is open longest (a Forest Service use's open
     * dates), and merged along each piece with what the other source's way sharing its tread says ([SharedTread]), read the same way.
     */
    private fun attributesOf(trails: List<Trail>, ways: Map<Long, OsmWay>, tread: SharedTread?): TrailAttributes? {
        val meters = mutableMapOf<Long, Double>()
        val pieces = mutableMapOf<Long, List<TreadPiece>>()
        val groups = mutableMapOf<Long, MutableSet<String>>()
        for (trail in trails) {
            val trailPieces = tread?.piecesOf(trail)
            val along = mutableMapOf<Long, MutableList<TreadPiece>>()
            for (edge in 0 until trail.nodes.lastIndex) {
                val edgePieces =
                    trailPieces?.get(edge)
                        ?: listOf(TreadPiece(SegmentGeometry.distanceMeters(trail.points[edge], trail.points[edge + 1]), null))
                along.getOrPut(trail.edgeWays[edge]) { mutableListOf() } += edgePieces
            }
            for ((way, wayPieces) in along) {
                val m = wayPieces.sumOf { it.meters }
                if (m > (meters[way] ?: -1.0)) {
                    meters[way] = m
                    pieces[way] = wayPieces
                }
                groups.getOrPut(way) { sortedSetOf() } += trail.group
            }
        }
        val agency = trails.first().rules is AgencyRules
        fun factsOf(way: OsmWay, wayGroups: Set<String>) = wayGroups.map { group -> way.rules.facts(way.tags, group) }.mostOpen()
        return TrailAttributeCombiner.combine(
            pieces.entries
                .sortedBy { it.key }
                .flatMap { (id, wayPieces) ->
                    val wayGroups = groups.getValue(id)
                    val own = ways[id]?.let { factsOf(it, wayGroups) } ?: WayFacts.NONE
                    wayPieces.map { piece ->
                        FactsAlong(SharedTread.merged(own, piece.lent?.let { factsOf(it, wayGroups) }, agency), piece.meters)
                    }
                },
        )
    }

    /**
     * This agency path with the description and photo of the features it runs along longest (segments/path-media): each from the feature
     * with the most length on it that has one, credited to their dataset.
     */
    @Suppress("ReturnCount") // A path that isn't an agency's, and a dataset with no media or credit.
    private fun PathEntry.withMediaOf(trails: List<Trail>, agencyKeys: Map<Long, String>, media: Map<String, FeatureMedia>): PathEntry {
        val rules = trails.first().rules as? AgencyRules ?: return this
        val attribution = rules.attribution
        if (media.isEmpty() || attribution == null) return this
        val meters = mutableMapOf<String, Double>()
        for (trail in trails) {
            for (edge in 0 until trail.nodes.lastIndex) {
                val feature = agencyKeys[trail.edgeWays[edge]]?.substringBefore('#') ?: continue
                meters.merge(feature, SegmentGeometry.distanceMeters(trail.points[edge], trail.points[edge + 1]), Double::plus)
            }
        }
        val longest = meters.entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
        val description = longest.firstNotNullOfOrNull { media[it.key]?.description }
        val photo = longest.firstNotNullOfOrNull { media[it.key]?.photo }
        return copy(
            description = description?.let { OfficialText(it, attribution = attribution, license = rules.license) },
            photo = photo?.let { PhotoSource(it, attribution, rules.license) },
        )
    }

    /**
     * The facts whose use is open longest: open all year (no season or dates) first, then open in some seasons, then the longest window. A
     * difficulty a dataset rates per sport group is kept only when every group's facts agree on it, so a path's doesn't depend on which
     * group's facts win; a snowshoe mark from any group's facts is kept.
     */
    private fun List<WayFacts>.mostOpen(): WayFacts = minBy { facts ->
        when {
            facts.open != null -> -facts.open.days()
            // A group's winter-only season (TrailTags.facts) is no more open than a summer group's none.
            facts.seasons != null || facts.seasonal == true -> Int.MIN_VALUE + 1
            else -> Int.MIN_VALUE
        }
    }
        .copy(
            difficulty = map { it.difficulty }.distinct().singleOrNull(),
            snowshoe = true.takeIf { any { trail -> trail.snowshoe == true } },
        )

    /**
     * [paths] without each agency trail path that mostly follows one OSM trail path, and then without each agency trail path that mostly
     * follows one left of a dataset [precedence] ranks earlier (its dataset's kind in [kinds]). Mostly follows means at least
     * [PathOverlap.IMPORTED_SHARE] of its length by the AppView's test among the paths near it, or, into an OSM path whose name or one of
     * whose sections' names agrees by [names], at least [PathFolds.NAMED_SHARE] and [PathFolds.NAMED_MIN_METERS]. The path it follows keeps
     * its own name, line and id and is opened to the dropped path's sport groups too; a path dropped into one that is dropped in turn opens
     * the one that stays. An agency path dropped into an OSM path's section, by name, puts its [members] (candidate ids) in that section.
     */
    fun folded(
        paths: List<PathEntry>,
        kinds: Map<String, String> = emptyMap(),
        precedence: DatasetPrecedence = DatasetPrecedence.NONE,
        names: NameAgreement? = null,
        members: Map<String, List<String>> = emptyMap(),
    ): List<PathEntry> {
        val osm = paths.filter { it.kind == PathKind.TRAIL && it.source == SegmentSource.OSM }
        val agency = paths.filter { it.kind == PathKind.TRAIL && it.source == SegmentSource.AGENCY }
        if (agency.isEmpty()) return paths
        val lines = (osm + agency).associate { path -> path.id to path.lines.map { SegmentGeometry.decodePolyline(it).orEmpty() } }
        val boxes = lines.mapValues { (_, pieces) -> PathBox.of(pieces.flatten()) }
        // Each agency path that one OSM path covers, by that OSM path's id, and the sections the OSM paths gain from them.
        val byOsm = PathFolds.intoOsm(agency, osm, lines, boxes, names, members)
        val into = byOsm.into.toMutableMap()
        // Then each agency path left that one left from an earlier dataset covers.
        val left = agency.filter { it.id !in into }
        val ranked = left.groupBy { precedence.rankOf(kinds[it.id]) }.toSortedMap()
        var earlier = emptyList<PathEntry>()
        for (same in ranked.values) {
            if (earlier.isNotEmpty()) for (path in same) PathFolds.covering(path, earlier, lines, boxes)?.let { into[path.id] = it.into }
            earlier = earlier + same
        }
        fun root(id: String): String = into[id]?.let(::root) ?: id
        val sportsOf = agency.associate { it.id to it.sports.orEmpty() }
        val absorbed = into.keys.groupBy(::root).mapValues { (_, ids) -> ids.sorted() }
        val opened = absorbed.mapValues { (_, ids) -> ids.flatMap { sportsOf.getValue(it) } }
        val agencyById = agency.associateBy { it.id }
        val order = SegmentSportGroup.all
        val kept = paths.filter { it.id !in into }
        val stretched = stretchedInto(kept, absorbed.mapValues { (_, ids) -> ids.map(agencyById::getValue) }, lines, boxes)
        return stretched
            .map { path -> byOsm.sections[path.id]?.let { path.copy(sections = it, sectionPhotos = byOsm.sectionPhotos[path.id]) } ?: path }
            .map { path ->
                PathMemberLists.withAbsorbed(path, absorbed[path.id].orEmpty().flatMap { members[it].orEmpty() })
            }
            .map { path ->
                val more = opened[path.id] ?: return@map path
                val sports = (path.sports.orEmpty() + more).distinct()
                // An OSM path's attributes already hold the agency path's where they share tread, by precedence ([SharedTread]).
                path
                    .copy(sports = sports.sortedBy { order.indexOf(it).takeIf { i -> i >= 0 } ?: order.size })
                    .withMediaFrom(absorbed.getValue(path.id).map(agencyById::getValue).filter { sameTrail(it.name, path.name, names) })
            }
    }

    /**
     * [kept] with each path gaining the stretches of the paths [absorbed] into it that no path of [kept] follows ([PathStretches]),
     * measured against every kept path's line, roads' too, and the stretches the paths before it gained; [lines] and [boxes] hold the
     * trails' already, and the roads' are decoded when needed.
     */
    private fun stretchedInto(
        kept: List<PathEntry>,
        absorbed: Map<String, List<PathEntry>>,
        lines: Map<String, List<List<GeoPoint>>>,
        boxes: Map<String, PathBox>,
    ): List<PathEntry> {
        if (absorbed.isEmpty()) return kept
        val byId = kept.associateBy { it.id }
        val decoded = lines.toMutableMap()
        val boxed = boxes.toMutableMap()
        fun linesOf(id: String) = decoded.getOrPut(id) { byId.getValue(id).lines.map { SegmentGeometry.decodePolyline(it).orEmpty() } }
        fun boxOf(id: String) = boxed.getOrPut(id) { PathBox.of(linesOf(id).flatten()) }
        val others = kept.filter { path -> path.lines.isNotEmpty() && linesOf(path.id).any { it.isNotEmpty() } }.toMutableList()
        // One path at a time, each later one measured against the stretches earlier ones gained, so two paths never take one stretch.
        return kept.map { path ->
            val extended = PathStretches.extended(path, absorbed[path.id].orEmpty(), others, ::linesOf, ::boxOf)
            if (extended.lines != path.lines) {
                decoded[path.id] = extended.lines.map { SegmentGeometry.decodePolyline(it).orEmpty() }
                boxed[path.id] = PathBox.of(decoded.getValue(path.id).flatten())
                if (others.none { it.id == path.id }) others += extended
            }
            extended
        }
    }

    /**
     * Whether an absorbed path named [absorbed] describes the whole of the path named [kept], so its media may pass on: their names agree
     * by [names], or, without it, are equal ignoring case. A part of a trail, such as Limelight dropped into Rush Trail's section, keeps
     * its description and photo to itself.
     */
    private fun sameTrail(absorbed: String, kept: String, names: NameAgreement?): Boolean =
        names?.agree(absorbed, kept) ?: absorbed.equals(kept, ignoreCase = true)

    /** How near two trails of one family may come and still be one trail: pieces split by short unnamed connectors. */
    private const val JOIN_M = 250.0

    /** [trails] split into groups that touch or come within [JOIN_M] of each other, linked through any member. */
    private fun touching(trails: List<Trail>): List<List<Trail>> {
        val parent = IntArray(trails.size) { it }
        fun root(i: Int): Int = if (parent[i] == i) i else root(parent[i]).also { parent[i] = it }
        fun join(a: Int, b: Int) {
            parent[root(a)] = root(b)
        }
        val byNode = mutableMapOf<Long, Int>()
        trails.forEachIndexed { i, trail -> for (node in trail.nodes) byNode.putIfAbsent(node, i)?.let { join(it, i) } }
        val boxes = trails.map { PathBox.of(it.points) }
        for (i in trails.indices) {
            for (j in i + 1 until trails.size) {
                if (root(i) == root(j) || !boxes[i].near(boxes[j], JOIN_M)) continue
                if (closest(trails[i].points, trails[j].points) <= JOIN_M) join(i, j)
            }
        }
        return trails.indices.groupBy(::root).values.map { group -> group.map { trails[it] } }
    }

    /** How close [a] and [b] come, measured from points every [SegmentGeometry.REFERENCE_SPACING_M] along [a] to [b]'s line. */
    private fun closest(a: List<GeoPoint>, b: List<GeoPoint>): Double =
        SegmentGeometry.resample(a).minOf { SegmentGeometry.distanceToLineMeters(it, b) }

    private fun entry(name: String, trails: List<Trail>, agencyKeys: Map<Long, String>): PathEntry? {
        val lines = piecesOf(trails).take(PathRecord.MAX_LINES)
        if (lines.isEmpty()) return null
        val ways = trails.flatMap { it.edgeWays.toList() }
        fun end(way: Long) = agencyKeys[way] ?: "w$way"
        val order = SegmentSportGroup.all
        val first = trails.first()
        // A section that couldn't be oriented downstream is a plain paddle trail (segments/trail-candidates).
        val kind = if (trails.all { it.river }) PathKind.RIVER else PathKind.TRAIL
        return PathEntry(
            id = PathIds.of(kind, name, end(ways.min()), end(ways.max())),
            kind = kind,
            name = CandidateCutter.truncate(name),
            lines = lines,
            lengthMeters = PathPieces.lengthOf(lines),
            source = first.rules.source,
            license = first.rules.license,
            attribution = first.rules.attribution,
            sports = trails.map { it.group }.distinct().sortedBy { order.indexOf(it).takeIf { i -> i >= 0 } ?: order.size },
            sectionElements = trails.flatMap { it.sectionElements }.distinct().sorted().ifEmpty { null },
        )
    }

    /**
     * The lines of [trails], each way once: the longest trail whole, then each other's stretches of ways not drawn yet, longest pieces
     * first.
     */
    private fun piecesOf(trails: List<Trail>): List<String> {
        val drawn = mutableSetOf<Long>()
        val runs = mutableListOf<List<GeoPoint>>()
        for (trail in trails.sortedByDescending { SegmentGeometry.lengthMeters(it.points) }) {
            var start = -1
            for (edge in 0 until trail.nodes.lastIndex) {
                val fresh = trail.edgeWays[edge] !in drawn
                if (fresh && start < 0) start = edge
                if (!fresh && start >= 0) {
                    runs += trail.points.subList(start, edge + 1)
                    start = -1
                }
            }
            if (start >= 0) runs += trail.points.subList(start, trail.points.size)
            drawn += trail.ways
        }
        return runs.filter { it.size >= 2 }.sortedByDescending { SegmentGeometry.lengthMeters(it) }.flatMap(PathPieces::of)
    }
}

/**
 * These attributes of [path] made from [trails] with the hardest of the graded [rapids] along its line when it is a whitewater section
 * (segments/trail-attributes).
 */
private fun TrailAttributes?.withRapidsOf(path: PathEntry, trails: List<Trail>, rapids: List<RapidPoint>): TrailAttributes? =
    if (rapids.isEmpty() || trails.none { it.isSection }) this
    else
        path.lines.mapNotNull(SegmentGeometry::decodePolyline).fold(this) { trail, piece ->
            WhitewaterGrades.withRapids(trail, piece, rapids)
        }

/**
 * This path with the description and photo of the first of [absorbed] that has each, where it has none, still credited to that path's
 * dataset (segments/path-media). [absorbed] holds only paths of the same trail, never one standing for a section of it.
 */
private fun PathEntry.withMediaFrom(absorbed: List<PathEntry>): PathEntry =
    copy(
        description = description ?: absorbed.firstNotNullOfOrNull { it.description },
        photo = photo ?: absorbed.firstNotNullOfOrNull { it.photo },
    )

/**
 * A region's road paths (segments/path-import): runs of same-named OSM road ways joined end to end, for roads open to bikes or to people on
 * foot. No candidate is ever cut from them; they only group athletes' segments.
 */
internal object RoadPaths {
    /** The `highway` values that are roads. */
    private val ROADS =
        setOf(
            "trunk",
            "trunk_link",
            "primary",
            "primary_link",
            "secondary",
            "secondary_link",
            "tertiary",
            "tertiary_link",
            "unclassified",
            "residential",
            "service",
            "living_street",
            "road",
        )
    private val CLOSED_ACCESS = setOf("private", "no")

    /** Whether a way is a named road a path may follow: not a motorway, not closed, and open to bikes or to people on foot. */
    fun isRoad(tags: Map<String, String>): Boolean =
        tags["highway"] in ROADS &&
            !tags["name"].isNullOrBlank() &&
            tags["access"] !in CLOSED_ACCESS &&
            !(tags["bicycle"] == "no" && tags["foot"] == "no")

    fun of(data: OsmData): List<PathEntry> {
        val roads = data.ways.filter { way -> isRoad(way.tags) && way.nodes.size >= 2 && way.nodes.all { data.coords[it] != null } }
        return roads
            .groupBy { requireNotNull(it.name) }
            .flatMap { (name, named) -> chains(named).map { chain -> entry(name, chain, data) } }
            .filterNotNull()
    }

    /** A road way placed in a chain: [reversed] when the chain runs against its node order. */
    private data class Placed(val way: OsmWay, val reversed: Boolean) {
        val first: Long
            get() = if (reversed) way.nodes.last() else way.nodes.first()

        val last: Long
            get() = if (reversed) way.nodes.first() else way.nodes.last()

        val nodes: List<Long>
            get() = if (reversed) way.nodes.reversed() else way.nodes.toList()
    }

    /** [ways] of one name joined where exactly two meet at an end node, so a junction of three never picks a branch. */
    private fun chains(ways: List<OsmWay>): List<List<Placed>> {
        val atEnd = ways.flatMap { w -> listOf(w.nodes.first() to w, w.nodes.last() to w) }.groupBy({ it.first }, { it.second })
        val used = mutableSetOf<Long>()
        fun next(node: Long, current: OsmWay): OsmWay? =
            atEnd[node].orEmpty().distinct().takeIf { it.size == 2 }?.firstOrNull { it != current && it.id !in used }
        return ways
            .sortedBy { it.id }
            .mapNotNull { start ->
                if (!used.add(start.id)) return@mapNotNull null
                val chain = ArrayDeque(listOf(Placed(start, reversed = false)))
                while (true) {
                    val end = chain.last()
                    val way = next(end.last, end.way) ?: break
                    used += way.id
                    chain.addLast(Placed(way, reversed = way.nodes.last() == end.last))
                }
                while (true) {
                    val first = chain.first()
                    val way = next(first.first, first.way) ?: break
                    used += way.id
                    chain.addFirst(Placed(way, reversed = way.nodes.first() == first.first))
                }
                chain.toList()
            }
    }

    private fun entry(name: String, chain: List<Placed>, data: OsmData): PathEntry? {
        val nodes = chain.flatMapIndexed { i, placed -> if (i == 0) placed.nodes else placed.nodes.drop(1) }
        val points = nodes.mapNotNull { data.coords[it] }
        val lines = PathPieces.of(points)
        if (lines.isEmpty()) return null
        val stretches = chain.map { placed ->
            val wayPoints = placed.way.nodes.asList().mapNotNull { data.coords[it] }
            FactsAlong(TrailTags.facts(placed.way.tags, group = null), SegmentGeometry.lengthMeters(wayPoints))
        }
        return PathEntry(
            id = PathIds.of(PathKind.ROAD, name, "w${chain.first().way.id}", "w${chain.last().way.id}"),
            kind = PathKind.ROAD,
            name = CandidateCutter.truncate(name),
            lines = lines,
            lengthMeters = PathPieces.lengthOf(lines),
            source = TrailTags.source,
            license = TrailTags.license,
            trail = TrailAttributeCombiner.combine(stretches),
        )
    }
}

/** A line's bounding box, for skipping pairs of trails that can't be near. */
internal data class PathBox(val south: Double, val west: Double, val north: Double, val east: Double) {
    fun near(other: PathBox, meters: Double): Boolean {
        val lat = meters / BOX_METERS_PER_DEGREE
        val lng = lat / max(cos(Math.toRadians(south)), BOX_MIN_COS)
        return other.south <= north + lat && other.north >= south - lat && other.west <= east + lng && other.east >= west - lng
    }

    companion object {
        fun of(points: List<GeoPoint>) =
            PathBox(points.minOf { it.lat }, points.minOf { it.lng }, points.maxOf { it.lat }, points.maxOf { it.lng })
    }
}

private const val BOX_METERS_PER_DEGREE = 111_320.0
private const val BOX_MIN_COS = 0.01
