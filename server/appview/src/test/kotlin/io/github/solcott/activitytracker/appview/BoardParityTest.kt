package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.api.boardWindow
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.BoardPeriod
import io.github.solcott.activitytracker.lexicon.app.EffortView
import io.github.solcott.activitytracker.lexicon.app.GetActivitySegments
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetSegmentMayors
import io.github.solcott.activitytracker.lexicon.app.LeaderboardAgeGroup
import io.github.solcott.activitytracker.lexicon.app.LeaderboardEntry
import io.github.solcott.activitytracker.lexicon.app.LeaderboardGender
import io.github.solcott.activitytracker.lexicon.app.MayorEntry
import io.github.solcott.activitytracker.lexicon.app.SegmentBoard
import io.ktor.client.HttpClient
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * Every board reader against a model of the oracle (dev/appview-read-path, task 3.1): for every viewer, `getSegmentLeaderboard` and
 * `getSegmentMayors` over every period, both scopes, each board type and bracket filters, walked page by page, `getActivitySegments`' ranks
 * and the Trail page's leaders must be what a plain Kotlin model computes from [oracle]'s rows, today's board predicate over the source
 * tables. The readers now read `segment_board_efforts`, so this is the check that the table changed none of their answers.
 *
 * The model restates the boards' rules (segments/segment-leaderboards, segments/segment-mayors): a leaderboard ranks each athlete's fastest
 * effort, earliest of equal times, with competition ranks, pages in (best, athlete) order and sorts each page by rank and date; Mayors
 * count efforts, most first, then the date and time the count was reached, then the first effort, then the athlete, ranks unshared; an
 * activity's best effort carries its rank when in the top [TOP_RANKS] of its own all-time board.
 */
class BoardParityTest : BoardFixture() {
    /** Each viewer's effective follows, from [BoardFixture]'s graph: dave's follow of erin waits for her approval, so it doesn't count. */
    private val follows =
        mapOf(alice to setOf(carol), bob to setOf(alice), carol to setOf(alice), erin to setOf(frank), frank to setOf(erin))

    /** The brackets athletes chose (segments/leaderboard-brackets): age group and gender. */
    private val brackets =
        mapOf(
            alice to (LeaderboardAgeGroup.FROM_25 to LeaderboardGender.FEMALE),
            bob to (LeaderboardAgeGroup.FROM_25 to LeaderboardGender.MALE),
            erin to (LeaderboardAgeGroup.FROM_35 to LeaderboardGender.FEMALE),
            frank to (LeaderboardAgeGroup.FROM_25 to LeaderboardGender.FEMALE),
        )

    private val periods =
        listOf(
            BoardPeriod.ALL_TIME,
            BoardPeriod.TODAY,
            BoardPeriod.THIS_MONTH,
            BoardPeriod.LAST_MONTH,
            BoardPeriod.LAST_90_DAYS,
            BoardPeriod.THIS_YEAR,
            BoardPeriod.LAST_YEAR,
        )

    /** A board's filters: [period], the following [scope] when set, a requested [board] type, and bracket filters (query name to value). */
    private data class Filters(
        val period: String,
        val scope: String? = null,
        val board: String? = null,
        val brackets: Map<String, String> = emptyMap(),
    ) {
        fun params(): Map<String, String> =
            mapOf("period" to period) + listOfNotNull(scope?.let { "scope" to it }, board?.let { "board" to it }) + brackets
    }

    /** Every combination a viewer asks for: each period, scope and board type, and two bracket filters over all time. */
    private fun filtersFor(viewer: String?): List<Filters> {
        val scopes = listOfNotNull(null, viewer?.let { "following" })
        val boards = listOf(null, "ride", SegmentBoard.E_BIKE, "run")
        val plain = periods.flatMap { period -> scopes.flatMap { scope -> boards.map { Filters(period, scope, it) } } }
        val bracketed =
            listOf(
                    mapOf("gender" to LeaderboardGender.FEMALE),
                    mapOf("ageGroup" to LeaderboardAgeGroup.FROM_25, "gender" to LeaderboardGender.FEMALE),
                )
                .flatMap { b -> scopes.map { Filters(BoardPeriod.ALL_TIME, it, brackets = b) } }
        return plain + bracketed
    }

