package io.github.solcott.activitytracker.appview.loadtest

import io.github.solcott.activitytracker.appview.AppViewConfig
import io.github.solcott.activitytracker.appview.TestAccountKey
import io.github.solcott.activitytracker.appview.appView
import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.ClientFeatures
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActivitySegments
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetClubFeed
import io.github.solcott.activitytracker.lexicon.app.GetClubLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetClubStats
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetFollowers
import io.github.solcott.activitytracker.lexicon.app.GetFollows
import io.github.solcott.activitytracker.lexicon.app.GetLikes
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLeaderboard
import io.github.solcott.activitytracker.lexicon.app.GetSegmentMayors
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.SearchActors
import io.github.solcott.activitytracker.lexicon.app.SearchSegments
import io.github.solcott.activitytracker.lexicon.atproto.ManagedSpace
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.TestApplication
import java.io.File
import java.util.Locale
import javax.sql.DataSource
import kotlin.math.ceil
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * Times the AppView's read routes against the seeded database: the real `appView` module in Ktor's test host, a real [ServiceAuthVerifier]
 * over one test key every DID shares (tokens are made before timing), and [StatementLog] capturing each statement. Each read runs
 * [LoadTestConfig.warmup] times untimed, then [LoadTestConfig.runs] times; the slowest statements are then explained.
 */
class Harness(private val config: LoadTestConfig, private val dataSource: DataSource) {
    private val key = TestAccountKey()
    private val appConfig = AppViewConfig.fromEnv(mapOf("LABELER_DID" to Seeder.LABELER, "SEGMENT_IMPORTER_DID" to Seeder.IMPORTER))
    private val verifier = ServiceAuthVerifier(appConfig.serviceDid, keys = { key.multibase })

    /** One read as one viewer: its route, query, who signs the token ([issuer] for the managing-app callout) and its app's features. */
    data class Read(
        val name: String,
        val viewer: String,
        val nsid: String,
        val query: Map<String, String>,
        val did: String? = null,
        val audience: String? = null,
        val features: String? = null,
    )

    data class Result(
        val read: Read,
        val p50: Double,
        val p95: Double,
        val statements: Int,
        val sqlMs: Double,
        val rows: String,
        val slowest: List<Pair<String, Double>>,
        val error: String?,
    )

    fun run() {
        val subjects =
            dataSource.connection.use {
                Subjects.pick(
                    it,
                    heavy = Seeder.didOf(config.athletes - HEAVY_FROM_END),
                    sparse = Seeder.didOf(config.athletes - SPARSE_FROM_END),
                )
            }
        println(subjects)
        val db = Database.connect(dataSource)
        val app = TestApplication { application { appView(appConfig, db, verifier) } }
        val results = runBlocking {
            app.start()
            val client = app.client
            val reads =
                reads(subjects, client).filter { read ->
                    config.only?.let(read.name::startsWith) != false && config.viewers?.contains(read.viewer) != false
                }
            reads.map { read -> measure(client, read).also { println(line(it)) } }.also { app.stop() }
        }
        report(subjects, results)
    }

