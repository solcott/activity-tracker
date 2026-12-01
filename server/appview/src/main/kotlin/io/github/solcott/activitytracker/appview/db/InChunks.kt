package io.github.solcott.activitytracker.appview.db

import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

/**
 * How many values one `IN` list carries: a lookup over more runs one query per chunk, keeping each statement's bind parameters far below
 * Postgres's limit even with a second list or a privacy predicate's own parameters beside it.
 */
internal const val IN_LIST_CHUNK = 500

/** [block]'s results for each chunk of at most [size] of these, in order: a lookup by an `IN` list of any length. */
internal inline fun <K, R> Iterable<K>.inChunks(size: Int = IN_LIST_CHUNK, block: (List<K>) -> Iterable<R>): List<R> =
    chunked(size).flatMap { block(it) }

/** [inChunks] gathered into a set, each result once, in the order first given. */
internal inline fun <K, R> Iterable<K>.inChunksToSet(size: Int = IN_LIST_CHUNK, block: (List<K>) -> Iterable<R>): Set<R> =
    chunked(size).flatMapTo(LinkedHashSet()) { block(it) }

/**
 * The [key]s of the rows of a cell index (a table of `(cell, key)` rows, [cell] its cell column) with a cell among [cells], once each: the
 * records lying in any of those cells.
 */
internal fun JdbcTransaction.withCellAmong(key: Column<String>, cell: Column<Long>, cells: Collection<Long>): Set<String> =
    cells.toSet().inChunksToSet { chunk -> key.table.select(key).where { cell inList chunk }.map { it[key] } }
