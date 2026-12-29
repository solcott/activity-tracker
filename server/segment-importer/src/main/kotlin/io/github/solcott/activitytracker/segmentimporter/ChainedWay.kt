package io.github.solcott.activitytracker.segmentimporter

/** A way in a chain: [reversed] when the chain runs against its node order. */
internal data class ChainedWay(val way: OsmWay, val reversed: Boolean) {
    val first: Long
        get() = if (reversed) way.nodes.last() else way.nodes.first()

    val last: Long
        get() = if (reversed) way.nodes.first() else way.nodes.last()

    val nodes: List<Long>
        get() = if (reversed) way.nodes.reversed() else way.nodes.toList()
}

/**
 * [ways] (of one name) joined where exactly two meet at an end node, so a junction of three never picks a branch. Each chain starts from
 * its lowest way id, which runs forward, and chains come in that order: path ids are built from a chain's ends, so this must not vary.
 */
internal fun joinedChains(ways: List<OsmWay>): List<List<ChainedWay>> {
    val atEnd = ways.flatMap { w -> listOf(w.nodes.first() to w, w.nodes.last() to w) }.groupBy({ it.first }, { it.second })
    val used = mutableSetOf<Long>()
    fun next(node: Long, current: OsmWay): OsmWay? =
        atEnd[node].orEmpty().distinct().takeIf { it.size == 2 }?.firstOrNull { it != current && it.id !in used }
    return ways
        .sortedBy { it.id }
        .mapNotNull { start ->
            if (!used.add(start.id)) return@mapNotNull null
            val chain = ArrayDeque(listOf(ChainedWay(start, reversed = false)))
            while (true) {
                val end = chain.last()
                val way = next(end.last, end.way) ?: break
                used += way.id
                chain.addLast(ChainedWay(way, reversed = way.nodes.last() == end.last))
            }
            while (true) {
                val first = chain.first()
                val way = next(first.first, first.way) ?: break
                used += way.id
                chain.addFirst(ChainedWay(way, reversed = way.nodes.first() == first.first))
            }
            chain.toList()
        }
}
