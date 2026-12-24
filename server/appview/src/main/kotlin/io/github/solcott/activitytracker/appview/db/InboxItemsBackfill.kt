package io.github.solcott.activitytracker.appview.db

import io.github.solcott.activitytracker.appview.index.HeldComment
import io.github.solcott.activitytracker.appview.index.inboxPlace
import io.github.solcott.activitytracker.appview.index.inboxReasons
import java.sql.PreparedStatement
import java.sql.ResultSet
import org.flywaydb.core.api.MigrationVersion
import org.flywaydb.core.api.migration.Context
import org.flywaydb.core.api.migration.JavaMigration

/**
 * V140: writes the Inbox rows (V139) of the comments indexed before it (graph/inbox-updates), which SQL can't: whom a comment mentions is
 * in its facets' JSON, which H2 and Postgres parse differently. A comment's row keeps when it was first held, so each takes the place it
 * would have had. One transaction, so an AppView stopped on the way starts it again from nothing.
 */
internal object InboxItemsBackfill : JavaMigration {
    private const val BATCH = 500

    private const val SELECT = "SELECT uri, author_did, subject_uri, parent_uri, text, facets, created_at, indexed_at FROM comments"

    private const val INSERT =
        "INSERT INTO inbox_items (did, uri, writer_did, sort_at, mentions, replies, own) VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING"

    override fun getVersion(): MigrationVersion = MigrationVersion.fromVersion("140")

    override fun getDescription(): String = "backfill inbox items"

    override fun getChecksum(): Int? = null

    override fun canExecuteInTransaction(): Boolean = true

    override fun migrate(context: Context) {
        val connection = context.connection
        connection.prepareStatement(INSERT).use { rows ->
            connection.createStatement().use { statement ->
                // Postgres reads a whole result at once without it.
                statement.fetchSize = BATCH
                statement.executeQuery(SELECT).use { comments -> writeItems(comments, rows) }
            }
        }
    }

    private fun writeItems(comments: ResultSet, rows: PreparedStatement) {
        var queued = 0
        while (comments.next()) {
            val uri = comments.getString("uri")
            val place = inboxPlace(writtenAt = comments.getLong("created_at"), heldAt = comments.getLong("indexed_at"))
            val comment = comments.held()
            for ((did, why) in inboxReasons(comment)) {
                rows.bind(did, uri, comment.author, place, why.mentions, why.replies, why.own)
                rows.addBatch()
                if (++queued % BATCH == 0) rows.executeBatch()
            }
        }
        rows.executeBatch()
    }

    private fun ResultSet.held() =
        HeldComment(
            author = getString("author_did"),
            subject = getString("subject_uri"),
            parent = getString("parent_uri"),
            text = getString("text"),
            facets = getString("facets"),
        )

    private fun PreparedStatement.bind(vararg values: Any) {
        values.forEachIndexed { index, value -> setObject(index + 1, value) }
    }
}