    @Suppress("LongMethod", "CyclomaticComplexMethod") // The list of reads is the harness's point.
    private suspend fun reads(s: Subjects, client: HttpClient): List<Read> {
        val p = s.popular
        val timeline = GetTimeline.method.nsid
        suspend fun deepCursor(viewer: String, page: Int = DEEP_PAGE): String? {
            var cursor: String? = null
            repeat(page - 1) { _ ->
                val body = get(client, Read("cursor", viewer, timeline, cursor?.let { mapOf("cursor" to it) }.orEmpty(), viewer))
                cursor = AtJson.parseToJsonElement(body.second).jsonObject["cursor"]?.jsonPrimitive?.content ?: return null
            }
            return cursor
        }
        val city = SearchBox.around(Seeder.CENTER.lat, Seeder.CENTER.lng, Seeder.CITY_SPAN_DEGREES)
        val degree = SearchBox.around(Seeder.CENTER.lat, Seeder.CENTER.lng, 1.0)
        val checkAccess = ManagedSpace.CheckAccess.method.nsid
        fun space(tier: String) = "at:space/$p/${Nsid.SPACE_ATHLETE}/$tier"
        val managing = appConfig.managingAppService
        return buildList {
            add(Read("getTimeline p1", "average", timeline, emptyMap(), s.average))
            add(Read("getTimeline p1", "heavy", timeline, emptyMap(), s.heavy))
            add(Read("getTimeline p1", "follower of popular", timeline, emptyMap(), s.follower))
            deepCursor(s.average)?.let { add(Read("getTimeline p$DEEP_PAGE", "average", timeline, mapOf("cursor" to it), s.average)) }
            deepCursor(s.heavy)?.let { add(Read("getTimeline p$DEEP_PAGE", "heavy", timeline, mapOf("cursor" to it), s.heavy)) }
            // A sparse follower walks far back; an importers' follower meets import cards (timeline-at-scale).
            for ((kind, did) in listOf("sparse" to s.sparse, "importer follower" to s.importerFollower)) {
                add(Read("getTimeline p1", kind, timeline, emptyMap(), did))
                for (page in MIDDLE_PAGES) deepCursor(did, page)?.let {
                    add(Read("getTimeline p$page", kind, timeline, mapOf("cursor" to it), did))
                }
                deepCursor(did)?.let { add(Read("getTimeline p$DEEP_PAGE", kind, timeline, mapOf("cursor" to it), did)) }
            }
            val author = GetAuthorActivities.method.nsid
            add(Read("getAuthorActivities own", "average", author, mapOf("actor" to s.average), s.average))
            add(Read("getAuthorActivities followed", "average", author, mapOf("actor" to s.followedByAverage), s.average))
            add(Read("getAuthorActivities popular", "stranger", author, mapOf("actor" to p), s.stranger))
            add(Read("getAuthorActivities popular", "follower", author, mapOf("actor" to p), s.follower))
            add(Read("getAuthorActivities popular", "mutual", author, mapOf("actor" to p), s.mutual))
            add(Read("getAuthorActivities popular", "logged out", author, mapOf("actor" to p)))
            val activity = GetActivity.method.nsid
            for ((kind, did) in listOf("stranger" to s.stranger, "follower" to s.follower, "mutual" to s.mutual, "logged out" to null)) {
                add(Read("getActivity public+details+gear", kind, activity, mapOf("uri" to s.publicActivity), did))
            }
            add(Read("getActivity followers tier", "follower", activity, mapOf("uri" to s.followersActivity), s.follower))
            val comments = GetComments.method.nsid
            for ((kind, did) in listOf("follower" to s.follower, "stranger" to s.stranger, "logged out" to null)) {
                add(Read("getComments thread page (${s.commentCount})", kind, comments, mapOf("uri" to s.commentedActivity), did))
            }
            val likes = GetLikes.method.nsid
            add(Read("getLikes (${s.likeCount})", "stranger", likes, mapOf("uri" to s.likedActivity), s.stranger))
            add(Read("getLikes (${s.likeCount})", "logged out", likes, mapOf("uri" to s.likedActivity)))
            val profile = GetProfile.method.nsid
            for ((kind, did) in listOf("stranger" to s.stranger, "follower" to s.follower, "logged out" to null)) {
                add(Read("getProfile popular", kind, profile, mapOf("actor" to p), did))
            }
            add(Read("getProfile own", "average", profile, mapOf("actor" to s.average), s.average))
            add(Read("getFollowers popular (${s.popularFollowers})", "stranger", GetFollowers.method.nsid, mapOf("actor" to p), s.stranger))
            add(Read("getFollowers popular (${s.popularFollowers})", "logged out", GetFollowers.method.nsid, mapOf("actor" to p)))
            add(Read("getFollows heavy (${s.heavyFollows})", "average", GetFollows.method.nsid, mapOf("actor" to s.heavy), s.average))
            val board = GetSegmentLeaderboard.method.nsid
            val seg = mapOf("segment" to s.hotSegment)
            add(Read("getSegmentLeaderboard all-time", "logged out", board, seg))
            add(Read("getSegmentLeaderboard all-time", "average", board, seg, s.average))
            add(Read("getSegmentLeaderboard following", "average", board, seg + ("scope" to "following"), s.average))
            add(Read("getSegmentLeaderboard following", "heavy", board, seg + ("scope" to "following"), s.heavy))
            add(Read("getSegmentLeaderboard ageGroup", "average", board, seg + ("ageGroup" to "35-44"), s.average))
            add(Read("getSegmentMayors", "logged out", GetSegmentMayors.method.nsid, seg))
            add(Read("getSegmentMayors", "average", GetSegmentMayors.method.nsid, seg, s.average))
            add(Read("getSegmentMayors following", "heavy", GetSegmentMayors.method.nsid, seg + ("scope" to "following"), s.heavy))
            add(Read("getSegmentLeaderboard thisYear", "average", board, seg + ("period" to "thisYear"), s.average))
            add(Read("searchSegments city box", "logged out", SearchSegments.method.nsid, city))
            add(Read("searchSegments city box", "average", SearchSegments.method.nsid, city, s.average))
            add(Read("searchSegments 1° box", "average", SearchSegments.method.nsid, degree, s.average))
            val activitySegments = GetActivitySegments.method.nsid
            add(Read("getActivitySegments", "author", activitySegments, mapOf("activity" to s.effortActivity), s.effortAuthor))
            add(Read("getActivitySegments", "stranger", activitySegments, mapOf("activity" to s.effortActivity), s.stranger))
            add(Read("getActivitySegments", "logged out", activitySegments, mapOf("activity" to s.effortActivity)))
            val club = mapOf("club" to s.club)
            add(Read("getClubFeed", "member", GetClubFeed.method.nsid, club, s.clubMember))
            add(Read("getClubStats", "member", GetClubStats.method.nsid, club, s.clubMember))
            add(Read("getClubLeaderboard run", "member", GetClubLeaderboard.method.nsid, club + ("sport" to "run"), s.clubMember))
            add(
                Read(
                    "checkAccess followers",
                    "follower",
                    checkAccess,
                    mapOf("space" to space("followers"), "repo" to s.follower),
                    p,
                    managing,
                ),
            )
            add(Read("checkAccess mutuals", "mutual", checkAccess, mapOf("space" to space("mutuals"), "repo" to s.mutual), p, managing))
            add(Read("checkAccess mutuals", "stranger", checkAccess, mapOf("space" to space("mutuals"), "repo" to s.stranger), p, managing))
            val mentions = GetMentionSuggestions.method.nsid
            for ((kind, did) in listOf("average" to s.average, "heavy" to s.heavy)) {
                add(Read("getMentionSuggestions conversation", kind, mentions, mapOf("subject" to s.commentedActivity), did))
                // Every seeded handle starts with it: the most a letter can find.
                add(Read("getMentionSuggestions 'a'", kind, mentions, mapOf("subject" to s.effortActivity, "q" to "a"), did))
                add(
                    Read(
                        "getMentionSuggestions 'athlete12'",
                        kind,
                        mentions,
                        mapOf("subject" to s.effortActivity, "q" to "athlete12"),
                        did,
                    ),
                )
                add(Read("getMentionSuggestions 'se'", kind, mentions, mapOf("subject" to s.effortActivity, "q" to "se"), did))
            }
            val inClub = mapOf("club" to s.club, "clubText" to "thread")
            add(Read("getMentionSuggestions club, nothing typed", "member", mentions, inClub, s.clubMember))
            for (q in listOf("a", "athlete12", "se")) {
                add(Read("getMentionSuggestions club '$q'", "member", mentions, inClub + ("q" to q), s.clubMember))
            }
            add(Read("getThreads", "member", GetThreads.method.nsid, club, s.clubMember))
            add(Read("getComments thread of 50", "member", comments, mapOf("uri" to s.clubThread), s.clubMember))
            // An Inbox of 50,000 rows, nearly all left out by the policy or by the activity they're on, one with as many in comments and
            // other texts, one of clubs' threads, one of likes, and an ordinary one.
            for ((kind, did) in
                listOf(
                    "refused" to Seeder.INBOX_REFUSED,
                    "unreadable" to Seeder.INBOX_UNREADABLE,
                    "texts" to Seeder.INBOX_TEXTS,
                    "clubs" to Seeder.INBOX_CLUBS,
                    "liked" to Seeder.INBOX_LIKED,
                    "average" to s.average,
                    "popular" to p,
                )) {
                val list = Read("listNotifications", kind, ListNotifications.method.nsid, emptyMap(), did)
                val hundred = Read("listNotifications (100)", kind, ListNotifications.method.nsid, mapOf("limit" to "100"), did)
                val count = Read("getUnreadCount", kind, GetUnreadCount.method.nsid, emptyMap(), did)
                // Seen long ago, so every row is a candidate for the count.
                val all = count.copy(name = "getUnreadCount (all)", query = mapOf("seenAt" to "2020-01-01T00:00:00Z"))
                for (read in listOf(list, hundred, count, all)) {
                    add(read.copy(features = ClientFeatures.supported.joinToString(",")))
                    // An app from before mentions in other texts, which reads comments alone.
                    add(read.copy(name = "${read.name}, comments alone"))
                }
            }
            add(Read("searchActors 'athlete12'", "average", SearchActors.method.nsid, mapOf("q" to "athlete12"), s.average))
            add(Read("searchActors 'Athlete 77'", "average", SearchActors.method.nsid, mapOf("q" to "Athlete 77"), s.average))
        }
    }

