package io.github.solcott.activitytracker.segmentimporter

/**
 * Builds [OsmData] for tests, so tag rules and cutting run without a PBF: `osm { node(1, 47.0, 8.0); way(10, 1, 2, tags = path("Oak")) }`.
 * Every node gets its coordinate, as the reader gives every node of a kept way.
 */
internal class OsmBuilder {
    private val nodes = mutableMapOf<Long, Pair<Double, Double>>()
    private val ways = mutableListOf<OsmWay>()
    private val relations = mutableListOf<OsmRelation>()
    private val tagged = mutableListOf<OsmNode>()
    private val water = mutableListOf<OsmWay>()

    /** A node; one with [tags] is also a tagged node, as the dive-site read keeps. */
    fun node(id: Long, lat: Double, lng: Double, tags: Map<String, String> = emptyMap()) {
        nodes[id] = lat to lng
        if (tags.isNotEmpty()) tagged += OsmNode(id, tags, lat, lng)
    }

    fun way(id: Long, vararg nodes: Long, tags: Map<String, String>, editedAt: Long? = null) {
        ways += OsmWay(id, tags, nodes, editedAt = editedAt)
    }

    /** A way read only for whitewater sections ([OsmData.water]): a waterway a section shares nodes with, or a rapid way. */
    fun water(id: Long, vararg nodes: Long, tags: Map<String, String>) {
        water += OsmWay(id, tags, nodes)
    }

    fun relation(id: Long, vararg ways: Long, tags: Map<String, String>) {
        relations += OsmRelation(id, tags, ways.map { OsmMember(OsmMember.Type.WAY, it, "") })
    }

    /** A relation with members of any type, such as a climbing area holding crag nodes and relations. */
    fun relationOf(id: Long, members: List<OsmMember>, tags: Map<String, String>) {
        relations += OsmRelation(id, tags, members)
    }

    /**
     * The data, with venues as the reader keeps them: each closed way [TrackTags.isVenue] accepts and each venue multipolygon's outer ways
     * (relations kept only as venues are left out of the relations, as the reader leaves them).
     */
    fun build(): OsmData {
        val coords = NodeCoords(nodes.keys.sorted().toLongArray())
        nodes.forEach { (id, at) -> coords.set(id, at.first, at.second) }
        val byId = ways.associateBy { it.id }
        val (venueRelations, routes) = relations.partition { TrackTags.isVenueRelation(it.tags) }
        val venues =
            ways
                .filter { TrackTags.isVenue(it.tags) && it.nodes.first() == it.nodes.last() }
                .map { OsmVenue(it.name!!, listOf(it.nodes)) } +
                venueRelations.map { r ->
                    OsmVenue(r.name!!, r.members.filter { it.role != "inner" }.mapNotNull { byId[it.ref]?.nodes })
                }
        return OsmData(ways.toList(), routes, coords, nodes = tagged.toList(), venues = venues, water = water.toList())
    }
}

internal fun osm(block: OsmBuilder.() -> Unit): OsmData = OsmBuilder().apply(block).build()

/** Tags for a named `highway=path`, plus [more]. */
internal fun path(name: String?, vararg more: Pair<String, String>): Map<String, String> = highway("path", name, *more)

internal fun highway(kind: String, name: String?, vararg more: Pair<String, String>): Map<String, String> = buildMap {
    put("highway", kind)
    name?.let { put("name", it) }
    putAll(more)
}

/** About [meters] north of [lat], for laying out test trails. */
internal fun north(lat: Double, meters: Double): Double = lat + meters / METERS_PER_DEGREE

private const val METERS_PER_DEGREE = 111_195.0
