package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

// The order duplicate segments, sites and routes are settled in.

/** Where a segment, site or route comes in the order duplicate checks settle ties by: when it was [firstIndexedAt], then its [uri]. */
internal data class IndexOrder(val firstIndexedAt: Long, val uri: String)

/** Whether [a] came before [b] in [IndexOrder]. */
internal fun earlier(a: IndexOrder, b: IndexOrder) =
    a.firstIndexedAt < b.firstIndexedAt || (a.firstIndexedAt == b.firstIndexedAt && a.uri < b.uri)

/** The columns of a [table] whose rows can be marked duplicates of another. */
internal class DuplicateColumns(
    val table: Table,
    val uri: Column<String>,
    val status: Column<String>,
    val duplicateOf: Column<String?>,
    val authorDid: Column<String>,
    val firstIndexedAt: Column<Long>,
)

/** What [recheckDuplicates] did: every duplicate it looked at, and which went live in place of which original (the earliest such). */
internal class Rechecked(val duplicates: List<String>, val promoted: Map<String, String>)

/**
 * Checks again each row marked duplicate of one of [originals], earliest first indexed first, so each in turn sees the ones before it
 * settled: it stays a duplicate of the first [originalsOf] finds among those before it, else it goes live ([liveStatus] for the segment
 * [importer]) and [onPromoted] hears it. A row [held] holds, or [originalsOf] can't judge (null), is left as it is.
 */
@Suppress("LongParameterList") // Each kind's columns and its own steps.
internal fun JdbcTransaction.recheckDuplicates(
    columns: DuplicateColumns,
    originals: List<String>,
    importer: Did?,
    originalsOf: (row: ResultRow, before: IndexOrder) -> List<String>?,
    held: (uri: String) -> Boolean = { false },
    onPromoted: (uri: String) -> Unit = {},
): Rechecked {
    val promoted = mutableMapOf<String, String>()
    val duplicates =
        columns.table
            .selectAll()
            .where { (columns.status eq SegmentStatus.DUPLICATE) and (columns.duplicateOf inList originals) }
            .orderBy(columns.firstIndexedAt to SortOrder.ASC, columns.uri to SortOrder.ASC)
            .toList()
            .filterNot { held(it[columns.uri]) }
    for (row in duplicates) {
        val uri = row[columns.uri]
        val found = originalsOf(row, IndexOrder(row[columns.firstIndexedAt], uri)) ?: continue
        val original = found.firstOrNull()
        columns.table.update({ columns.uri eq uri }) {
            it[columns.status] = if (original != null) SegmentStatus.DUPLICATE else liveStatus(row[columns.authorDid], importer)
            it[columns.duplicateOf] = original
        }
        if (original == null) {
            onPromoted(uri)
            row[columns.duplicateOf]?.let { promoted.putIfAbsent(it, uri) }
        }
    }
    return Rechecked(duplicates.map { it[columns.uri] }, promoted)
}