    /** Small pages over the busiest windows, so paging is exercised where the boards are longest. */
    private fun limitOf(filters: Filters) = if (filters.period == BoardPeriod.ALL_TIME || filters.period == BoardPeriod.THIS_YEAR) 2 else 50

    private suspend fun ApplicationTestBuilder.start() {
        application { appView(config, db, verifier) }
        startApplication()
        // The app trusts its configured labelers (none) when it starts; the fixture's labeler is trusted again for the seeded labels.
        LabelSources.trusted = listOf(labeler)
    }

    private fun seedWithBrackets() {
        seed()
        trail()
        for ((did, choice) in brackets) {
            spaceWrite(
                self(did),
                Nsid.ACTOR_LEADERBOARD_BRACKETS,
                "self",
                """{"${'$'}type":"${Nsid.ACTOR_LEADERBOARD_BRACKETS}","ageGroup":"${choice.first}","gender":"${choice.second}",""" +
                    """"updatedAt":"2026-10-22T12:00:00Z"}""",
            )
        }
    }

    /** A trail along the segment's line, so it's listed on the trail's page with its leaders. */
    private fun trail() =
        commit(
            importer,
            Nsid.FEED_PATH,
            "anns",
            """{"name":"Ann's","kind":"trail","lines":["${lineOf(straight)}"],"source":"osm","license":"ODbL-1.0",""" +
                """"createdAt":"2026-10-01T00:00:00Z"}""",
        )

    private val segment
        get() = segmentUri("3ks", carol)

    /** [oracle]'s rows for each viewer, read once. */
    private fun oracleRows(): Map<Did?, Set<Row>> = transaction(db) { viewers.associateWith { oracle(it, viewerSets = false) } }

    // The model.

    /** The board [Filters.board] asks for, or else the busiest the viewer sees, and the types listed: the boards' own rules. */
    private fun boardsOf(rows: Set<Row>, requested: String?): Pair<String?, List<String>> {
        val listed =
            rows
                .groupingBy { it.board }
                .eachCount()
                .filterKeys { it in SegmentBoard.all }
                .entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .map { it.key }
        return (requested ?: listed.firstOrNull()) to (if (requested == null || requested in listed) listed else listed + requested)
    }

    /** The rows on [board] under [filters] for [viewer]: its window, scope and brackets. */
    private fun onBoard(rows: Set<Row>, viewer: String?, board: String, filters: Filters): List<Row> {
        val window = boardWindow(filters.period, today)
        return rows.filter { row ->
            row.board == board &&
                (window.since == null || row.on >= window.since) &&
                (window.until == null || row.on < window.until) &&
                (filters.scope == null || row.author == viewer || row.author in follows[viewer].orEmpty()) &&
                filters.brackets.all { (key, value) ->
                    val chosen = brackets[row.author] ?: return@all false
                    value == if (key == "ageGroup") chosen.first else chosen.second
                }
        }
    }

    /** A leaderboard entry as compared: rank, athlete, the effort shown, its time and date. */
    private data class Placed(val rank: Int, val athlete: String, val effort: String, val elapsed: Long, val on: String)

    /** Each athlete's earliest fastest effort with its competition rank, in (best, athlete) order. */
    private fun leaderboard(rows: List<Row>): List<Placed> {
        val bests = rows.groupBy { it.author }.values.map { it.minWith(compareBy({ r -> r.elapsed }, { r -> r.on }, { r -> r.id })) }
        val ordered = bests.sortedWith(compareBy({ it.elapsed }, { it.author }))
        return ordered.map { best -> Placed(1 + ordered.count { it.elapsed < best.elapsed }, best.author, best.id, best.elapsed, best.on) }
    }

