package io.github.solcott.activitytracker.appview.loadtest

import io.github.solcott.activitytracker.appview.api.LabelSources
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.db.InboxItemsBackfill
import io.github.solcott.activitytracker.appview.db.InboxReactionsBackfill
import io.github.solcott.activitytracker.appview.index.HandleLookup
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.appview.segments.rebuildBoardEfforts
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import java.sql.Connection
import java.util.Locale
import javax.sql.DataSource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.flywaydb.core.Flyway
import org.flywaydb.core.api.configuration.Configuration
import org.flywaydb.core.api.migration.Context
import org.flywaydb.core.api.migration.JavaMigration
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * Fills a throwaway PostgreSQL with the load harness's data: drops its schema, applies the real Flyway migrations, then runs the set-based
 * SQL in `resources/loadtest` and indexes what's easier to get right through the real [Indexer] (segments, with their cells, boxes and
 * statuses; posts, with their quote chains).
 */
class Seeder(
    private val config: LoadTestConfig,
    private val dataSource: DataSource,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val now = Clock.System.now().toEpochMilliseconds()
    private val random = Random(SEED)

    fun seed() {
        val started = System.nanoTime()
        dataSource.connection.use { connection ->
            connection.autoCommit = true
            connection.createStatement().use { it.execute("DROP SCHEMA public CASCADE; CREATE SCHEMA public") }
            DatabaseFactory.migrate(dataSource)
            connection.createStatement().use { it.execute("SELECT setseed(0.42)") }
            runSql(connection, "seed-base.sql")
            val db = Database.connect(dataSource)
            val indexer = Indexer(db, HandleLookup { did -> handleOf(did) }, segmentImporter = Did(IMPORTER))
            step("segments (indexed)") { indexSegments(indexer) }
            runSql(connection, "seed-efforts.sql")
            step("posts (indexed)") { indexPosts(indexer) }
            step("board efforts (rebuild)") {
                LabelSources.trusted = listOf(LABELER)
                transaction(db) { rebuildBoardEfforts() }
            }
            step("inbox items (backfill)") { backfill(InboxItemsBackfill, connection) }
            runSql(connection, "seed-liked.sql")
            step("inbox reactions (backfill)") { backfill(InboxReactionsBackfill, connection) }
            runSql(connection, "seed-final.sql")
        }
        println("Seeded in %.1f s".format(Locale.ROOT, (System.nanoTime() - started) / NANOS_PER_SECOND))
    }

    /**
     * The Inbox rows of every comment above, as V140 writes them over an index from before the table, or of every like, quote and follow,
     * as V145 does; its time is what a deploy waits for.
     */
    private fun backfill(migration: JavaMigration, connection: Connection) =
        migration.migrate(
            object : Context {
                override fun getConfiguration(): Configuration = Flyway.configure()

                override fun getConnection(): Connection = connection
            },
        )

    private fun runSql(connection: Connection, resource: String) {
        val text = requireNotNull(javaClass.getResource("/loadtest/$resource")) { "no $resource" }.readText()
        val values =
            mapOf(
                "NOW" to now.toString(),
                "ATHLETES" to config.athletes.toString(),
                "ACTIVITIES" to config.activities.toString(),
                "LIKES" to config.likes.toString(),
                "COMMENTS" to config.comments.toString(),
                "EFFORTS" to config.efforts.toString(),
                "POSTS" to config.posts.toString(),
                "BLOCKS" to config.blocks.toString(),
                "MUTES" to config.mutes.toString(),
                "LABELER" to LABELER,
                "INBOX_REFUSED" to INBOX_REFUSED,
                "INBOX_UNREADABLE" to INBOX_UNREADABLE,
                "INBOX_TEXTS" to INBOX_TEXTS,
                "INBOX_CLUBS" to INBOX_CLUBS,
                "INBOX_LIKED" to INBOX_LIKED,
            )
        val filled = values.entries.fold(text) { sql, (key, value) -> sql.replace("{{$key}}", value) }
        for (part in filled.split(STEP_MARKER).drop(1)) {
            val name = part.substringBefore('\n').trim()
            val sql = part.substringAfter('\n')
            step(name) { connection.createStatement().use { it.execute(sql) } }
        }
    }

    private fun step(name: String, block: () -> Unit) {
        val started = System.nanoTime()
        block()
        println("  %-28s %7.1f s".format(Locale.ROOT, name, (System.nanoTime() - started) / NANOS_PER_SECOND))
    }

    /**
     * The segment importer's run and ride segments (so they start active, as its trails do): half in a city-sized cluster, the rest over a
     * 3° square around it, each a gently bending line of 0.8 to 4 km. Indexed [INDEX_PARALLELISM] at a time (the indexer locks per URI),
     * since each takes tens of milliseconds.
     */
    private fun indexSegments(indexer: Indexer) = runBlocking {
        val records = (0 until config.segments).map { n -> n to segmentRecord(n) }
        val lanes = Semaphore(INDEX_PARALLELISM)
        records
            .map { (n, record) ->
                launch(io) {
                    lanes.withPermit { indexer.handle(commit(IMPORTER, Nsid.FEED_SEGMENT, "seg$n", record)) }
                }
            }
            .joinAll()
    }

    private fun segmentRecord(n: Int): String {
        val span = if (n % 2 == 0) CITY_SPAN_DEGREES else REGION_SPAN_DEGREES
        val start = GeoPoint(CENTER.lat + (random.nextDouble() - HALF) * span, CENTER.lng + (random.nextDouble() - HALF) * span)
        val sport = if (random.nextDouble() < RUN_SHARE) "run" else "ride"
        val length = MIN_SEGMENT_M + random.nextDouble() * (MAX_SEGMENT_M - MIN_SEGMENT_M)
        return buildJsonObject {
            put("name", "Segment $n")
            put("sport", sport)
            put("line", SegmentGeometry.encodePolyline(bendingLine(start, length)))
            put("source", "osm")
            put("license", "ODbL-1.0")
            put("createdAt", Instant.fromEpochMilliseconds(now - YEAR_MS).toString())
        }
            .toString()
    }

    private fun bendingLine(start: GeoPoint, lengthM: Double): List<GeoPoint> {
        var heading = random.nextDouble() * 2 * PI
        var point = start
        val steps = LINE_POINTS - 1
        return buildList {
            add(point)
            repeat(steps) {
                heading += (random.nextDouble() - HALF) * BEND_RADIANS
                val stepM = lengthM / steps
                point =
                    GeoPoint(
                        point.lat + stepM * cos(heading) / METERS_PER_DEGREE,
                        point.lng + stepM * sin(heading) / (METERS_PER_DEGREE * cos(point.lat * PI / HALF_TURN_DEGREES)),
                    )
                add(point)
            }
        }
    }

    /**
     * Posts by athletes skewed toward the popular: a fifth share a name proposal of their own, the rest quote an earlier post; one in ten
     * is in the author's followers space.
     */
    private fun indexPosts(indexer: Indexer) = runBlocking {
        val uris = mutableListOf<String>()
        repeat(config.posts) { n ->
            val author = didOf(1 + (config.athletes * random.nextDouble().pow(AUTHOR_SKEW)).toInt())
            val rkey = "3lpost" + n.toString().padStart(POST_RKEY_DIGITS, '0').map { POST_ALPHABET[it.digitToInt()] }.joinToString("")
            val createdAt = Instant.fromEpochMilliseconds(now - (random.nextDouble() * POST_DAYS.days.inWholeMilliseconds).toLong())
            val embed =
                if (uris.isEmpty() || n % PROPOSAL_EVERY == 0) {
                    """{"${'$'}type":"${Nsid.FEED_POST}#proposal","proposal":"at://$author/${Nsid.FEED_SEGMENT_NAME_PROPOSAL}/$rkey"}"""
                } else {
                    val quoted = uris[random.nextInt(uris.size)]
                    """{"${'$'}type":"${Nsid.FEED_POST}#quote","subject":{"uri":"$quoted","cid":"bafyreiloadtestpost"}}"""
                }
            val record = """{"embed":$embed,"text":"Post $n about the trails","createdAt":"$createdAt"}"""
            if (n % FOLLOWERS_POST_EVERY == 0) {
                val space = SpaceUri.of(Did(author), Nsid.SPACE_ATHLETE, AthleteSpace.FOLLOWERS)
                indexer.spaceWrite(space, Nsid.FEED_POST, rkey, "bafyreiloadtestpost", AtJson.parseToJsonElement(record).jsonObject)
            } else {
                indexer.handle(commit(author, Nsid.FEED_POST, rkey, record))
                uris += "at://$author/${Nsid.FEED_POST}/$rkey"
            }
        }
    }

    private fun commit(did: String, collection: String, rkey: String, record: String) =
        JetstreamEvent.Commit(
            did = did,
            time = Instant.fromEpochMilliseconds(now).toString(),
            operation = "create",
            collection = collection,
            rkey = rkey,
            record = AtJson.parseToJsonElement(record).jsonObject,
            cid = "bafyreiloadtest$rkey",
        )

    companion object {
        /** The segment importer's account, whose segments start active. */
        const val IMPORTER = "did:plc:ltimporter"

        /** An athlete with 50,000 mentions their policy refuses, since they and most writers aren't mutuals. */
        val INBOX_REFUSED = didOf(4_001)

        /** An athlete who takes mentions from everyone, with as many as there are on activities that aren't public. */
        val INBOX_UNREADABLE = didOf(4_002)

        /** An athlete who takes mentions from everyone, with 50,000: half in comments, half in descriptions and posts. */
        val INBOX_TEXTS = didOf(4_003)

        /** An athlete in twenty clubs whose threads mention them 50,000 times. */
        val INBOX_CLUBS = didOf(4_004)

        /** An athlete with 50,000 likes on 501 public rides, 3,000 of them on one. */
        val INBOX_LIKED = didOf(4_005)

        /** The labeler the harness trusts, as production trusts its configured one. */
        const val LABELER = "did:plc:ltlabeler"

        /** Where the segments are: the city cluster's centre. */
        val CENTER = GeoPoint(47.37, 8.54)
        const val CITY_SPAN_DEGREES = 0.3
        const val REGION_SPAN_DEGREES = 3.0

        /** Athlete `i`'s DID, as `pg_temp.did` makes it in the SQL. */
        fun didOf(i: Int) = "did:plc:lt" + i.toString().padStart(DID_DIGITS, '0').map { 'a' + it.digitToInt() }.joinToString("")

        /** The handle of the athlete whose DID is [did] ([didOf]). */
        fun handleOf(did: Did) =
            did.value.removePrefix("did:plc:lt").map { it - 'a' }.joinToString("").trimStart('0').let { "athlete$it.loadtest.test" }

        /** The first club's DID, as the SQL makes it. */
        const val FIRST_CLUB = "did:plc:ltcluba"

        private const val STEP_MARKER = "-- step:"
        private const val SEED = 42
        private const val NANOS_PER_SECOND = 1e9
        private const val HALF = 0.5
        private const val RUN_SHARE = 0.55
        private const val MIN_SEGMENT_M = 800.0
        private const val MAX_SEGMENT_M = 4000.0
        private const val LINE_POINTS = 8
        private const val BEND_RADIANS = 0.6
        private const val METERS_PER_DEGREE = 111_195.0
        private const val HALF_TURN_DEGREES = 180.0
        private const val YEAR_MS = 365L * 86_400_000L
        private const val AUTHOR_SKEW = 1.5
        private const val POST_RKEY_DIGITS = 7
        private const val POST_ALPHABET = "234567abcd"
        private const val POST_DAYS = 365
        private const val PROPOSAL_EVERY = 5
        private const val FOLLOWERS_POST_EVERY = 10
        private const val DID_DIGITS = 6
        private const val INDEX_PARALLELISM = 8
    }
}
