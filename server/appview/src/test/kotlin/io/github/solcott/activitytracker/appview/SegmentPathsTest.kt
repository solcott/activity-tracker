package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.FIRST_NAME_BATCH
import io.github.solcott.activitytracker.appview.api.NameBatch
import io.github.solcott.activitytracker.appview.api.NameHit
import io.github.solcott.activitytracker.appview.api.bestHits
import io.github.solcott.activitytracker.appview.db.PathMembers
import io.github.solcott.activitytracker.appview.db.PathRepaths
import io.github.solcott.activitytracker.appview.db.PathSegments
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.repathPending
import io.github.solcott.activitytracker.appview.segments.SegmentJobs
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPaths
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLines
import io.github.solcott.activitytracker.lexicon.app.PathCredit
import io.github.solcott.activitytracker.lexicon.app.PathOneWay
import io.github.solcott.activitytracker.lexicon.app.SearchPathNames
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailSurface
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/** Trails and roads that segments lie on (segments/segment-paths). */
class SegmentPathsTest : SegmentTestBase() {
    private val withImporter = config.copy(segmentImporter = Did(importer))

    /** Ann's: 5 km running north from the origin. */
    private val anns = listOf(0.0 to 0.0, 0.0 to 5000.0)

    /** Hogback: 3 km running east from Ann's end. */
    private val hogback = listOf(0.0 to 5000.0, 3000.0 to 5000.0)

    private fun pathUri(rkey: String, did: String = importer) = "at://$did/${Nsid.FEED_PATH}/$rkey"

    /** A `feed.path` record of [pieces], as JSON. */
    private fun pathJson(
        vararg pieces: List<Pair<Double, Double>>,
        name: String = "Ann's",
        kind: String = "trail",
        sports: List<String>? = null,
    ): String {
        val lines = pieces.joinToString(",") { "\"${lineOf(it)}\"" }
        val open = sports?.joinToString(",", prefix = ",\"sports\":[", postfix = "]") { "\"$it\"" }.orEmpty()
        return """{"name":"$name","kind":"$kind","lines":[$lines],"source":"osm","license":"ODbL-1.0"$open,""" +
            """"createdAt":"2026-10-01T00:00:00Z"}"""
    }

    /** Publishes a path of [pieces] from the importer's repo under [rkey]. */
    private fun path(
        rkey: String,
        vararg pieces: List<Pair<Double, Double>>,
        name: String = "Ann's",
        kind: String = "trail",
        sports: List<String>? = null,
    ) = commit(importer, Nsid.FEED_PATH, rkey, pathJson(*pieces, name = name, kind = kind, sports = sports))

    private fun activate(vararg rkeys: String) = runBlocking {
        db.tx { Segments.update({ Segments.uri inList rkeys.map { segmentUri(it) } }) { it[Segments.status] = SegmentStatus.ACTIVE } }
    }

    private suspend fun io.ktor.client.HttpClient.pathsOf(rkey: String, viewer: String = alice, did: String = alice) =
        xrpcOk(GetSegment.method, mapOf("uri" to segmentUri(rkey, did)), viewer).segment.paths.map { it.value }

    @Test
    fun stretchesAndCombinationsLieOnTheirTrails() = testApplication {
        application { appView(config, db, verifier) }
        path("anns", anns)
        path("hogback", hogback, name = "Hogback")
        segment("3ka", path = listOf(0.0 to 1000.0, 0.0 to 2200.0))
        segment("3kb", path = listOf(0.0 to 3500.0, 0.0 to 5000.0, 2500.0 to 5000.0), sport = "ride")
        segment("3kc", path = listOf(-1500.0 to 2000.0, 1500.0 to 2000.0), sport = "ride")
        segment("3kd", path = listOf(0.0 to 2200.0, 0.0 to 1000.0))
        assertEquals(listOf(pathUri("anns")), client.pathsOf("3ka"))
        assertEquals(listOf(pathUri("anns"), pathUri("hogback")), client.pathsOf("3kb"), "a combination lies on both")
        assertEquals(emptyList(), client.pathsOf("3kc"), "a road across Ann's only clips it")
        assertEquals(listOf(pathUri("anns")), client.pathsOf("3kd"), "the other way too")
    }

    @Test
    fun aPathIndexedLaterTakesInTheSegmentsUnderIt() = testApplication {
        application { appView(config, db, verifier) }
        segment("3ka", path = listOf(0.0 to 1000.0, 0.0 to 2200.0))
        assertEquals(emptyList(), client.pathsOf("3ka"))
        path("anns", anns)
        assertEquals(listOf(pathUri("anns")), client.pathsOf("3ka"))
        commit(alice, Nsid.FEED_SEGMENT, "3ka", segmentJson(path = listOf(500.0 to 5000.0, 2500.0 to 5000.0)))
        path("hogback", hogback, name = "Hogback")
        assertEquals(listOf(pathUri("hogback")), client.pathsOf("3ka"), "re-lined onto Hogback")
        commit(importer, Nsid.FEED_PATH, "hogback", null)
        assertEquals(emptyList(), client.pathsOf("3ka"), "the path deleted")
    }

