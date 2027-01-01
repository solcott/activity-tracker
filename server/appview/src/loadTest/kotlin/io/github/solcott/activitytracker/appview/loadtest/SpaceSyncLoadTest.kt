package io.github.solcott.activitytracker.appview.loadtest

import io.github.solcott.activitytracker.appview.FakeSpacesPds
import io.github.solcott.activitytracker.appview.MutableClock
import io.github.solcott.activitytracker.appview.TEST_SIGNING_KEY
import io.github.solcott.activitytracker.appview.auth.AppViewSigningKey
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.db.SpaceSync
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.HandleLookup
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.sync.SpaceSyncer
import io.github.solcott.activitytracker.appview.sync.SyncRegistrations
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.space.SignedDelegationTokens
import io.github.solcott.activitytracker.atproto.space.SpaceCredentials
import io.github.solcott.activitytracker.atproto.space.SpaceMember
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import java.util.Locale
import javax.sql.DataSource
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.DurationUnit
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

/**
 * Times the space syncer working off a backlog of polls of unchanged spaces, with a notice landing in the middle of it, against a fake PDS
 * that takes `LOADTEST_PDS_LATENCY_MS` (300) over each answer (docs/perf/space-sync.md). Runs the schedule as it is, then as it was: 4 at
 * once, a pull every poll. Drops the schema of the PostgreSQL at `LOADTEST_JDBC_URL` first. Run with `:server-appview:spaceSyncLoadTest`.
 */
fun main() {
    val config = LoadTestConfig.fromEnv()
    require(":5433/" !in config.jdbcUrl) { "Port 5433 is the local stack's database; point LOADTEST_JDBC_URL at a throwaway one" }
    val latency = (System.getenv("LOADTEST_PDS_LATENCY_MS")?.toInt() ?: DEFAULT_LATENCY_MS).milliseconds
    DatabaseFactory.dataSource(config.jdbcUrl, config.user, config.password).use { dataSource ->
        SpaceSyncLoad(dataSource, latency).apply {
            measure("now", CURRENT_SPACES) { db, indexer, member, clock -> SpaceSyncer(db, indexer, member, clock) }
            measure("before", BEFORE_SPACES, noticesFirst = false) { db, indexer, member, clock ->
                SpaceSyncer(db, indexer, member, clock, pullAtLeast = Duration.ZERO, parallelism = BEFORE_PARALLELISM)
            }
        }
    }
}

private class SpaceSyncLoad(
    private val dataSource: DataSource,
    private val latency: Duration,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    fun measure(name: String, count: Int, noticesFirst: Boolean = true, syncerOf: (Database, Indexer, SpaceMember, Clock) -> SpaceSyncer) =
        runBlocking(dispatcher) {
            dataSource.connection.use { it.createStatement().execute("DROP SCHEMA public CASCADE; CREATE SCHEMA public") }
            DatabaseFactory.migrate(dataSource)
            val db = Database.connect(dataSource)
            val clock = MutableClock(Clock.System.now())
            val pds = FakeSpacesPds(clock)
            val key = AppViewSigningKey(TEST_SIGNING_KEY)
            val credentials =
                SpaceCredentials(
                    SignedDelegationTokens(Did("did:web:appview.test"), key.jwtAlg, key::sign),
                    pds.client,
                    IdentityResolver(pds.client, "http://plc.test", null),
                    clock = clock,
                    notify = SyncRegistrations(db, "https://appview.test")::notifyFor,
                )
            val syncer = syncerOf(db, Indexer(db, HandleLookup { "a.test" }, clock), SpaceMember(credentials, pds.client), clock)
            val spaces =
                (0 until count).map {
                    SpaceUri.of(
                        Did("did:plc:${it.toString().map { digit -> 'a' + digit.digitToInt() }.joinToString("")}"),
                        Nsid.SPACE_ATHLETE,
                        AthleteSpace.FOLLOWERS,
                    )
                }
            spaces.forEach { pds.put(it, Nsid.FEED_ACTIVITY, "3kf1", ACTIVITY) }
            spaces.forEach { syncer.announce(it) }
            val worker = launch { syncer.run(this) }
            awaitNoneDue(db, clock)

            // Every poll comes due at once, and a notice after them all.
            clock.now += POLL_DUE
            val now = clock.now().toEpochMilliseconds()
            pds.latency = latency
            pds.requests.clear()
            val noticed = spaces.last()
            val started = TimeSource.Monotonic.markNow()
            db.tx { SpaceSync.update { it[nextAttemptAt] = 0 } }
            if (!noticesFirst) {
                // Without priority it waits behind every poll, all longer due.
                db.tx { SpaceSync.update({ SpaceSync.space eq noticed.value }) { it[nextAttemptAt] = now } }
            }
            // Wakes the worker, which otherwise looks for due spaces every 30 s: with the notice, or with the poll that is next anyway.
            syncer.notified(if (noticesFirst) noticed else spaces.first())
            val noticeTook =
                launchTimer(started) {
                    db.tx { SpaceSync.selectAll().where { SpaceSync.space eq noticed.value }.single()[SpaceSync.nextAttemptAt] <= now }
                }
            awaitNoneDue(db, clock)
            val took = started.elapsedNow()
            worker.cancelAndJoin()
            println(
                "%-7s %5d polls in %5.1f s: %5.1f/s, %.2f requests each; the notice was indexed after %.1f s"
                    .format(
                        Locale.ROOT,
                        name,
                        count,
                        took.toDouble(DurationUnit.SECONDS),
                        count / took.toDouble(DurationUnit.SECONDS),
                        pds.requests.size.toDouble() / count,
                        noticeTook.toDouble(DurationUnit.SECONDS),
                    ),
            )
        }

    /** How long since [started] until [pending] answers false. */
    private suspend fun launchTimer(started: TimeSource.Monotonic.ValueTimeMark, pending: suspend () -> Boolean): Duration {
        while (pending()) delay(CHECK_EVERY)
        return started.elapsedNow()
    }

    private suspend fun awaitNoneDue(db: Database, clock: Clock) {
        val now = clock.now().toEpochMilliseconds()
        while (db.tx { SpaceSync.selectAll().where { SpaceSync.nextAttemptAt lessEq now }.count() } > 0) delay(CHECK_EVERY)
    }
}

private const val DEFAULT_LATENCY_MS = 300
private const val CURRENT_SPACES = 1_000
private const val BEFORE_SPACES = 150
private const val BEFORE_PARALLELISM = 4
private val POLL_DUE = 5.minutes
private val CHECK_EVERY = 20.milliseconds
private const val ACTIVITY =
    """{"${'$'}type":"app.activitytracker.feed.activity","sport":"run","title":"run","startedAt":"2026-10-14T07:00:00Z","elapsedTime":1800,"createdAt":"2026-10-14T07:31:00Z"}"""
