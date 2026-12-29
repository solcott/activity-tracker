package io.github.solcott.activitytracker.segmentimporter

import kotlin.test.Test
import kotlin.test.assertEquals

/** The chain joining paths and trails share, whose order and directions their ids are built from. */
class WayChainsTest {
    private val tags = mapOf("name" to "Oak")

    private fun way(id: Long, vararg nodes: Long) = OsmWay(id, tags, nodes)

    private fun joined(vararg ways: OsmWay): List<List<Pair<Long, Boolean>>> =
        joinedChains(ways.toList()).map { chain -> chain.map { it.way.id to it.reversed } }

    @Test
    fun aChainGrowsBothWaysFromItsLowestWayReversingAsNeeded() {
        // Way 10 sits in the middle: 30 runs into its end against it, and 20 ends where 10 starts.
        val chains = joined(way(30, 4, 3), way(20, 1, 2), way(10, 2, 3))

        assertEquals(listOf(listOf(20L to false, 10L to false, 30L to true)), chains)
    }

    @Test
    fun aWayDrawnAwayFromTheChainsStartIsReversed() {
        assertEquals(listOf(listOf(20L to true, 10L to false)), joined(way(10, 2, 3), way(20, 2, 1)))
    }

    @Test
    fun aJunctionOfThreeJoinsNothing() {
        val chains = joined(way(3, 2, 5), way(1, 1, 2), way(2, 2, 3))

        assertEquals(listOf(listOf(1L to false), listOf(2L to false), listOf(3L to false)), chains)
    }

    @Test
    fun aLoopIsOneChainOfEachWayOnce() {
        assertEquals(listOf(listOf(1L to false, 2L to false)), joined(way(1, 1, 2), way(2, 2, 1)))
    }

    @Test
    fun aChainsNodesFollowItsDirection() {
        val chain = joinedChains(listOf(way(1, 1, 2), way(2, 3, 2))).single()

        assertEquals(listOf(listOf(1L, 2L), listOf(2L, 3L)), chain.map { it.nodes })
        assertEquals(listOf(1L to 2L, 2L to 3L), chain.map { it.first to it.last })
    }
}
