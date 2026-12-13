package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.ActivitySummaryBackfill
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.db.SegmentBoardEfforts
import io.github.solcott.activitytracker.appview.db.tx
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.flywaydb.core.Flyway
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll

/** V125 ranks every board row already built by its elapsed time in milliseconds, so a board's order is unchanged (segments/lap-tracks). */
class LapTracksMigrationTest {
    private val source = JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") }

    private fun execute(sql: String) = source.connection.use { it.createStatement().use { s -> s.execute(sql) } }

    @Test
    fun aBoardKeepsItsOrder() {
        Flyway.configure()
            .dataSource(source)
            .locations("classpath:db/migration")
            .javaMigrations(ActivitySummaryBackfill)
            .target("124")
            .load()
            .migrate()
        val rows =
            listOf("alice" to 312, "bob" to 298, "carol" to 305).joinToString(", ") { (who, elapsed) ->
                "('e-$who', 'at://seg', 'did:plc:$who', 'at://did:plc:$who/a', 'run', $elapsed, '2026-10-05', 0, 0, NULL)"
            }
        execute(
            "INSERT INTO segment_board_efforts (id, segment_uri, author_did, activity_uri, board, elapsed_s, started_on, started_at, tier, " +
                "withheld_until) VALUES $rows",
        )

        DatabaseFactory.migrate(source)

        runBlocking {
            Database.connect(source).tx {
                val ranked =
                    SegmentBoardEfforts.selectAll().orderBy(SegmentBoardEfforts.rankMs to SortOrder.ASC).map {
                        it[SegmentBoardEfforts.authorDid] to it[SegmentBoardEfforts.rankMs]
                    }
                assertEquals(listOf("did:plc:bob" to 298_000L, "did:plc:carol" to 305_000L, "did:plc:alice" to 312_000L), ranked)
            }
        }
        source.connection.use { it.createStatement().execute("SHUTDOWN") }
    }
}
