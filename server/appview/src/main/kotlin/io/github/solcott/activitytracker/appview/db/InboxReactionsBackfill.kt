package io.github.solcott.activitytracker.appview.db

import io.github.solcott.activitytracker.lexicon.Nsid
import org.flywaydb.core.api.MigrationVersion
import org.flywaydb.core.api.migration.Context
import org.flywaydb.core.api.migration.JavaMigration

/**
 * V145: writes the Inbox rows (V144) of the likes, reposts, quotes, follows and accepted invites indexed before it (graph/inbox-reactions),
 * as `index/ReactionInboxIndex.kt` writes them with each record. None for approvals: which answered a request, and which were written as
 * approval was turned on, can't be told from the index. The database does it in one transaction, reading nothing into the AppView, so one
 * stopped on the way starts it again from nothing. Each takes the place it would have had (`inboxPlace`).
 */
internal object InboxReactionsBackfill : JavaMigration {
    /** `inboxPlace`'s seven days, in ms. */
    private const val LATE_AFTER = 7L * 24 * 60 * 60 * 1000

    private fun place(written: String, held: String) = "CASE WHEN $written < $held - $LATE_AFTER THEN $written ELSE $held END"

    /** The account in the AT-URI [column]; empty for one with no path, which PostgreSQL would otherwise refuse the length of. */
    private fun owner(column: String) = "SUBSTRING($column, 6, GREATEST(POSITION('/' IN SUBSTRING($column, 6)) - 1, 0))"

    private fun naming(column: String, vararg collections: String) =
        collections.joinToString(" OR ", prefix = "(", postfix = ")") { "$column LIKE 'at://did:%/$it/%'" }

    /** The rows of the likes or reposts in [table] of others' records in [collections]. */
    private fun reactions(table: String, deed: InboxDeed, vararg collections: String) =
        """
        INSERT INTO inbox_items (did, uri, text_kind, writer_did, subject_uri, sort_at)
        SELECT ${owner("subject_uri")}, uri, '${deed.token}', author_did, subject_uri, ${place("created_at", "indexed_at")}
        FROM $table
        WHERE ${naming("subject_uri", *collections)} AND CHAR_LENGTH(${owner("subject_uri")}) <= 255
            AND ${owner("subject_uri")} <> author_did
        ON CONFLICT DO NOTHING
        """

    private val STATEMENTS =
        listOf(
            reactions("likes", InboxDeed.LIKE, Nsid.FEED_ACTIVITY, Nsid.FEED_POST, Nsid.FEED_COMMENT, Nsid.CLUB_THREAD),
            reactions("reposts", InboxDeed.REPOST, Nsid.FEED_POST),
            // A quote that mentions the author too has its row already.
            """
            UPDATE inbox_items SET quotes = TRUE
            WHERE text_kind = '${InboxSource.POST.token}' AND EXISTS (
                SELECT 1 FROM posts p WHERE p.uri = inbox_items.uri AND ${naming("p.quoted_uri", Nsid.FEED_POST)}
                    AND ${owner("p.quoted_uri")} = inbox_items.did
            )
            """,
            """
            INSERT INTO inbox_items (did, uri, text_kind, writer_did, sort_at, quotes)
            SELECT ${owner("quoted_uri")}, uri, '${InboxSource.POST.token}', author_did, ${place("created_at", "indexed_at")}, TRUE
            FROM posts
            WHERE ${naming("quoted_uri", Nsid.FEED_POST)} AND CHAR_LENGTH(${owner("quoted_uri")}) <= 255
                AND ${owner("quoted_uri")} <> author_did
            ON CONFLICT DO NOTHING
            """,
            // The earliest for each pair, by the follower and not the record.
            """
            INSERT INTO inbox_items (did, uri, text_kind, writer_did, sort_at)
            SELECT subject_did, 'at://' || author_did || '/${Nsid.GRAPH_FOLLOW}', '${InboxDeed.FOLLOW.token}', author_did,
                MIN(${place("created_at", "indexed_at")})
            FROM follows
            WHERE subject_did <> author_did
            GROUP BY subject_did, author_did
            ON CONFLICT DO NOTHING
            """,
            """
            INSERT INTO inbox_items (did, uri, text_kind, writer_did, subject_uri, sort_at)
            SELECT p.inviter_did, 'at://' || p.inviter_did || '/${Nsid.FEED_ACTIVITY_INVITE}/' || p.invite_rkey,
                '${InboxDeed.JOIN.token}', p.invitee_did, p.original_uri, ${place("a.posted_at", "p.paired_at")}
            FROM activity_invite_pairs p JOIN activities a ON a.uri = p.copy_uri
            WHERE CHAR_LENGTH('at://' || p.inviter_did || '/${Nsid.FEED_ACTIVITY_INVITE}/' || p.invite_rkey) <= 512
            ON CONFLICT DO NOTHING
            """,
        )

    override fun getVersion(): MigrationVersion = MigrationVersion.fromVersion("145")

    override fun getDescription(): String = "backfill inbox reactions"

    override fun getChecksum(): Int? = null

    override fun canExecuteInTransaction(): Boolean = true

    override fun migrate(context: Context) {
        context.connection.createStatement().use { statement -> STATEMENTS.forEach { statement.executeUpdate(it.trimIndent()) } }
    }
}