    private suspend fun get(client: HttpClient, read: Read): Pair<HttpStatusCode, String> {
        val url = "/xrpc/${read.nsid}?" + read.query.entries.joinToString("&") { (k, v) -> "$k=${v.encodeURLParameter()}" }
        val token = read.did?.let { key.serviceJwt(it, read.audience ?: appConfig.serviceDid, read.nsid, expSeconds = TOKEN_SECONDS) }
        val response =
            client.get(url) {
                token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
                read.features?.let { header(ClientFeatures.HEADER, it) }
            }
        return response.status to response.bodyAsText()
    }

    private suspend fun measure(client: HttpClient, read: Read): Result {
        val first = get(client, read)
        saveBody(read, first.second)
        if (first.first != HttpStatusCode.OK) {
            return Result(read, 0.0, 0.0, 0, 0.0, "", emptyList(), "${first.first.value} ${first.second.take(ERROR_CHARS)}")
        }
        repeat(config.warmup) { get(client, read) }
        val timings = mutableListOf<Double>()
        val runs = mutableListOf<List<StatementLog.Executed>>()
        repeat(config.runs) {
            val (millis, statements) =
                StatementLog.capture {
                    val started = System.nanoTime()
                    get(client, read)
                    (System.nanoTime() - started) / NANOS_PER_MS
                }
            timings += millis
            runs += statements
        }
        // Statements by position, each at its median time over the runs (a read runs the same statements every time).
        val count = runs.map { it.size }.sorted()[runs.size / 2]
        val sameShape = runs.filter { it.size == count }
        val medians =
            (0 until count).map { i ->
                sameShape.first()[i].sql to median(sameShape.map { it[i].nanos / NANOS_PER_MS })
            }
        return Result(
            read = read,
            p50 = percentile(timings, P50),
            p95 = percentile(timings, P95),
            statements = count,
            sqlMs = median(runs.map { run -> run.sumOf { it.nanos } / NANOS_PER_MS }),
            rows = summary(read, first.second),
            slowest = medians.sortedByDescending { it.second }.take(SLOWEST_KEPT),
            error = null,
        )
    }

