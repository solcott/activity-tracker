package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.SearchSegmentNames
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.math.roundToInt
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.statements.UpdateStatement
import org.jetbrains.exposed.v1.jdbc.update

/** `feed.searchSegmentNames` (segments/segment-records): segments found by their current name, ranked, then nearest first. */
class SegmentNameSearchTest : SegmentTestBase() {
    private val labeler = "did:plc:labeler"

    @AfterTest fun forgetLabelers() = run { LabelSources.trusted = emptyList() }

    /** A 1 km segment running north, [east] metres east of the origin, so segments this far apart never duplicate one another. */
    private fun named(rkey: String, name: String, east: Double, sport: String = "run", did: String = alice) {
        segment(rkey, path = listOf(east to 0.0, east to 1000.0), sport = sport, did = did, name = name)
    }

    private fun update(uri: String, change: Segments.(UpdateStatement) -> Unit) = runBlocking {
        db.tx { Segments.update({ Segments.uri eq uri }, body = change) }
    }

    private fun activate(vararg rkeys: String) = rkeys.forEach { rkey ->
        update(segmentUri(rkey)) { it[Segments.status] = SegmentStatus.ACTIVE }
    }

    private fun e7(value: Double) = "${(value * 1e7).roundToInt()}"

    private fun near(east: Double): Map<String, String> = at(east, 500.0).let { mapOf("nearLat" to e7(it.lat), "nearLng" to e7(it.lng)) }

    private fun box(fromEast: Double, toEast: Double): Map<String, String> {
        val sw = at(fromEast, 400.0)
        val ne = at(toEast, 600.0)
        return mapOf("minLat" to e7(sw.lat), "minLng" to e7(sw.lng), "maxLat" to e7(ne.lat), "maxLng" to e7(ne.lng))
    }

    private fun label(uri: String, value: String) = applyTestLabel(db, labeler, uri, value)

    @Test
    fun namesRankByMatchThenPage() = testApplication {
        application { appView(config, db, verifier) }
        named("3ka", "Hogback Climb", 0.0)
        named("3kb", "Big Hog Loop", 300.0)
        named("3kc", "Shoghill", 600.0)
        named("3kd", "Hog", 900.0)
        named("3ke", "Ridge", 1200.0)
        activate("3ka", "3kb", "3kc", "3kd", "3ke")
        suspend fun found(query: Map<String, String>) = client.xrpcOk(SearchSegmentNames.method, query)

        val all = found(mapOf("q" to "HOG"))
        assertEquals(
            listOf("3kd", "3ka", "3kb", "3kc").map { segmentUri(it) },
            all.segments.map { it.uri.value },
            "whole, prefix, word, anywhere",
        )
        assertNull(all.cursor)

        val first = found(mapOf("q" to "hog", "limit" to "2"))
        assertEquals(listOf(segmentUri("3kd"), segmentUri("3ka")), first.segments.map { it.uri.value })
        val second = found(mapOf("q" to "hog", "limit" to "2", "cursor" to first.cursor!!))
        assertEquals(listOf(segmentUri("3kb"), segmentUri("3kc")), second.segments.map { it.uri.value })

        val blank = found(mapOf("q" to "   "))
        assertEquals(emptyList(), blank.segments)
        assertNull(blank.cursor)
        assertEquals(emptyList(), found(mapOf("q" to "50%")).segments, "a % is matched literally")
    }

