package io.github.solcott.activitytracker.segmentimporter

import crosby.binary.BinaryParser
import crosby.binary.Osmformat
import crosby.binary.file.BlockInputStream
import java.io.File
import kotlin.time.Instant

/**
 * Reads an `.osm.pbf` extract into [OsmData], keeping only what trails need. PBF stores nodes, then ways, then relations, so it reads the
 * file three times: relations first (named route relations and their member ways), then ways (trail ways, members, and named highways for
 * junctions), then the coordinates of the kept ways' nodes. Ids are held in sorted [LongArray]s.
 */
internal object OsmReader {
    fun read(pbf: File): OsmData {
        val relations = RelationPass { TrailTags.relationGroups(it).isNotEmpty() || TrackTags.isVenueRelation(it) }.also { pbf.process(it) }
        val (venueRelations, routes) = relations.kept.partition { TrackTags.isVenueRelation(it.tags) }
        val members = LongSetBuilder().apply { routes.forEach { r -> r.members.forEach { if (it.type == WAY) add(it.ref) } } }.build()
        val venueMembers = LongSetBuilder().apply { venueRelations.forEach { r -> outerWays(r).forEach(::add) } }.build()
        val ways = WayPass(members, venueMembers).also { pbf.process(it) }
        val coords = NodeCoords(ways.nodes.build())
        pbf.process(NodePass(coords))
        val venues =
            ways.venues +
                venueRelations.mapNotNull { r ->
                    val parts = outerWays(r).mapNotNull { ways.venueParts[it] }
                    r.name?.takeIf { parts.isNotEmpty() }?.let { OsmVenue(it, parts) }
                }
        return OsmData(ways.kept, routes, coords, relations.timestamp, venues = venues)
    }

    /** A venue multipolygon's outline ways: every way member but its inner rings. */
    private fun outerWays(relation: OsmRelation): List<Long> =
        relation.members.filter { it.type == WAY && it.role != "inner" }.map { it.ref }

    /**
     * Reads [pbf] for the site passes ([diveSites], [peaks]): relations [DiveSiteTags] accepts, then those ways and the relations' member
     * ways, then the tagged nodes either accepts and the coordinates of the kept ways' nodes and the relations' member nodes, then, when
     * any named saddle was kept, the `highway` ways for which of them they cross. It keeps nothing of the trail network.
     */
    fun readDiveSites(pbf: File): OsmData {
        val relations = RelationPass(::keepsRelation).also { pbf.process(it) }
        val members = relations.kept.flatMap { it.members }
        val memberWays = LongSetBuilder().apply { members.forEach { if (it.type == WAY) add(it.ref) } }.build()
        val ways = SiteWayPass(memberWays).also { pbf.process(it) }
        members.forEach { if (it.type == OsmMember.Type.NODE) ways.nodes.add(it.ref) }
        val nodes = SiteNodePass(NodeCoords(ways.nodes.build())).also { pbf.process(it) }
        val onHighway = saddlesOnHighways(pbf, nodes.kept)
        return OsmData(ways.kept, relations.kept, nodes.coords, relations.timestamp, nodes = nodes.kept, onHighway = onHighway)
    }

    /**
     * Reads [pbf] for the amenity pass ([amenities]): relations [AmenityTags] accepts, then those ways and the relations' member ways, then
     * the nodes it accepts and the coordinates of the kept ways' nodes and the relations' member nodes. It keeps nothing else.
     */
    fun readAmenities(pbf: File): OsmData {
        val relations = RelationPass(AmenityTags::isAmenity).also { pbf.process(it) }
        val members = relations.kept.flatMap { it.members }
        val memberWays = LongSetBuilder().apply { members.forEach { if (it.type == WAY) add(it.ref) } }.build()
        val ways = SiteWayPass(memberWays, AmenityTags::isAmenity).also { pbf.process(it) }
        members.forEach { if (it.type == OsmMember.Type.NODE) ways.nodes.add(it.ref) }
        val nodes = SiteNodePass(NodeCoords(ways.nodes.build()), AmenityTags::isAmenity).also { pbf.process(it) }
        return OsmData(ways.kept, relations.kept, nodes.coords, relations.timestamp, nodes = nodes.kept)
    }

    /** Which of [kept]'s named saddles lie on a `highway` way, read in a pass of its own only when there are any. */
    private fun saddlesOnHighways(pbf: File, kept: List<OsmNode>): Set<Long> {
        val saddles = LongSetBuilder().apply { kept.forEach { if (PeakTags.needsHighway(it.tags)) add(it.id) } }.build()
        return if (saddles.isEmpty()) emptySet() else HighwayNodePass(saddles).also { pbf.process(it) }.found
    }

