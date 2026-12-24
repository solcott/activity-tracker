package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.RankedRows
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.app.SearchPathNames
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.ktor.server.testing.testApplication
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.update

/**
 * A path name search of under three characters, which reads names with a word starting with it before the rest (segments/segment-paths).
 */
class ShortPathNameSearchTest : SegmentTestBase() {
    private fun e7(value: Double) = "${(value * 1e7).roundToInt()}"

    private fun activate(vararg rkeys: String) = runBlocking {
        db.tx { Segments.update({ Segments.uri inList rkeys.map { segmentUri(it) } }) { it[Segments.status] = SegmentStatus.ACTIVE } }
    }

    @Test
    fun aShortNameFindsWordStartsBeforeMidWordMatches() = testApplication {
        application { appView(config, db, verifier) }
        // Five runs of their own, on no path, each 10 km east of the one before; only the last is a proposal of Bob's.
        fun run(rkey: String, east: Double, name: String, did: String = alice) =
            segment(rkey, path = listOf(east to 0.0, east to 500.0), name = name, did = did)
        run("3ka", 0.0, "Panda climb")
        run("3kb", 10000.0, "Cascada")
        run("3kc", 20000.0, "Big Dam")
        run("3kd", 30000.0, "Dale Way")
        run("3ke", 40000.0, "Old Dam", did = bob)
        activate("3ka", "3kb", "3kc", "3kd")
        suspend fun names(q: String, viewer: String = carol, extra: Map<String, String> = emptyMap()) =
            client.xrpcOk(SearchPathNames.method, mapOf("q" to q) + extra, viewer = viewer)
        fun SearchPathNames.Output.uris() = results.map { it.group!!.single().uri.value }
        val dale = segmentUri("3kd")
        val big = segmentUri("3kc")
        val cascada = segmentUri("3kb")
        val panda = segmentUri("3ka")
        assertEquals(listOf(dale, big, cascada, panda), names("da").uris(), "a start, a word's start, then anywhere by name")
        assertEquals(listOf(dale, big, segmentUri("3ke", bob), cascada, panda), names("DA", viewer = bob).uris(), "Bob's own")
        val atPanda = at(0.0, 0.0).let { mapOf("nearLat" to e7(it.lat), "nearLng" to e7(it.lng)) }
        assertEquals(listOf(dale, big, panda, cascada), names("da", extra = atPanda).uris(), "nearest first only within a match")
        // Pages of three cross from the word starts to the mid-word matches, each result once.
        val first = names("da", extra = mapOf("limit" to "3"))
        assertEquals(listOf(dale, big, cascada), first.uris())
        assertEquals(listOf(panda), names("da", extra = mapOf("limit" to "3", "cursor" to first.cursor!!)).uris())
        assertEquals(listOf(panda), names("nd").uris(), "a query that starts no word")
        assertEquals(listOf(big, cascada, dale, panda), names("a").uris(), "one letter that starts no word: by name")
        assertEquals(emptyList(), names("d%").results, "a wildcard is only its own character")
        assertEquals(emptyList(), names("_a").results)
    }

    @Test
    fun laterTiersOfAShortNameAreReadOnlyOnceTheFirstRunsOut() {
        // Told apart by identity: comparing Exposed conditions needs a transaction, which this has none of.
        val tiers: List<Op<Boolean>> = listOf(Op.TRUE, Op.FALSE)
        val matches = listOf((0 until 5).toList(), (5 until 12).toList())
        val asked = mutableListOf<Triple<Int, Int, Long>>()
        fun rows() =
            RankedRows(tiers) { where, size, skip ->
                val tier = tiers.indexOfFirst { it === where }
                asked += Triple(tier, size, skip)
                matches[tier].drop(skip.toInt()).take(size)
            }
        val within = rows()
        assertEquals((0 until 5).toList(), within.read(5, 0))
        assertEquals(listOf(Triple(0, 5, 0L)), asked, "the first tier filled it")
        asked.clear()
        assertEquals((5 until 12).toList(), within.read(10, 5))
        assertEquals(listOf(Triple(0, 10, 5L), Triple(1, 10, 0L)), asked, "the next tier once the first gives nothing more")
        val across = rows()
        assertEquals((0 until 3).toList(), across.read(3, 0))
        assertEquals((3 until 9).toList(), across.read(6, 3), "the rest of the first tier, then the next's start")
        assertEquals((9 until 12).toList(), across.read(12, 9), "and on from there")
        assertEquals(emptyList(), across.read(12, 12))
    }
}