    /** A leaderboard's pages as served: [limit] places in board order, each page sorted by rank, then date. */
    private fun pagesOf(places: List<Placed>, limit: Int): List<List<Placed>> =
        places.chunked(limit).map { page -> page.sortedWith(compareBy({ it.rank }, { it.on })) }

    /** A Mayors entry as compared. */
    private data class Mayor(val rank: Int, val athlete: String, val efforts: Int, val reachedOn: String)

    /** Most efforts first, then the date and time each count was reached, then the first effort, then the athlete; ranks unshared. */
    private fun mayors(rows: List<Row>): List<Mayor> =
        rows
            .groupBy { it.author }
            .map { (athlete, efforts) ->
                MayorPlace(athlete, efforts.size, efforts.maxOf { it.on }, efforts.maxOf { it.at }, efforts.minOf { it.at })
            }
            .sortedWith(
                compareByDescending<MayorPlace> { it.count }
                    .thenBy { it.reached }
                    .thenBy { it.reachedAt }
                    .thenBy { it.firstAt }
                    .thenBy { it.athlete },
            )
            .mapIndexed { i, place -> Mayor(i + 1, place.athlete, place.count, place.reached) }

    private data class MayorPlace(val athlete: String, val count: Int, val reached: String, val reachedAt: Long, val firstAt: Long)

    // The served side.

    private fun LeaderboardEntry.placed() = Placed(rank, athlete.did.value, effortId(effort), effort.elapsed, effort.startedOn)

    private fun MayorEntry.mayor() = Mayor(rank, athlete.did.value, efforts, reachedOn)

    private fun effortId(effort: EffortView) = "${effort.activity.value} ${effort.segment.uri.value} ${effort.startOffset}"

    /** Every page of a board, following its cursors from the first. */
    private suspend fun <T> walk(read: suspend (cursor: String?) -> Pair<List<T>, String?>): List<List<T>> {
        val pages = mutableListOf<List<T>>()
        var cursor: String? = null
        do {
            val (page, next) = read(cursor)
            pages += page
            cursor = next
            assertTrue(pages.size <= MAX_PAGES, "a board that never ends")
        } while (cursor != null)
        return pages.filter { it.isNotEmpty() }
    }

    @Test
    fun leaderboardsAreTheModelsForEveryViewerAndFilter() = testApplication {
        start()
        seedWithBrackets()
        for ((viewer, rows) in oracleRows()) {
            val did = viewer?.value
            for (filters in filtersFor(did)) {
                val context = "$did ${filters.params()}"
                val (served, boards) = boardsOf(rows, filters.board)
                val limit = limitOf(filters)
                val first = client.leaderboard(did, filters.params() + ("limit" to "$limit"))
                assertEquals(served, first.board, context)
                assertEquals(boards, first.boards, context)
                val places = served?.let { leaderboard(onBoard(rows, did, it, filters)) }.orEmpty()
                val pages = walk { cursor ->
                    val page =
                        client.leaderboard(did, filters.params() + ("limit" to "$limit") + listOfNotNull(cursor?.let { "cursor" to it }))
                    assertEquals(places.find { it.athlete == did }, page.viewer?.placed(), "the viewer's entry, $context")
                    page.entries.map { it.placed() } to page.cursor
                }
                assertEquals(pagesOf(places, limit), pages, context)
            }
        }
    }

