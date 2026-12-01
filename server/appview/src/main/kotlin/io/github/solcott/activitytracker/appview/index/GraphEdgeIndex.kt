package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.GraphEdges
import io.github.solcott.activitytracker.appview.db.HeldGraphEdges
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.upsert

// Writing graph edges (follows, approvals, blocks, mutes); the indexer's handlers add their own rules and side effects.

/**
 * One edge per pair, at [rkey] (its subject's): [put] runs only for a record there, so deleting that record always removes the edge. Under
 * any other rkey whatever [uri] held in [table] (from [origin], for [HeldGraphEdges]) is deleted instead.
 */
internal inline fun JdbcTransaction.keptAtRkey(table: GraphEdges, uri: AtUri, rkey: String, origin: String? = null, put: () -> Unit) {
    if (uri.rkey == rkey) put() else deleteEdge(table, uri, origin)
}

/** [table]'s edge at [uri], from [origin] when the table is [HeldGraphEdges] (and then only that origin's copy). */
internal fun JdbcTransaction.deleteEdge(table: GraphEdges, uri: AtUri, origin: String?) {
    if (table is HeldGraphEdges) table.deleteWhere { (table.uri eq uri.value) and (table.origin eq checkNotNull(origin)) }
    else table.deleteWhere { table.uri eq uri.value }
}

/** Upserts [author]'s edge at [uri] to [subject] into [table], from [origin] when the table is [HeldGraphEdges]. */
@Suppress("LongParameterList") // The edge, and where it's from.
internal fun JdbcTransaction.putEdge(
    table: GraphEdges,
    uri: AtUri,
    author: Did,
    subject: Did,
    createdAt: Long,
    now: Long,
    origin: String? = null,
) {
    table.upsert {
        it[table.uri] = uri.value
        if (table is HeldGraphEdges) it[table.origin] = checkNotNull(origin) { "no origin for ${table.tableName}" }
        it[table.authorDid] = author.value
        it[table.subjectDid] = subject.value
        it[table.createdAt] = createdAt
        it[table.indexedAt] = now
    }
}