    /** Keeps each read's first response body, so two runs on one seed can be compared (`diff -r <out>/bodies <out2>/bodies`). */
    private fun saveBody(read: Read, body: String) {
        val name = "${read.name}-${read.viewer}".replace(Regex("[^A-Za-z0-9._-]+"), "_")
        File(File(config.outDir, "bodies").apply { mkdirs() }, "$name.json").writeText(body)
    }

    /** How many items the response held, so a fast read that returned nothing stands out. */
    private fun summary(read: Read, body: String): String {
        val json = AtJson.parseToJsonElement(body).jsonObject
        val lists = json.entries.mapNotNull { (k, v) -> (v as? JsonArray)?.let { "$k=${it.size}" } }
        return lists
            .joinToString(" ")
            .ifEmpty {
                json.entries.take(SUMMARY_KEYS).joinToString(",") { (k, v) -> if (v is JsonPrimitive) "$k=${v.content}" else k }
            }
            .ifEmpty { read.nsid }
    }

    private fun line(r: Result) =
        r.error?.let { "%-44s %-20s ERROR %s".format(Locale.ROOT, r.read.name, r.read.viewer, it) }
            ?: "%-44s %-20s p50 %7.1f  p95 %7.1f  stmts %3d  sql %7.1f  %s"
                .format(
                    Locale.ROOT,
                    r.read.name,
                    r.read.viewer,
                    r.p50,
                    r.p95,
                    r.statements,
                    r.sqlMs,
                    r.rows,
                )