    @Test
    fun mayorsAreTheModelsForEveryViewerAndFilter() = testApplication {
        start()
        seedWithBrackets()
        for ((viewer, rows) in oracleRows()) {
            val did = viewer?.value
            for (filters in filtersFor(did)) {
                val context = "$did ${filters.params()}"
                val (served, boards) = boardsOf(rows, filters.board)
                val limit = limitOf(filters)
                val first = client.mayors(did, filters.params() + ("limit" to "$limit"))
                assertEquals(served, first.board, context)
                assertEquals(boards, first.boards, context)
                val board = served?.let { mayors(onBoard(rows, did, it, filters)) }.orEmpty()
                val pages = walk { cursor ->
                    val page = client.mayors(did, filters.params() + ("limit" to "$limit") + listOfNotNull(cursor?.let { "cursor" to it }))
                    assertEquals(board.find { it.athlete == did }, page.viewer?.mayor(), "the viewer's entry, $context")
                    page.entries.map { it.mayor() } to page.cursor
                }
                assertEquals(board.chunked(limit), pages, context)
            }
        }
    }

    @Test
    fun activityRanksAreTheModelsForEveryViewer() = testApplication {
        start()
        seedWithBrackets()
        val activities =
            tierPairs.mapIndexed { i, (author, _, _) -> activityUri("3k${i + 1}", author) } +
                listOf("3kb1" to bob, "3kb2" to bob, "3kc1" to carol, "3kc2" to carol, "3kf1" to frank, "3kf2" to frank).map { (rkey, did)
                    ->
                    activityUri(rkey, did)
                }
        var ranked = 0
        for ((viewer, rows) in oracleRows()) {
            val did = viewer?.value
            // An effort is ranked when it is on its board and as fast as its athlete's best there: their place, if in the top ten.
            val places = rows.groupBy { it.board }.mapValues { (_, board) -> leaderboard(board).associateBy { it.athlete } }
            val ranks = rows.associate { row ->
                row.id to places.getValue(row.board).getValue(row.author).takeIf { it.elapsed == row.elapsed }?.rank
            }
            for (activity in activities) {
                val response = client.xrpc(GetActivitySegments.method, mapOf("activity" to activity), did)
                val body = response.bodyAsText()
                // An activity the viewer can't see is `NotFound` (an XRPC error, so a 400).
                if (response.status == HttpStatusCode.BadRequest && "\"NotFound\"" in body) continue
                assertEquals(HttpStatusCode.OK, response.status, body)
                for (effort in AtJson.decodeFromString(GetActivitySegments.method.output, body).efforts) {
                    val id = effortId(effort)
                    val expected = ranks[id]?.takeIf { it <= TOP_RANKS }
                    assertEquals(expected, effort.rank, "$did on $activity")
                    if (expected != null) ranked++
                }
            }
        }
        assertTrue(ranked > 0, "some efforts are ranked")
    }

    @Test
    fun aTrailsLeadersAreTheModelsForEveryViewer() = testApplication {
        start()
        seedWithBrackets()
        for ((viewer, rows) in oracleRows()) {
            val did = viewer?.value
            val leader =
                client.xrpcOk(GetPath.method, mapOf("uri" to "at://$importer/${Nsid.FEED_PATH}/anns"), did).leaders.find {
                    it.segment.value == segment
                }
            val served = boardsOf(rows, requested = null).first
            if (served == null) {
                assertEquals(null, leader, "no board to $did")
                continue
            }
            val places = leaderboard(onBoard(rows, did, served, Filters(BoardPeriod.ALL_TIME)))
            assertEquals(served, leader?.board, "to $did")
            assertEquals(places.first(), leader?.leader?.placed(), "the leader to $did")
            assertEquals(places.find { it.athlete == did }, leader?.viewer?.placed(), "the viewer's place to $did")
        }
    }

    private suspend fun HttpClient.leaderboard(viewer: String?, params: Map<String, String>) =
        xrpcOk(GetSegmentLeaderboard.method, mapOf("segment" to segment) + params, viewer)

    private suspend fun HttpClient.mayors(viewer: String?, params: Map<String, String>) =
        xrpcOk(GetSegmentMayors.method, mapOf("segment" to segment) + params, viewer)

    private companion object {
        /** The ranks `getActivitySegments` shows: the top 10. */
        const val TOP_RANKS = 10

        /** More pages than any board here could have. */
        const val MAX_PAGES = 50
    }
}