    /** A relation that may be a dive site, a crag, a water spot or the water a spot lies in. */
    private fun keepsRelation(tags: Map<String, String>): Boolean =
        DiveSiteTags.isDiveSite(tags) || ClimbingTags.mayBeClimbing(tags) || WaterSpotTags.mayBeWater(tags)

    /** A node that may be a dive site, a summit or pass, a crag or a water spot. */
    private fun keepsNode(tags: Map<String, String>): Boolean = keepsRelation(tags) || PeakTags.mayBePeak(tags)

    private val WAY = OsmMember.Type.WAY

    private fun File.process(parser: BinaryParser) = inputStream().buffered().use { BlockInputStream(it, parser).process() }

    /** The base of each pass: tags from the block's string table, and nothing done for the elements it doesn't read. */
    private open class Pass : BinaryParser() {
        override fun parseRelations(rels: List<Osmformat.Relation>) = Unit

        override fun parseDense(nodes: Osmformat.DenseNodes) = Unit

        override fun parseNodes(nodes: List<Osmformat.Node>) = Unit

        override fun parseWays(ways: List<Osmformat.Way>) = Unit

        override fun parse(header: Osmformat.HeaderBlock) = Unit

        override fun complete() = Unit

        protected fun tags(keys: List<Int>, values: List<Int>): Map<String, String> =
            keys.indices.associate { getStringById(keys[it]) to getStringById(values[it]) }

        protected fun members(rel: Osmformat.Relation): List<OsmMember> {
            var ref = 0L
            return rel.memidsList.indices.map { i ->
                ref += rel.getMemids(i)
                val type =
                    when (rel.getTypes(i)) {
                        Osmformat.Relation.MemberType.NODE -> OsmMember.Type.NODE
                        Osmformat.Relation.MemberType.WAY -> OsmMember.Type.WAY
                        else -> OsmMember.Type.RELATION
                    }
                OsmMember(type, ref, getStringById(rel.getRolesSid(i)))
            }
        }

        /**
         * Each of [nodes]' id and position, delta-decoded, with its tags when [tagged] (otherwise, and for an untagged node, none): a pass
         * that only needs positions skips the string lookups.
         */
        protected fun forEachDense(
            nodes: Osmformat.DenseNodes,
            tagged: Boolean,
            visit: (Long, Double, Double, Map<String, String>) -> Unit,
        ) {
            var id = 0L
            var lat = 0L
            var lng = 0L
            var kv = 0
            for (i in 0 until nodes.idCount) {
                id += nodes.getId(i)
                lat += nodes.getLat(i)
                lng += nodes.getLon(i)
                // Each node's tags are key and value string ids, ended by a 0; a block of untagged nodes has no list at all.
                val tags =
                    if (!tagged) {
                        emptyMap()
                    } else {
                        buildMap {
                            while (kv < nodes.keysValsCount && nodes.getKeysVals(kv) != 0) {
                                put(getStringById(nodes.getKeysVals(kv)), getStringById(nodes.getKeysVals(kv + 1)))
                                kv += 2
                            }
                            kv++
                        }
                    }
                visit(id, parseLat(lat), parseLon(lng), tags)
            }
        }

        protected fun refs(way: Osmformat.Way): LongArray {
            var ref = 0L
            return LongArray(way.refsCount) { i -> (ref + way.getRefs(i)).also { ref = it } }
        }
    }

    /** Keeps the relations [keep] accepts, with their members, and the extract's replication time. */
    private class RelationPass(private val keep: (Map<String, String>) -> Boolean) : Pass() {
        val kept = mutableListOf<OsmRelation>()
        var timestamp: Instant? = null

        override fun parse(header: Osmformat.HeaderBlock) {
            if (header.hasOsmosisReplicationTimestamp()) timestamp = Instant.fromEpochSeconds(header.osmosisReplicationTimestamp)
        }

        override fun parseRelations(rels: List<Osmformat.Relation>) {
            for (rel in rels) {
                val tags = tags(rel.keysList, rel.valsList)
                if (keep(tags)) kept += OsmRelation(rel.id, tags, members(rel))
            }
        }
    }

    /**
     * Keeps trail ways, relation [members], ski lifts, lap tracks, named highways and roads open to snowmobiles, and collects every kept
     * way's nodes for coordinates: a trail may follow a named road or another trail for a short shared stretch, and a snowmobile trail a
     * road open to snowmobiles for miles (segments/trail-candidates), and named roads are road paths. Closed venue ways become [venues] and
     * venue multipolygons' [venueMembers] [venueParts], their nodes collected too, for the names of unnamed tracks inside them.
     */
    private class WayPass(private val members: LongArray, private val venueMembers: LongArray) : Pass() {
        val kept = mutableListOf<OsmWay>()
        val nodes = LongSetBuilder()
        val venues = mutableListOf<OsmVenue>()
        val venueParts = HashMap<Long, LongArray>()