    @Test
    fun aShortNameRanksWordStartsBeforeMidWordMatches() = testApplication {
        application { appView(config, db, verifier) }
        named("3ka", "Panda climb", 0.0)
        named("3kb", "Cascada", 10000.0)
        named("3kc", "Big Dam", 20000.0)
        named("3kd", "Dale Way", 30000.0)
        activate("3ka", "3kb", "3kc", "3kd")
        suspend fun found(q: String, extra: Map<String, String> = emptyMap()) =
            client.xrpcOk(SearchSegmentNames.method, mapOf("q" to q) + extra)
        fun SearchSegmentNames.Output.uris() = segments.map { it.uri.value }
        val dale = segmentUri("3kd")
        val big = segmentUri("3kc")
        val cascada = segmentUri("3kb")
        val panda = segmentUri("3ka")

        assertEquals(listOf(dale, big, cascada, panda), found("DA").uris(), "a start, a word's start, then anywhere by name")
        assertEquals(listOf(dale, big, panda, cascada), found("da", near(0.0)).uris(), "nearest first only within a match")
        val first = found("da", mapOf("limit" to "3"))
        assertEquals(listOf(dale, big, cascada), first.uris())
        assertEquals(listOf(panda), found("da", mapOf("limit" to "3", "cursor" to first.cursor!!)).uris())
        assertEquals(listOf(big, cascada, dale, panda), found("a").uris(), "one letter that starts no word: by name")
        assertEquals(emptyList(), found("d%").segments, "a wildcard is only its own character")
        assertEquals(emptyList(), found("_a").segments)
    }

    @Test
    fun aShortNameOrdersASegmentGroupByEveryMatchingMember() = testApplication {
        application { appView(config, db, verifier) }
        // One trail as a ride and a run: one name starts a word with the query, the other only holds it, and sorts first.
        named("3ka", "Big Dam", 0.0, sport = "ride")
        named("3kb", "Adamant", 0.0, sport = "run")
        named("3kc", "Aqua Dam", 600.0)
        activate("3ka", "3kb", "3kc")

        val found = client.xrpcOk(SearchSegmentNames.method, mapOf("q" to "da")).segments.map { it.uri.value }

        // Ranked by its word start, then ordered within that rank by the first of all its matching names.
        assertEquals(listOf(segmentUri("3ka"), segmentUri("3kb"), segmentUri("3kc")), found)
    }

    @Test
    fun theCurrentNameIsSearchedNotTheOriginal() = testApplication {
        application { appView(config, db, verifier) }
        named("3ka", "Trail 214", 0.0)
        activate("3ka")
        update(segmentUri("3ka")) { it[Segments.currentName] = "Wiggly Woods" }

        val found = client.xrpcOk(SearchSegmentNames.method, mapOf("q" to "wiggly")).segments
        assertEquals(listOf(segmentUri("3ka")), found.map { it.uri.value })
        assertEquals("Wiggly Woods", found.single().name)
        assertEquals(emptyList(), client.xrpcOk(SearchSegmentNames.method, mapOf("q" to "214")).segments)
    }

    @Test
    fun nearestComesFirstWithinARank() = testApplication {
        application { appView(config, db, verifier) }
        named("3ka", "Summit Trail", 0.0)
        named("3kb", "Summit Trail", 5000.0)
        activate("3ka", "3kb")
        suspend fun order(extra: Map<String, String>) =
            client.xrpcOk(SearchSegmentNames.method, mapOf("q" to "summit") + extra).segments.map { it.uri.value }

        assertEquals(listOf(segmentUri("3kb"), segmentUri("3ka")), order(near(5000.0)))
        assertEquals(listOf(segmentUri("3ka"), segmentUri("3kb")), order(near(0.0)))
        assertEquals(listOf(segmentUri("3ka"), segmentUri("3kb")), order(emptyMap()), "by name, then URI, without a centre")
        assertEquals("InvalidRequest", client.xrpcError(SearchSegmentNames.method, mapOf("q" to "summit", "nearLat" to "443000000")))
    }

