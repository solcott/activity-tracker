package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.ActivitySummaryBackfill
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import org.flywaydb.core.Flyway
import org.h2.jdbcx.JdbcDataSource

/**
 * V98 drops what was read from clubs' retired `app.activitytracker.space.clubEvents` spaces (clubs/club-records): every event row, the old
 * spaces' labels and sync rows, keeping feed tokens and every other space's rows.
 */
class RetireClubEventsSpaceMigrationTest {
    private val source = JdbcDataSource().apply { setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1") }
    private val club = Did("did:plc:club")
    private val old = SpaceUri.of(club, "app.activitytracker.space.clubEvents", "self").value
    private val discussion = SpaceUri.of(club, Nsid.SPACE_CLUB_DISCUSSION, "self").value
    private val athlete = SpaceUri.of(Did("did:plc:alice"), Nsid.SPACE_ATHLETE, "self").value

    private fun execute(sql: String) = source.connection.use { it.createStatement().use { s -> s.execute(sql) } }

    private fun column(sql: String): List<String> =
        source.connection.use { c ->
            c.createStatement().use { s ->
                s.executeQuery(sql).use { r -> buildList { while (r.next()) add(r.getString(1)) } }
            }
        }

    @Test
    fun oldEventsSpaceRowsAreDroppedAndOthersKept() {
        Flyway.configure()
            .dataSource(source)
            .locations("classpath:db/migration")
            .javaMigrations(ActivitySummaryBackfill)
            .target("97")
            .load()
            .migrate()
        execute(
            "INSERT INTO club_events (club_did, rkey, uri, indexed_at) VALUES " +
                "('${club.value}', '3kev', '$old/${club.value}/${Nsid.CALENDAR_EVENT}/3kev', 0)",
        )
        execute(
            "INSERT INTO club_rsvps (club_did, event_rkey, author_did, indexed_at) VALUES ('${club.value}', '3kev', 'did:plc:bob', 0)",
        )
        execute(
            "INSERT INTO club_event_activities (event_uri, activity_uri, club_did, athlete_did, visibility, linked_at) VALUES " +
                "('$old/${club.value}/${Nsid.CALENDAR_EVENT}/3kev', 'at://did:plc:bob/a/1', '${club.value}', 'did:plc:bob', 'public', 0)",
        )
        execute("INSERT INTO club_event_writers (club_did, writer_did, rev) VALUES ('${club.value}', 'did:plc:bob', 'rev')")
        execute(
            "INSERT INTO club_calendar_tokens (club_did, member_did, token_hash, created_at) VALUES " +
                "('${club.value}', 'did:plc:bob', 'hash', 0)",
        )
        execute(
            "INSERT INTO club_labels (space_uri, rkey, club_did, subject_uri, val, cts, indexed_at) VALUES " +
                "('$old', 'l1', '${club.value}', 'at://x/y/1', '!hide', 0, 0), " +
                "('$discussion', 'l2', '${club.value}', 'at://x/y/2', '!hide', 0, 0)",
        )
        execute(
            "INSERT INTO space_sync (space_uri, authority_did, next_attempt_at, created_at) VALUES " +
                "('$old', '${club.value}', 0, 0), ('$athlete', 'did:plc:alice', 0, 0)",
        )

        DatabaseFactory.migrate(source)

        for (table in listOf("club_events", "club_rsvps", "club_event_activities", "club_event_writers")) {
            assertEquals(emptyList(), column("SELECT club_did FROM $table"), table)
        }
        assertEquals(listOf("hash"), column("SELECT token_hash FROM club_calendar_tokens"), "feed tokens stay")
        assertEquals(listOf(discussion), column("SELECT space_uri FROM club_labels"))
        assertEquals(listOf(athlete), column("SELECT space_uri FROM space_sync"))
    }
}