    private fun report(subjects: Subjects, results: List<Result>) {
        val out = File(config.outDir).apply { mkdirs() }
        val plans = File(out, "plans").apply { mkdirs() }
        File(out, "results.md")
            .writeText(
                buildString {
                    appendLine("Subjects: $subjects")
                    appendLine()
                    appendLine("| Read | Viewer | p50 ms | p95 ms | Statements | SQL ms (median) | Slowest statement ms | Response |")
                    appendLine("|---|---|---:|---:|---:|---:|---:|---|")
                    for (r in results) {
                        if (r.error != null) {
                            appendLine("| ${r.read.name} | ${r.read.viewer} | error | | | | | ${r.error} |")
                        } else {
                            appendLine(
                                "| ${r.read.name} | ${r.read.viewer} | %.1f | %.1f | ${r.statements} | %.1f | %.1f | ${r.rows} |"
                                    .format(
                                        Locale.ROOT,
                                        r.p50,
                                        r.p95,
                                        r.sqlMs,
                                        r.slowest.firstOrNull()?.second ?: 0.0,
                                    ),
                            )
                        }
                    }
                },
            )
        File(out, "statements.txt")
            .writeText(
                results.joinToString("\n\n") { r ->
                    "== ${r.read.name} / ${r.read.viewer}: ${r.statements} statements\n" +
                        r.slowest.joinToString("\n") { (sql, ms) -> "%8.2f ms  %s".format(Locale.ROOT, ms, sql.take(STATEMENT_CHARS)) }
                },
            )
        // Explain the slowest statement of each read, and every statement over the threshold, once per distinct SQL.
        val toExplain =
            results
                .flatMap { r ->
                    r.slowest.mapIndexedNotNull { i, s -> s.takeIf { i == 0 || it.second >= EXPLAIN_OVER_MS }?.let { r to it } }
                }
                .distinctBy { it.second.first }
                .filter { it.second.second >= EXPLAIN_MIN_MS }
        dataSource.connection.use { connection ->
            toExplain.forEachIndexed { i, (r, statement) ->
                val plan = runCatching {
                    connection.createStatement().use { st ->
                        st.executeQuery("EXPLAIN (ANALYZE, BUFFERS) ${statement.first}").use { rs ->
                            buildList { while (rs.next()) add(rs.getString(1)) }.joinToString("\n")
                        }
                    }
                }
                    .getOrElse { "EXPLAIN failed: ${it.message}" }
                val name = "%02d-%s-%s".format(Locale.ROOT, i, r.read.name, r.read.viewer).replace(Regex("[^A-Za-z0-9-]+"), "_")
                File(plans, "$name.txt")
                    .writeText("-- %.2f ms median\n%s\n\n%s\n".format(Locale.ROOT, statement.second, statement.first, plan))
            }
        }
        println("Wrote ${out.path}/results.md, statements.txt and ${toExplain.size} plans")
    }

    /** A search box of [span] degrees around a point, in the lexicon's e7 integers. */
    private object SearchBox {
        fun around(lat: Double, lng: Double, span: Double): Map<String, String> {
            fun e7(d: Double) = (d * E7).toLong().toString()
            val half = span / 2
            return mapOf("minLat" to e7(lat - half), "minLng" to e7(lng - half), "maxLat" to e7(lat + half), "maxLng" to e7(lng + half))
        }
    }

    private companion object {
        const val HEAVY_FROM_END = 999

        /** One of the sparse followers the seed makes (`seed-base.sql`, follow graph). */
        const val SPARSE_FROM_END = 975
        const val DEEP_PAGE = 11

        /**
         * Pages between the first and [DEEP_PAGE] timed for the viewers whose faster timeline read depends on depth (timeline-at-scale D5).
         */
        val MIDDLE_PAGES = listOf(2, 6)
        const val TOKEN_SECONDS = 3600L
        const val NANOS_PER_MS = 1e6
        const val P50 = 0.50
        const val P95 = 0.95
        const val SLOWEST_KEPT = 8
        const val ERROR_CHARS = 300
        const val SUMMARY_KEYS = 4
        const val STATEMENT_CHARS = 4000
        const val EXPLAIN_OVER_MS = 5.0
        const val EXPLAIN_MIN_MS = 1.0
        const val E7 = 1e7

        fun median(values: List<Double>) = percentile(values, P50)

        fun percentile(values: List<Double>, p: Double): Double {
            val sorted = values.sorted()
            return sorted[(ceil(p * sorted.size).toInt() - 1).coerceIn(0, sorted.size - 1)]
        }
    }
}