    @Test
    fun aBoxAndASportGroupNarrowTheSearch() = testApplication {
        application { appView(config, db, verifier) }
        named("3ka", "Summit Trail", 0.0)
        named("3kb", "Summit Trail", 5000.0)
        named("3kc", "Summit Ride", 300.0, sport = "ride")
        activate("3ka", "3kb", "3kc")
        suspend fun found(extra: Map<String, String>) =
            client.xrpcOk(SearchSegmentNames.method, mapOf("q" to "summit") + extra).segments.map { it.uri.value }

        assertEquals(listOf(segmentUri("3ka")), found(box(-100.0, 100.0)), "only the line crossing the box")
        assertEquals(listOf(segmentUri("3kc")), found(mapOf("sport" to "ride")))
        assertEquals(listOf(segmentUri("3ka"), segmentUri("3kb")), found(mapOf("sport" to "run")))

        val wide = mapOf("q" to "summit", "minLat" to "460000000", "minLng" to "70000000", "maxLat" to "480000000", "maxLng" to "100000000")
        assertEquals("InvalidRequest", client.xrpcError(SearchSegmentNames.method, wide))
        val partial = mapOf("q" to "summit") + box(-100.0, 100.0) - "maxLng"
        assertEquals("InvalidRequest", client.xrpcError(SearchSegmentNames.method, partial))
    }

    @Test
    fun severalSportGroupsNarrowTheSearchTogether() = testApplication {
        application { appView(config, db, verifier) }
        named("3ka", "Summit Loop", 0.0, sport = "alpine")
        named("3kb", "Summit Loop", 300.0, sport = "nordic")
        named("3kc", "Summit Loop", 600.0, sport = "ski")
        named("3kd", "Summit Loop", 900.0, sport = "run")
        activate("3ka", "3kb", "3kc", "3kd")
        suspend fun found(query: String): List<String> {
            val response = client.get("/xrpc/${SearchSegmentNames.method.nsid}?q=summit&$query")
            assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
            return AtJson.decodeFromString(SearchSegmentNames.method.output, response.bodyAsText()).segments.map { it.uri.rkey!! }.sorted()
        }

        assertEquals(listOf("3ka", "3kb", "3kc"), found("sports=alpine&sports=ski&sports=nordic"))
        assertEquals(listOf("3kb"), found("sports=nordic"))
        assertEquals(listOf("3kb", "3kd"), found("sport=alpine&sports=nordic&sports=run"), "sports wins over sport")
    }

    @Test
    fun liftsAreNeverFound() = testApplication {
        application { appView(config, db, verifier) }
        named("3ka", "Summit", 0.0, sport = "alpine")
        named("3kb", "Summit", 300.0, sport = "alpine")
        activate("3ka", "3kb")
        update(segmentUri("3kb")) { it[Segments.kind] = SegmentKind.LIFT }

        val found = client.xrpcOk(SearchSegmentNames.method, mapOf("q" to "summit")).segments
        assertEquals(listOf(segmentUri("3ka")), found.map { it.uri.value })
    }

    @Test
    fun nameSearchListsWhatAreaSearchWould() = testApplication {
        application { appView(config, db, verifier) }
        segment("3ks", name = "Proposed Climb")
        matching(true, did = bob)
        activity("3kr", did = bob)
        track("3kr", did = bob)
        match()
        named("3kz", "Archived Climb", 600.0, did = carol)
        update(segmentUri("3kz", carol)) { it[Segments.status] = SegmentStatus.ARCHIVED }
        named("3kh", "Hidden Climb", 900.0, did = carol)
        update(segmentUri("3kh", carol)) { it[Segments.status] = SegmentStatus.ACTIVE }
        suspend fun listed(viewer: String?) =
            client.xrpcOk(SearchSegmentNames.method, mapOf("q" to "climb"), viewer).segments.map { it.uri.value }
        // The app sets its trusted labelers when it starts, on the first request, so the label goes in after one.
        assertEquals(listOf(segmentUri("3kh", carol)), listed(null))
        label(segmentUri("3kh", carol), "!hide")

        assertEquals(listOf(segmentUri("3ks")), listed(alice), "the creator sees her proposed segment")
        assertEquals(listOf(segmentUri("3ks")), listed(bob), "a rider sees it")
        assertEquals(listOf(segmentUri("3kh", carol)), listed(carol), "a stranger doesn't; her own hidden segment she does, archived never")
        assertEquals(emptyList(), listed(null))
    }