        override fun parseWays(ways: List<Osmformat.Way>) = ways.forEach(::visit)

        private fun visit(way: Osmformat.Way) {
            val tags = TrailTags.normalized(tags(way.keysList, way.valsList))
            val keep = isTrailWay(way.id, tags) || TrailTags.marksJunctions(tags)
            val venueMember = venueMembers.binarySearch(way.id) >= 0
            if (!keep && !venueMember && !TrackTags.isVenue(tags)) return
            val refs = refs(way)
            val venue = keepVenue(way.id, tags, refs, venueMember)
            if (keep) {
                // Its last edit, for the run's freshness report (segments/trail-data-quality); Geofabrik's public extracts keep it.
                val edited = if (way.hasInfo() && way.info.hasTimestamp()) getDate(way.info).time else null
                kept += OsmWay(way.id, tags, refs, editedAt = edited)
            }
            if (keep || venue) nodes.addAll(refs)
        }

        /** Keeps a closed venue way as a venue and a venue multipolygon's member as a part: whether it kept either. */
        private fun keepVenue(id: Long, tags: Map<String, String>, refs: LongArray, member: Boolean): Boolean {
            val closed = TrackTags.isVenue(tags) && refs.size > 1 && refs.first() == refs.last()
            if (member) venueParts[id] = refs
            if (closed) venues += OsmVenue(checkNotNull(tags["name"]).trim(), listOf(refs))
            return member || closed
        }

        private fun isTrailWay(id: Long, tags: Map<String, String>): Boolean =
            TrailTags.wayGroups(tags).isNotEmpty() ||
                members.binarySearch(id) >= 0 ||
                TrailTags.isLift(tags) ||
                TrailTags.isTrack(tags) ||
                TrailTags.isSnowmobileRoad(tags)
    }

    private class NodePass(private val coords: NodeCoords) : Pass() {
        override fun parseNodes(nodes: List<Osmformat.Node>) {
            for (node in nodes) if (node.id in coords) coords.set(node.id, parseLat(node.lat), parseLon(node.lon))
        }

        override fun parseDense(nodes: Osmformat.DenseNodes) =
            forEachDense(nodes, tagged = false) { id, lat, lng, _ -> if (id in coords) coords.set(id, lat, lng) }
    }

    /** Keeps the ways [keep] accepts (dive sites, crags and water spots by default) and relations' [members], collecting their nodes. */
    private class SiteWayPass(private val members: LongArray, private val keep: (Map<String, String>) -> Boolean = ::keepsRelation) :
        Pass() {
        val kept = mutableListOf<OsmWay>()
        val nodes = LongSetBuilder()

        override fun parseWays(ways: List<Osmformat.Way>) {
            for (way in ways) {
                val tags = tags(way.keysList, way.valsList)
                if (!keep(tags) && members.binarySearch(way.id) < 0) continue
                val refs = refs(way)
                kept += OsmWay(way.id, tags, refs)
                nodes.addAll(refs)
            }
        }
    }

    /** Keeps the nodes [keep] accepts (dive sites, peaks, crags and water spots by default) with their positions; fills in [coords]. */
    private class SiteNodePass(val coords: NodeCoords, private val keep: (Map<String, String>) -> Boolean = ::keepsNode) : Pass() {
        val kept = mutableListOf<OsmNode>()

        override fun parseNodes(nodes: List<Osmformat.Node>) {
            for (node in nodes) visit(node.id, parseLat(node.lat), parseLon(node.lon), tags(node.keysList, node.valsList))
        }

        override fun parseDense(nodes: Osmformat.DenseNodes) = forEachDense(nodes, tagged = true, ::visit)

        private fun visit(id: Long, lat: Double, lng: Double, tags: Map<String, String>) {
            if (id in coords) coords.set(id, lat, lng)
            if (tags.isNotEmpty() && keep(tags)) kept += OsmNode(id, tags, lat, lng)
        }
    }

    /** Finds which of the [saddles] lie on a `highway` way, which makes a named saddle a pass ([PeakTags]). */
    private class HighwayNodePass(private val saddles: LongArray) : Pass() {
        val found = mutableSetOf<Long>()

        override fun parseWays(ways: List<Osmformat.Way>) {
            for (way in ways) {
                if (way.keysList.none { getStringById(it) == "highway" }) continue
                for (ref in refs(way)) if (saddles.binarySearch(ref) >= 0) found += ref
            }
        }
    }
}
