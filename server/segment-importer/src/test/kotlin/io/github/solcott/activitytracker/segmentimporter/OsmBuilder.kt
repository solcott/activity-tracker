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

    /** A node; one with [tags] is also a tagged node, as the dive-site read keeps. */
    fun node(id: Long, lat: Double, lng: Double, tags: Map<String, String> = emptyMap()) {
        nodes[id] = lat to lng
        if (tags.isNotEmpty()) tagged += OsmNode(id, tags, lat, lng)
    }

    fun way(id: Long, vararg nodes: Long, tags: Map<String, String>, editedAt: Long? = null) {
        ways += OsmWay(id, tags, nodes, editedAt = editedAt)
    }

    fun relation(id: Long, vararg ways: Long, tags: Map<String, String>) {
        relations += OsmRelation(id, tags, ways.map { OsmMember(OsmMember.Type.WAY, it, "") })
    }

    /** A relation with members of any type, such as a climbing area holding crag nodes and relations. */
    fun relationOf(id: Long, members: List<OsmMember>, tags: Map<String, String>) {
        relations += OsmRelation(id, tags, members)
    }

    fun build(): OsmData {
        val coords = NodeCoords(nodes.keys.sorted().toLongArray())
        nodes.forEach { (id, at) -> coords.set(id, at.first, at.second) }
        return OsmData(ways.toList(), relations.toList(), coords, nodes = tagged.toList())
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