    /** The one trail [east] metres east of the origin, as [sport] segments [rkey]f (north) and [rkey]b (south). */
    private fun bothWays(rkey: String, name: String, east: Double, sport: String) {
        val north = listOf(east to 0.0, east to 1000.0)
        segment("${rkey}f", path = north, sport = sport, name = "$name (northbound)")
        segment("${rkey}b", path = north.reversed(), sport = sport, name = "$name (southbound)")
        activate("${rkey}f", "${rkey}b")
    }

    @Test
    fun aRouteIsOneResultWithAllItsMembers() = testApplication {
        application { appView(config, db, verifier) }
        bothWays("3ka", "Ann's", 0.0, "ride")
        bothWays("3kb", "Ann's", 0.0, "run")
        bothWays("3kc", "Ann's", 0.0, "hike")
        named("3kd", "Ann's Loop", 600.0)
        named("3ke", "Annex", 1200.0)
        activate("3kd", "3ke")
        suspend fun found(query: Map<String, String>) = client.xrpcOk(SearchSegmentNames.method, query)

        val first = found(mapOf("q" to "ann") + near(0.0) + ("limit" to "2"))
        val ann = listOf("3kaf", "3kab", "3kbf", "3kbb", "3kcf", "3kcb").map { segmentUri(it) }
        assertEquals(ann.toSet(), first.segments.take(6).map { it.uri.value }.toSet(), "the whole segment group together")
        assertEquals(setOf(segmentUri("3kaf")), first.segments.take(6).map { it.group?.value }.toSet())
        assertEquals(listOf(segmentUri("3kd")), first.segments.drop(6).map { it.uri.value }, "the limit counts segment groups")
        val second = found(mapOf("q" to "ann") + near(0.0) + ("limit" to "2") + ("cursor" to first.cursor!!))
        assertEquals(listOf(segmentUri("3ke")), second.segments.map { it.uri.value }, "Ann's isn't returned again")
        assertNull(second.cursor)

        val rides = found(mapOf("q" to "ann", "sport" to "ride"))
        assertEquals(listOf("3kaf", "3kab").map { segmentUri(it) }.toSet(), rides.segments.map { it.uri.value }.toSet())
    }

    @Test
    fun aRouteRanksByItsBestMember() = testApplication {
        application { appView(config, db, verifier) }
        named("3ka", "Trail 214", 0.0, sport = "ride")
        named("3kb", "Trail 214", 0.0, sport = "run")
        named("3kc", "Wiggly Ridge", 600.0)
        activate("3ka", "3kb", "3kc")
        update(segmentUri("3kb")) { it[Segments.currentName] = "Wiggly Woods" }
        val found = client.xrpcOk(SearchSegmentNames.method, mapOf("q" to "wiggly woods"))
        assertEquals(listOf(segmentUri("3ka"), segmentUri("3kb")), found.segments.map { it.uri.value }, "the whole route, matching or not")
    }

    @Test
    fun aBoxLeavesOutMembersThatMissIt() = testApplication {
        application { appView(config, db, verifier) }
        segment("3ka", path = listOf(0.0 to 0.0, 0.0 to 1000.0), sport = "ride", name = "Ridge")
        // The same trail the other way, drawn 25 m east: one route, but a narrow box between them crosses only this line.
        segment("3kb", path = listOf(25.0 to 1000.0, 25.0 to 0.0), sport = "run", name = "Ridge")
        activate("3ka", "3kb")
        val box = box(12.0, 40.0)
        val found = client.xrpcOk(SearchSegmentNames.method, mapOf("q" to "ridge") + box)
        assertEquals(listOf(segmentUri("3kb")), found.segments.map { it.uri.value })
    }
}