    @Test
    fun onlyTheImportersKnownPathsAreIndexed() = testApplication {
        application { appView(config, db, verifier) }
        segment("3ka", path = listOf(0.0 to 1000.0, 0.0 to 2200.0))
        commit(bob, Nsid.FEED_PATH, "anns", pathJson(anns))
        path("river", anns, kind = "river")
        assertEquals(emptyList(), client.pathsOf("3ka"))
        assertEquals(emptyList(), client.xrpcOk(GetPaths.method, mapOf("uris" to pathUri("anns", bob))).paths)
        assertEquals("NotFound", client.xrpcError(GetPath.method, mapOf("uri" to pathUri("river")), viewer = carol))
    }

    /** A path of Ann's and Hogback whose record holds [credits], JSON. */
    private fun creditedPath(credits: String) = pathJson(anns, hogback).dropLast(1) + ",\"credits\":$credits}"

    private fun usfs(vararg pieces: Int) =
        """{"pieces":${pieces.joinToString(",", "[", "]")},"source":"agency","license":"PDDL-1.0","attribution":"USDA Forest Service"}"""

    @Test
    fun aPathsCreditsAreServedInItsView() = testApplication {
        application { appView(config, db, verifier) }
        commit(importer, Nsid.FEED_PATH, "anns", creditedPath("[${usfs(1)}]"))
        val view = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("anns")), viewer = carol).path
        assertEquals(
            listOf(PathCredit(listOf(1), source = "agency", license = "PDDL-1.0", attribution = "USDA Forest Service")),
            view.credits,
        )
        assertEquals("osm", view.source, "the path's own credit stays its own")
        assertEquals(view.credits, client.xrpcOk(GetPaths.method, mapOf("uris" to pathUri("anns"))).paths.single().credits)
    }

    @Test
    fun aCreditForAPieceThePathLacksIsDroppedAlone() = testApplication {
        application { appView(config, db, verifier) }
        commit(importer, Nsid.FEED_PATH, "anns", creditedPath("[${usfs(5)},${usfs(1)},${usfs(1)},${usfs(0, 0)}]"))
        val view = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("anns")), viewer = carol).path
        assertEquals(listOf(listOf(1)), view.credits?.map { it.pieces }, "piece 5 doesn't exist, piece 1 is credited once, 0 twice in one")
        assertEquals(2, view.lines.size, "the path itself is indexed")
    }

    @Test
    fun aCreditWithAnOverlongAttributionKeepsItsSource() = testApplication {
        application { appView(config, db, verifier) }
        val long = """{"pieces":[1],"source":"agency","license":"PDDL-1.0","attribution":"${"x".repeat(1_200)}"}"""
        commit(importer, Nsid.FEED_PATH, "anns", creditedPath("[$long]"))
        val credit = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("anns")), viewer = carol).path.credits?.single()
        assertEquals(PathCredit(listOf(1), source = "agency", license = "PDDL-1.0"), credit)
    }

    @Test
    fun aRewriteReplacesThePathsCredits() = testApplication {
        application { appView(config, db, verifier) }
        commit(importer, Nsid.FEED_PATH, "anns", creditedPath("[${usfs(1)}]"))
        commit(importer, Nsid.FEED_PATH, "anns", pathJson(anns, hogback))
        assertNull(client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("anns")), viewer = carol).path.credits, "a record without credits")
        commit(importer, Nsid.FEED_PATH, "anns", creditedPath("[${usfs(0)}]"))
        assertEquals(
            listOf(listOf(0)),
            client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("anns")), viewer = carol).path.credits?.map { it.pieces },
        )
    }

    @Test
    fun withoutTerrainTilesAPathHasNoProfile() = testApplication {
        application { appView(withImporter, db, verifier) }
        path("anns", anns)
        match()
        assertNull(client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("anns")), carol).profile)
        assertTrue(jobs().none { it.first == SegmentJobs.PATH_ELEVATION }, "nothing queued without tiles")
    }

    /** Publishes an importer segment along [path] under [rkey], one-way when [oneWay], with [climb] when given. */
    private fun importerSegment(rkey: String, path: List<Pair<Double, Double>>, sport: String, oneWay: Boolean, climb: String? = null) {
        val extra = (if (oneWay) ""","oneWay":true""" else "") + climb?.let { ""","climb":"$it"""" }.orEmpty()
        commit(
            importer,
            Nsid.FEED_SEGMENT,
            rkey,
            segmentJson(path = path, sport = sport).replace(""""source":"athlete"""", """"source":"osm"$extra"""),
        )
    }

    @Test
    fun aPathSaysWhichSportGroupsGoOneWayAndWhichWay() = testApplication {
        application { appView(withImporter, db, verifier) }
        path("anns", anns)
        path("hogback", hogback, name = "Hogback")
        // Ann's: ride one way only, the longest piece served downhill and a shorter one with no climb; run partly two-way.
        importerSegment("osm-a", listOf(0.0 to 0.0, 0.0 to 3000.0), "ride", oneWay = true, climb = "downhill")
        importerSegment("osm-b", listOf(0.0 to 3000.0, 0.0 to 4500.0), "ride", oneWay = true)
        importerSegment("osm-c", listOf(0.0 to 0.0, 0.0 to 2000.0), "run", oneWay = true)
        importerSegment("osm-d", listOf(0.0 to 2500.0, 0.0 to 1000.0), "run", oneWay = false)
        // Hogback: ride one way east, with no climb or elevation served.
        importerSegment("osm-e", listOf(0.0 to 5000.0, 2500.0 to 5000.0), "ride", oneWay = true)

        val annsView = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("anns")), viewer = carol).path
        assertEquals(listOf("ride", "run"), annsView.sports)
        assertEquals(listOf(PathOneWay("ride", direction = "downhill")), annsView.oneWays, "run has a two-way segment, so it says nothing")
        val hogbackView = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("hogback")), viewer = carol).path
        assertEquals(listOf(PathOneWay("ride", direction = "eastbound")), hogbackView.oneWays, "by compass with no climb")
    }

    /** Ann's as a path with [sections], each a name and the importer segment keys named after it. */
    private fun sectionedPath(vararg sections: Pair<String, List<String>>) {
        val json =
            sections.joinToString(",", prefix = ",\"sections\":[", postfix = "]") { (name, keys) ->
                """{"name":"$name","segments":[${keys.joinToString(",") { "\"$it\"" }}]}"""
            }
        commit(importer, Nsid.FEED_PATH, "anns", pathJson(anns).replace(",\"createdAt\"", "$json,\"createdAt\""))
    }

    private suspend fun io.ktor.client.HttpClient.sectionsOfAnns(viewer: String = carol) =
        xrpcOk(GetPath.method, mapOf("uri" to pathUri("anns")), viewer = viewer).sections.map { section ->
            section.name to section.segments.map { it.value.substringAfterLast('/') }
        }

    @Test
    fun aPathServesItsSectionsForWhatTheViewerGets() = testApplication {
        application { appView(withImporter, db, verifier) }
        importerSegment("osm-a", listOf(0.0 to 0.0, 0.0 to 3000.0), "ride", oneWay = true)
        importerSegment("osm-b", listOf(0.0 to 3000.0, 0.0 to 4500.0), "ride", oneWay = true)
        importerSegment("osm-c", listOf(0.0 to 0.0, 0.0 to 2000.0), "run", oneWay = true)
        importerSegment("osm-d", listOf(0.0 to 2500.0, 0.0 to 4500.0), "run", oneWay = true)
        sectionedPath(
            "Through the Trees Trail" to listOf("osm-b", "osm-a", "never-indexed"),
            "Exit Stage Left" to listOf("osm-c", "osm-a"),
            "Limelight" to listOf("osm-d"),
            " " to listOf("osm-d"),
        )
        assertEquals(
            listOf(
                "Through the Trees Trail" to listOf("osm-a", "osm-b"),
                "Exit Stage Left" to listOf("osm-c"),
                "Limelight" to listOf("osm-d"),
            ),
            client.sectionsOfAnns(),
            "record order; a key in two sections stays in the first; listed in the segments' order; unknown keys and blank names dropped",
        )

        db.tx {
            Segments.update({ Segments.uri inList listOf(segmentUri("osm-d", importer)) }) { it[Segments.status] = SegmentStatus.ARCHIVED }
        }
        assertEquals(
            listOf("Through the Trees Trail", "Exit Stage Left"),
            client.sectionsOfAnns().map { it.first },
            "nothing visible, left out",
        )

        sectionedPath("Exit Stage Left" to listOf("osm-a"))
        assertEquals(listOf("Exit Stage Left" to listOf("osm-a")), client.sectionsOfAnns(), "indexing again replaces them")
        commit(importer, Nsid.FEED_PATH, "anns", pathJson(anns))
        assertEquals(emptyList(), client.sectionsOfAnns(), "a record without sections has none")
    }

    @Test
    fun anAthletesPathSectionsAreNeverIndexed() = testApplication {
        application { appView(withImporter, db, verifier) }
        importerSegment("osm-a", listOf(0.0 to 0.0, 0.0 to 3000.0), "ride", oneWay = true)
        val json = pathJson(anns).replace(""","createdAt"""", ""","sections":[{"name":"Mine","segments":["osm-a"]}],"createdAt"""")
        commit(bob, Nsid.FEED_PATH, "anns", json)
        assertEquals("NotFound", client.xrpcError(GetPath.method, mapOf("uri" to pathUri("anns", bob)), viewer = carol))
    }

    @Test
    fun aPathServesItsTrailAttributesCleaned() = testApplication {
        application { appView(withImporter, db, verifier) }
        val trail = ""","trail":{"surfaces":[{"surface":"gravel","percent":100}],"lit":"yes","website":"javascript:alert(1)"}"""
        commit(importer, Nsid.FEED_PATH, "anns", pathJson(anns).replace(",\"createdAt\"", "$trail,\"createdAt\""))
        val view = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("anns")), viewer = carol).path
        assertEquals(
            TrailAttributes(surfaces = listOf(TrailSurface("gravel", percent = 100)), lit = "yes"),
            view.trail,
            "the website dropped",
        )
        path("hogback", hogback, name = "Hogback")
        assertNull(client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("hogback")), viewer = carol).path.trail)
    }

    @Test
    fun onlyTheImportersSegmentsServeTrailAttributes() = testApplication {
        application { appView(withImporter, db, verifier) }
        val trail = ""","trail":{"mtbScale":2}}"""
        commit(
            alice,
            Nsid.FEED_SEGMENT,
            "3ka",
            segmentJson(path = listOf(0.0 to 1000.0, 0.0 to 2200.0), sport = "ride").dropLast(1) + trail,
        )
        commit(
            importer,
            Nsid.FEED_SEGMENT,
            "osm-a",
            segmentJson(path = listOf(0.0 to 3000.0, 0.0 to 4500.0), sport = "ride")
                .replace(""""source":"athlete"""", """"source":"osm"""")
                .dropLast(1) + trail,
        )
        activate("3ka")
        assertNull(client.xrpcOk(GetSegment.method, mapOf("uri" to segmentUri("3ka", alice)), carol).segment.trail, "an athlete's")
        val stored = db.tx { Segments.selectAll().where { Segments.uri eq segmentUri("3ka", alice) }.single()[Segments.record] }
        assertFalse("\"trail\"" in stored, "an athlete's trail attributes aren't kept")
        assertEquals(
            TrailAttributes(mtbScale = 2),
            client.xrpcOk(GetSegment.method, mapOf("uri" to segmentUri("osm-a", importer)), carol).segment.trail,
        )
    }

    @Test
    fun anAthletesOneWayFlagDoesntMakeAPathOneWay() = testApplication {
        application { appView(withImporter, db, verifier) }
        path("anns", anns)
        commit(
            alice,
            Nsid.FEED_SEGMENT,
            "3ka",
            segmentJson(path = listOf(0.0 to 1000.0, 0.0 to 2200.0), sport = "ride").replace("}", ""","oneWay":true,"climb":"uphill"}"""),
        )
        activate("3ka")
        assertEquals(emptyList(), client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("anns")), viewer = carol).path.oneWays)
    }

    @Test
    fun aPathListsWhatTheViewerMayFind() = testApplication {
        application { appView(config, db, verifier) }
        path("anns", anns)
        path("long", listOf(0.0 to 0.0, 0.0 to 30000.0), listOf(0.0 to 31000.0, 0.0 to 60000.0), name = "Long Trail")
        segment("3ka", path = listOf(0.0 to 1000.0, 0.0 to 2200.0), sport = "ride")
        segment("3kb", path = listOf(0.0 to 2200.0, 0.0 to 1000.0), sport = "run")
        segment("3kc", path = listOf(0.0 to 3000.0, 0.0 to 4000.0), sport = "hike", did = bob)
        activate("3ka", "3kb")
        val carols = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("anns")), viewer = carol)
        assertEquals(listOf(segmentUri("3ka"), segmentUri("3kb")), carols.segments.map { it.uri.value }, "Bob's proposal isn't Carol's")
        assertEquals(listOf("ride", "run"), carols.path.sports)
        assertEquals(1, carols.path.groupCount, "one line both ways")
        assertEquals("trail", carols.path.kind)
        val bobs = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("anns")), viewer = bob).path
        assertEquals(listOf("ride", "run", "hike"), bobs.sports)
        assertEquals(2, bobs.groupCount)
        val long = client.xrpcOk(GetPaths.method, mapOf("uris" to pathUri("long")), viewer = carol).paths.single()
        assertEquals(2, long.lines.size)
        assertTrue(long.lengthMeters in 58_900L..59_100L, "past the segment limit, still one path: ${long.lengthMeters}")
        assertEquals(listOf("ride", "run"), long.sports, "Ann's segments lie on it too")
        assertEquals("NotFound", client.xrpcError(GetPath.method, mapOf("uri" to pathUri("nothing")), viewer = carol))
    }

    @Test
    fun namesFindTrailsAndLooseSegments() = testApplication {
        application { appView(config, db, verifier) }
        path("anns", anns)
        path("hogback", hogback, name = "Hogback")
        path("bighog", listOf(20000.0 to 0.0, 20000.0 to 5000.0), name = "Big Hog Loop")
        segment("3ka", path = listOf(0.0 to 1000.0, 0.0 to 2200.0), name = "Ann's: Lot → Ridge")
        segment("3kb", path = listOf(500.0 to 5000.0, 2500.0 to 5000.0), name = "Wiggly Woods")
        segment("3kc", path = listOf(20000.0 to 1000.0, 20000.0 to 2000.0), name = "Loop climb")
        segment("3kd", path = listOf(9000.0 to 0.0, 9000.0 to 1500.0), name = "Pine St sprint")
        activate("3ka", "3kb", "3kc", "3kd")
        suspend fun names(q: String, extra: Map<String, String> = emptyMap()) =
            client.xrpcOk(SearchPathNames.method, mapOf("q" to q) + extra, viewer = carol)
        assertEquals(listOf(pathUri("anns")), names("ann").results.map { it.path?.uri?.value }, "Ann's once, as a path")
        assertEquals(listOf(pathUri("hogback")), names("wiggly").results.map { it.path?.uri?.value }, "a renamed stretch finds its trail")
        val sprint = names("sprint").results.single()
        assertNull(sprint.path)
        assertEquals(listOf(segmentUri("3kd")), sprint.group?.map { it.uri.value }, "a segment on no path, as its group")
        assertEquals(listOf(pathUri("hogback"), pathUri("bighog")), names("hog").results.map { it.path?.uri?.value }, "a prefix first")
        assertEquals(emptyList(), names("ann", mapOf("sport" to "ride")).results, "Ann's has no ride segment")
        path("empty", listOf(40000.0 to 0.0, 40000.0 to 2000.0), name = "Annex Road", kind = "road")
        assertEquals(listOf(pathUri("anns")), names("ann").results.map { it.path?.uri?.value }, "no segments, not listed")
        val first = names("o", mapOf("limit" to "2"))
        val second = names("o", mapOf("limit" to "2", "cursor" to first.cursor!!))
        val third = second.cursor?.let { names("o", mapOf("limit" to "2", "cursor" to it)) }
        val all = (first.results + second.results + third?.results.orEmpty()).map { it.path?.uri?.value ?: it.group!!.first().uri.value }
        assertEquals(all.distinct(), all, "each result once")
        assertEquals(3, all.size, "Ann's (Lot), Hogback and Big Hog Loop; Annex Road has no segments")
    }

    @Test
    fun nameMatchesAreReadOnlyUntilThePageIsFound() {
        // Rows in rank order; each pair of rows names one result, as two segments of one trail would.
        val rows = (0 until 1_000).map { NameHit("r${it / 2}", path = true, rank = 0, away = it.toLong(), name = "row") }
        val asked = mutableListOf<Pair<Int, Long>>()
        val hits =
            bestHits(need = 30) { size, skip ->
                asked += size to skip
                val batch = rows.drop(skip.toInt()).take(size)
                NameBatch(batch, batch.size)
            }
        assertEquals(listOf(FIRST_NAME_BATCH to 0L), asked, "one first batch of 100 rows holds the 30 results asked for")
        assertEquals(50, hits.map { it.key }.distinct().size, "the batch's 50 results, read no further")
        val more = mutableListOf<Pair<Int, Long>>()
        val deeper =
            bestHits(need = 120) { size, skip ->
                more += size to skip
                val batch = rows.drop(skip.toInt()).take(size)
                NameBatch(batch, batch.size)
            }
        assertEquals(listOf(240 to 0L), more, "a deeper page reads twice what it needs at once")
        assertEquals(120, deeper.map { it.key }.distinct().size)
        val short = bestHits(need = 600) { size, skip -> rows.drop(skip.toInt()).take(size).let { NameBatch(it, it.size) } }
        assertEquals(500, short.map { it.key }.distinct().size, "every row read when there are fewer results than asked")
    }

    @Test
    fun aBoxTooLargeIsRefused() = testApplication {
        application { appView(config, db, verifier) }
        val wide = mapOf("q" to "ann", "minLat" to "0", "minLng" to "0", "maxLat" to "30000000", "maxLng" to "1000")
        assertEquals("InvalidRequest", client.xrpcError(SearchPathNames.method, wide))
    }

    @Test
    fun theImporterLearnsTheSegmentsInAnArea() = testApplication {
        application { appView(withImporter, db, verifier) }
        path("anns", anns)
        segment("3ka", path = listOf(0.0 to 1000.0, 0.0 to 2200.0))
        segment("3kd", path = listOf(900.0 to 0.0, 900.0 to 1500.0), name = "Pine St sprint")
        val sw = at(-2000.0, -1000.0)
        val ne = at(2000.0, 3000.0)
        val box =
            mapOf(
                "minLat" to "${(sw.lat * 1e7).roundToInt()}",
                "minLng" to "${(sw.lng * 1e7).roundToInt()}",
                "maxLat" to "${(ne.lat * 1e7).roundToInt()}",
                "maxLng" to "${(ne.lng * 1e7).roundToInt()}",
            )
        val lines = client.xrpcOk(GetSegmentLines.method, box, viewer = importer)
        assertEquals(listOf(segmentUri("3ka"), segmentUri("3kd")), lines.segments.map { it.uri.value }.sorted())
        assertEquals(setOf("run"), lines.segments.map { it.sport }.toSet())
        val refused = client.xrpc(GetSegmentLines.method, box, viewer = alice)
        assertEquals(HttpStatusCode.Forbidden, refused.status)
        assertEquals("\"NotImporter\"", AtJson.parseToJsonElement(refused.bodyAsText()).jsonObject["error"].toString())
    }

    @Test
    fun aParallelTrailDoesntTakeANeighboursSegments() = testApplication {
        application { appView(config, db, verifier) }
        path("anns", anns, name = "Achtung Baby")
        path("hog", listOf(20.0 to 0.0, 20.0 to 5000.0), name = "Hog Hollow Road")
        segment("3ka", path = listOf(20.0 to 1000.0, 20.0 to 2200.0), name = "Hog Hollow Road: Two Hollows → Canyon Pointe")
        assertEquals(listOf(pathUri("hog")), client.pathsOf("3ka"), "on its own road, not Achtung Baby 20 m away")
        commit(importer, Nsid.FEED_PATH, "hog", null)
        assertEquals(listOf(pathUri("anns")), client.pathsOf("3ka"), "with Hog Hollow Road gone, Achtung Baby is nearest")
    }

    @Test
    fun aFootPathHoldsNoRides() = testApplication {
        application { appView(config, db, verifier) }
        path("hoof", anns, name = "Hoof N Boot Path", sports = listOf("run", "hike"))
        segment("3kr", path = listOf(0.0 to 1000.0, 0.0 to 2200.0), sport = "ride")
        segment("3kh", path = listOf(0.0 to 2200.0, 0.0 to 1000.0), sport = "hike")
        assertEquals(emptyList(), client.pathsOf("3kr"))
        assertEquals(listOf(pathUri("hoof")), client.pathsOf("3kh"))
        val view = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("hoof")), viewer = alice).path
        assertEquals(listOf("hike"), view.sports)
    }

    @Test
    fun anImportedSegmentLiesOnlyOnTrailsItMostlyFollows() = testApplication {
        application { appView(config, db, verifier) }
        // Clarks climbs 2 km; the 5 km Bonneville Shoreline runs over it and on.
        path("clarks", listOf(0.0 to 0.0, 0.0 to 2000.0), name = "Clarks Trail")
        path("bst", listOf(0.0 to -1500.0, 0.0 to 3500.0), name = "Bonneville Shoreline Trail")
        val bst = listOf(0.0 to -1500.0, 0.0 to 3500.0)
        segment("3ki", path = bst, sport = "ride", did = importer, name = "Bonneville Shoreline")
        segment("3ka", path = bst, sport = "ride", name = "Shoreline climb")
        segment("3kc", path = listOf(0.0 to 0.0, 0.0 to 2000.0), sport = "ride", did = importer, name = "Clarks")
        val onBoth = listOf(pathUri("bst"), pathUri("clarks"))
        assertEquals(listOf(pathUri("bst")), client.pathsOf("3ki", did = importer), "40% on Clarks isn't enough for an imported segment")
        assertEquals(onBoth, client.pathsOf("3ka"), "an athlete's is on both")
        assertEquals(onBoth, client.pathsOf("3kc", did = importer), "Clarks itself is on both trails, which share its tread")
    }

    /** A `feed.path` from the importer under [rkey] along [line], naming [features]. */
    private fun featuredPath(rkey: String, line: List<Pair<Double, Double>>, features: List<String>, sports: List<String>? = null) =
        commit(
            importer,
            Nsid.FEED_PATH,
            rkey,
            pathJson(line, name = "Rush Trail", sports = sports)
                .replace(""""createdAt"""", """"features":[${features.joinToString(",") { "\"$it\"" }}],"createdAt""""),
        )

    /** A `feed.segment` from [did] under [rkey] along [line], naming [features]. */
    private fun featuredSegment(
        rkey: String,
        line: List<Pair<Double, Double>>,
        features: List<String>,
        did: String = importer,
        sport: String = "ride",
    ) =
        commit(
            did,
            Nsid.FEED_SEGMENT,
            rkey,
            segmentJson(path = line, sport = sport, name = "Rush: Gas Line ↔ Canyon Hollow")
                .replace(""""createdAt"""", """"features":[${features.joinToString(",") { "\"$it\"" }}],"createdAt""""),
        )

    /** Rush: 2 km north from the origin. A segment along 1.8 km of it and then 300 m east follows it for about 87%. */
    private val rush = listOf(0.0 to 0.0, 0.0 to 2000.0)
    private val gasLine = listOf(0.0 to 0.0, 0.0 to 1800.0, 300.0 to 1800.0)

    @Test
    fun anImportedSegmentLiesOnThePathNamingItsFeatures() = testApplication {
        application { appView(config, db, verifier) }
        featuredPath("rush", rush, listOf("us-ut-draper:TC_41"))
        featuredSegment("3kg", gasLine, listOf("us-ut-draper:TC_41"))
        featuredSegment("3kn", gasLine, emptyList())
        featuredSegment("3ko", gasLine, listOf("us-ut-draper:TC_41", "us-ut-draper:TC_99"))
        assertEquals(listOf(pathUri("rush")), client.pathsOf("3kg", did = importer), "87% is enough by its features")
        assertEquals(emptyList(), client.pathsOf("3kn", did = importer), "with no features it needs 90%")
        assertEquals(emptyList(), client.pathsOf("3ko", did = importer), "a feature the path doesn't name")
    }

    @Test
    fun aPathsFeaturesDontPullInWhatOnlyTouchesIt() = testApplication {
        application { appView(config, db, verifier) }
        featuredPath("rush", rush, listOf("us-ut-draper:TC_41"))
        // 100 m along Rush's end, then 1.9 km east.
        featuredSegment("3kt", listOf(0.0 to 1900.0, 0.0 to 2000.0, 1900.0 to 2000.0), listOf("us-ut-draper:TC_41"))
        assertEquals(emptyList(), client.pathsOf("3kt", did = importer))
    }

    @Test
    fun featuresOnlyCountForTheImportersOwnAndOpenSports() = testApplication {
        application { appView(config, db, verifier) }
        featuredPath("rush", rush, listOf("us-ut-draper:TC_41"), sports = listOf("run", "hike"))
        featuredSegment("3kr", gasLine, listOf("us-ut-draper:TC_41"))
        assertEquals(emptyList(), client.pathsOf("3kr", did = importer), "not open to rides")
        featuredPath("rush2", listOf(5000.0 to 0.0, 5000.0 to 2000.0), listOf("us-ut-draper:TC_41"))
        // An athlete's segment 100 m along it, naming its feature: features aren't read from athletes.
        featuredSegment("3ka", listOf(5000.0 to 1900.0, 5000.0 to 2000.0, 6900.0 to 2000.0), listOf("us-ut-draper:TC_41"), did = alice)
        assertEquals(emptyList(), client.pathsOf("3ka"))
    }

    /**
     * Peacemaker: a 600 m segment north from the origin whose first 120 m run along a foot path (Hidden Meadows) and whose other 480 m
     * follow Peacemaker, naming Peacemaker's two features and the foot path's one.
     */
    private val peacemaker = listOf(0.0 to 120.0, 0.0 to 600.0)
    private val hiddenMeadows = listOf(-500.0 to 120.0, 0.0 to 120.0, 0.0 to 0.0)
    private val hiddenToLongview = listOf(0.0 to 0.0, 0.0 to 600.0)

    @Test
    fun aFeatureAnotherFollowedPathNamesIsExcused() = testApplication {
        application { appView(config, db, verifier) }
        featuredPath("peacemaker", peacemaker, listOf("us-ut-draper:TC_133", "us-ut-ugrc:efd"))
        featuredPath("hidden", hiddenMeadows, listOf("us-ut-ugrc:c9b"), sports = listOf("run", "hike"))
        featuredSegment("3kp", hiddenToLongview, listOf("us-ut-draper:TC_133", "us-ut-ugrc:efd", "us-ut-ugrc:c9b"))
        assertEquals(listOf(pathUri("peacemaker")), client.pathsOf("3kp", did = importer), "the foot path explains its junction feature")
        featuredSegment("3kq", hiddenToLongview, listOf("us-ut-draper:TC_133", "us-ut-ugrc:zzz"))
        assertEquals(emptyList(), client.pathsOf("3kq", did = importer), "no path it follows names us-ut-ugrc:zzz")
        featuredSegment("3kh", hiddenToLongview, listOf("us-ut-ugrc:c9b"), sport = "hike")
        assertEquals(emptyList(), client.pathsOf("3kh", did = importer), "Peacemaker names none of its features")
    }

    /** Rush along [line] naming [members] outside sections and [section]'s keys in a section "Gas Line", open to [sports]. */
    private fun memberPath(
        members: List<String>,
        line: List<Pair<Double, Double>> = rush,
        sports: List<String>? = null,
        section: List<String> = emptyList(),
    ) {
        fun keys(list: List<String>) = list.joinToString(",") { "\"$it\"" }
        val sections = if (section.isEmpty()) "" else """"sections":[{"name":"Gas Line","segments":[${keys(section)}]}],"""
        val named = if (members.isEmpty()) "" else """"segments":[${keys(members)}],"""
        commit(
            importer,
            Nsid.FEED_PATH,
            "rush",
            pathJson(line, name = "Rush Trail", sports = sports).replace(""""createdAt"""", """$sections$named"createdAt""""),
        )
    }

    @Test
    fun anImportedSegmentLiesOnThePathNamingIt() = testApplication {
        application { appView(config, db, verifier) }
        memberPath(emptyList())
        featuredSegment("3m1", gasLine, emptyList())
        assertEquals(emptyList(), client.pathsOf("3m1", did = importer), "87% isn't enough unnamed")
        memberPath(listOf("3m1"))
        assertEquals(listOf(pathUri("rush")), client.pathsOf("3m1", did = importer), "named, a quarter is enough")
        memberPath(emptyList())
        assertEquals(emptyList(), client.pathsOf("3m1", did = importer), "no longer named")
    }

    @Test
    fun aNamedSegmentStillFollowsItsPath() = testApplication {
        application { appView(config, db, verifier) }
        // 40 m along Rush's end, then 1.96 km east.
        featuredSegment("3m2", listOf(0.0 to 1960.0, 0.0 to 2000.0, 1960.0 to 2000.0), emptyList())
        featuredSegment("3m3", gasLine, emptyList())
        memberPath(listOf("3m2", "3m3"), sports = listOf("run", "hike"))
        assertEquals(emptyList(), client.pathsOf("3m2", did = importer), "named, but 40 m of 2 km")
        assertEquals(emptyList(), client.pathsOf("3m3", did = importer), "named, but closed to rides")
    }

    @Test
    fun aSegmentNamedInASectionLiesOnItsPath() = testApplication {
        application { appView(config, db, verifier) }
        featuredSegment("3m4", gasLine, emptyList())
        memberPath(emptyList(), section = listOf("3m4"))
        assertEquals(listOf(pathUri("rush")), client.pathsOf("3m4", did = importer))
        val sections = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("rush")), viewer = carol).sections
        assertEquals(
            listOf("Gas Line" to listOf(segmentUri("3m4", importer))),
            sections.map { it.name to it.segments.map { s -> s.value } },
        )
    }

    @Test
    fun aSegmentIndexedAfterThePathNamingItLiesOnIt() = testApplication {
        application { appView(config, db, verifier) }
        memberPath(listOf("3m5"))
        featuredSegment("3m5", gasLine, emptyList())
        assertEquals(listOf(pathUri("rush")), client.pathsOf("3m5", did = importer))
    }

    private fun members() = runBlocking {
        db.tx {
            PathMembers.selectAll().map {
                it[PathMembers.pathUri].substringAfterLast('/') to it[PathMembers.segmentUri].substringAfterLast('/')
            }
        }
    }

    @Test
    fun theOneOffRepathPutsLooseSegmentsOnTheirPaths() = testApplication {
        application { appView(config, db, verifier) }
        memberPath(listOf("3m8"))
        featuredSegment("3m8", gasLine, emptyList())
        // As the old rules left it: on no path, and listed by the migration.
        runBlocking {
            db.tx {
                PathRepaths.deleteAll()
                PathSegments.deleteAll()
                PathRepaths.insert { it[PathRepaths.segmentUri] = segmentUri("3m8", importer) }
            }
        }
        assertEquals(emptyList(), client.pathsOf("3m8", did = importer))
        assertEquals(1, runBlocking { repathPending(db, batch = 1) })
        assertEquals(listOf(pathUri("rush")), client.pathsOf("3m8", did = importer))
        assertEquals(0, runBlocking { db.tx { PathRepaths.selectAll().count() } }, "drained")
        assertEquals(0, runBlocking { repathPending(db) }, "nothing left on the next start")
    }

    @Test
    fun aPathsMembersAreReplacedAndDroppedWithIt() = testApplication {
        application { appView(config, db, verifier) }
        memberPath(listOf("never-indexed", "3m6"), section = listOf("3m7"))
        assertEquals(setOf("rush" to "never-indexed", "rush" to "3m6", "rush" to "3m7"), members().toSet(), "kept before they're indexed")
        memberPath(listOf("3m6"))
        assertEquals(listOf("rush" to "3m6"), members(), "replaced on rewrite")
        commit(importer, Nsid.FEED_PATH, "rush", null)
        assertEquals(emptyList(), members(), "dropped with the path")
    }

    @Test
    fun newFeaturesRepathSegments() = testApplication {
        application { appView(config, db, verifier) }
        featuredPath("rush", rush, emptyList())
        featuredSegment("3kg", gasLine, listOf("us-ut-draper:TC_41"))
        assertEquals(emptyList(), client.pathsOf("3kg", did = importer))
        featuredPath("rush", rush, listOf("us-ut-draper:TC_41"))
        assertEquals(listOf(pathUri("rush")), client.pathsOf("3kg", did = importer), "the path now names it")
        featuredSegment("3kg", gasLine, emptyList())
        assertEquals(emptyList(), client.pathsOf("3kg", did = importer), "the segment no longer names it")
    }
}
