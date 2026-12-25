package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.ActivitySummaryBackfill
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.db.InboxItems
import io.github.solcott.activitytracker.appview.db.InboxItemsBackfill
import io.github.solcott.activitytracker.appview.db.RouteNameKeyRekey
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.Nsid
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.flywaydb.core.Flyway
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll

/** V143 names the club of the Inbox rows that comments on its threads left before it, and of no other row. */
class ClubMentionsMigrationTest {
    private val source = JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") }

    private fun execute(sql: String) = source.connection.use { it.createStatement().use { s -> s.execute(sql) } }

    @Test
    fun rowsFromBeforeLearnTheirClub() {
        Flyway.configure()
            .dataSource(source)
            .locations("classpath:db/migration")
            .javaMigrations(ActivitySummaryBackfill, RouteNameKeyRekey, InboxItemsBackfill)
            .target("142")
            .load()
            .migrate()
        val thread = "at://did:plc:alice/${Nsid.CLUB_THREAD}/3t1"
        execute(
            "INSERT INTO clubs (did, handle, created_at, updated_at) VALUES ('did:plc:club', 'club.test', 7, 7)",
        )
        execute(
            "INSERT INTO club_threads (uri, cid, club_did, author_did, rkey, title, created_at, indexed_at, day_utc, origin) VALUES " +
                "('$thread', 'bafy', 'did:plc:club', 'did:plc:alice', '3t1', 'Dawn', 0, 0, '2026-10-14', 'at:space/x')",
        )
        execute(
            "INSERT INTO comments (uri, cid, author_did, subject_uri, text, created_at, indexed_at, thread_uri) VALUES " +
                "('at://c/1', 'bafy', 'did:plc:bob', '$thread', 'In', 0, 0, 'at://c/1'), " +
                "('at://c/2', 'bafy', 'did:plc:bob', 'at://ride', 'Nice', 0, 0, 'at://c/2')",
        )
        execute(
            "INSERT INTO inbox_items (did, uri, writer_did, sort_at, mentions, text_kind) VALUES " +
                "('did:plc:dave', 'at://c/1', 'did:plc:bob', 0, TRUE, 'comment'), " +
                "('did:plc:erin', 'at://c/1', 'did:plc:bob', 0, TRUE, 'comment'), " +
                "('did:plc:dave', 'at://c/2', 'did:plc:bob', 0, TRUE, 'comment'), " +
                "('did:plc:dave', 'at://ride', 'did:plc:bob', 0, TRUE, 'activity')",
        )

        DatabaseFactory.migrate(source)

        runBlocking {
            Database.connect(source).tx {
                assertEquals(
                    mapOf("at://c/1" to setOf<String?>("did:plc:club"), "at://c/2" to setOf(null), "at://ride" to setOf(null)),
                    InboxItems.selectAll().groupBy({ it[InboxItems.uri] }, { it[InboxItems.clubDid] }).mapValues { it.value.toSet() },
                )
                val club = Clubs.selectAll().single()
                assertEquals(7L, club[Clubs.profileCreatedAt], "a club held before is no new find")
                assertEquals(null, club[Clubs.descriptionFacets])
            }
        }
        source.connection.use { it.createStatement().execute("SHUTDOWN") }
    }
}
