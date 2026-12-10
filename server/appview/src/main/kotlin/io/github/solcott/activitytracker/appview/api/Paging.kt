@file:Suppress("TooManyFunctions") // Every cursor and paging helper the views share, in one place.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.lexicon.app.Paging
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.ExpressionWithColumnType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Query

// Cursors and paging every view shares: keysets (`"<sort>::<key>"`, plain or over a `GROUP BY … HAVING` aggregate) and offsets.

/**
 * Rows strictly after a `"<sort>::<key>"` cursor in (sort, key) descending order; everything when there is no valid cursor. [sort] may be
 * nullable (rows with no value are never after a cursor).
 */
internal fun keysetBefore(sort: ExpressionWithColumnType<in Long>, key: Column<String>, cursor: String?): Op<Boolean> {
    val (sortValue, keyValue) = cursor?.let(::parseCursor) ?: return Op.TRUE
    return keysetPast(sort, sortValue, key, keyValue, descending = true)
}

/** The ascending counterpart of [keysetBefore]: rows after the cursor's (sort, key), with [keysetPast]'s index-seek term. */
internal fun keysetAfter(sort: ExpressionWithColumnType<in Long>, key: Column<String>, cursor: String?): Op<Boolean> {
    val (sortValue, keyValue) = cursor?.let(::parseCursor) ?: return Op.TRUE
    return keysetPast(sort, sortValue, key, keyValue, descending = false)
}

/**
 * Rows strictly past the position ([sortValue], [keyValue]) in an order by [sort], descending when [descending], then by [key], which runs
 * the same way unless [keyDescending] says otherwise: [keysetPast] over those two keys.
 */
@Suppress("LongParameterList") // Two columns, their values and their directions.
internal fun <S : Comparable<S>, K : Comparable<K>> keysetPast(
    sort: ExpressionWithColumnType<in S>,
    sortValue: S,
    key: ExpressionWithColumnType<in K>,
    keyValue: K,
    descending: Boolean,
    keyDescending: Boolean = descending,
): Op<Boolean> = keysetPast(listOf(keysetKey(sort, sortValue, descending), keysetKey(key, keyValue, keyDescending)))

/**
 * One key of a keyset position, its comparisons built up front so keys of different types sit in one list: rows [past] it in its order,
 * [equal] to it, and [atOrPast] it.
 */
internal class KeysetKey(val past: Op<Boolean>, val equal: Op<Boolean>, val atOrPast: Op<Boolean>, val descending: Boolean)

/** [column]'s key at [value], in descending order when [descending]. */
internal fun <T : Comparable<T>> keysetKey(column: ExpressionWithColumnType<in T>, value: T, descending: Boolean = false): KeysetKey =
    KeysetKey(
        past = if (descending) column less value else column greater value,
        equal = column eq value,
        atOrPast = if (descending) column lessEq value else column greaterEq value,
        descending = descending,
    )

/** [column]'s key at another row's [value], such as a correlated subquery's, in descending order when [descending]. */
internal fun <T : Comparable<T>> keysetKey(column: Expression<in T>, value: Expression<in T>, descending: Boolean = false): KeysetKey =
    KeysetKey(
        past = if (descending) column less value else column greater value,
        equal = column eq value,
        atOrPast = if (descending) column lessEq value else column greaterEq value,
        descending = descending,
    )

/**
 * Rows strictly past a position in an order by each of [keys] in turn, each in its own direction (past [orEqual], the position itself too):
 * every earlier key equal and this one past, for each key, joined by `OR`, as Exposed has no row values. Over two or more keys the first
 * ascending, the redundant `first >= value` lets an index on (…, first) seek to the position instead of filtering every earlier row, which
 * Postgres doesn't do for the `OR` alone.
 */
internal fun keysetPast(keys: List<KeysetKey>, orEqual: Boolean = false): Op<Boolean> {
    require(keys.isNotEmpty()) { "a keyset needs a key" }
    var equal: Op<Boolean>? = null
    var past: Op<Boolean>? = null
    for (key in keys) {
        val term = equal?.let { it and key.past } ?: key.past
        past = past?.let { it or term } ?: term
        equal = equal?.let { it and key.equal } ?: key.equal
    }
    val position = if (orEqual) checkNotNull(past) or checkNotNull(equal) else checkNotNull(past)
    val first = keys.first()
    return if (keys.size > 1 && !first.descending) first.atOrPast and position else position
}

/**
 * One keyset page of this query: the rows [rows] admits, past [cursor] in (sort, key) order, newest first unless [descending] is false, at
 * most [pageSize] of them. [rows] is the caller's whole filter, the viewer's rules included: this adds only the keyset, order and limit.
 */
@Suppress("LongParameterList") // The filter, the keyset's columns and cursor, and the page's size and direction.
internal fun Query.keysetPage(
    rows: Op<Boolean>,
    sort: Column<Long>,
    key: Column<String>,
    cursor: String?,
    pageSize: Int,
    descending: Boolean = true,
): Query {
    val order = if (descending) SortOrder.DESC else SortOrder.ASC
    val past = if (descending) keysetBefore(sort, key, cursor) else keysetAfter(sort, key, cursor)
    return where(rows and past).orderBy(sort to order, key to order).limit(pageSize)
}

/** How a [fillKeysetPage] reads grow: [first] rows, then each read [growth] times the last, up to [max]. */
internal class GrowingReads(val first: Int, val growth: Int, val max: Int)

/**
 * A page of at most [pageSize] entries past [cursor] in descending ([sort], [key]) order, from rows read in [reads]' growing batches, each
 * one's rows passed to [keep] with the room left on the page, until the page is full or a short read shows the rows ran out. [read] takes
 * the keyset condition its batch starts after and the batch's size, and returns its rows in that order: for a page whose rows a rule drops
 * after reading, such as collapsed or superseded ones, so a sparse page still takes few round trips.
 */
@Suppress("LongParameterList") // The page, its keyset, how reads grow, and the read and keep steps.
internal fun <T> fillKeysetPage(
    pageSize: Int,
    cursor: String?,
    sort: Column<Long>,
    key: Column<String>,
    reads: GrowingReads,
    read: (before: Op<Boolean>, size: Int) -> List<ResultRow>,
    keep: (batch: List<ResultRow>, room: Int) -> List<T>,
): List<T> {
    val page = mutableListOf<T>()
    var from = cursor
    var size = reads.first
    do {
        val batch = read(keysetBefore(sort, key, from), size)
        if (batch.isNotEmpty()) {
            page += keep(batch, pageSize - page.size)
            from = batch.last().let { cursorOf(it[sort], it[key]) }
        }
        val more = batch.size == size
        size = minOf(size * reads.growth, reads.max)
    } while (more && page.size < pageSize)
    return page
}

/** [keysetBefore] for an aggregate in a `GROUP BY … HAVING` keyset, such as each athlete's latest like, broken by [key]. */
internal fun havingBefore(aggregate: ExpressionWithColumnType<Long?>, key: Column<String>, cursor: String?): Op<Boolean> {
    val (sortValue, keyValue) = cursor?.let(::parseCursor) ?: return Op.TRUE
    return keysetPast(listOf(keysetKey(aggregate, sortValue, descending = true), keysetKey(key, keyValue, descending = true)))
}

/**
 * [keysetAfter] for an aggregate in a `GROUP BY … HAVING` keyset, such as each thread's first place, or one read from a grouped subquery (a
 * leaderboard's bests), broken by [key].
 */
internal fun havingAfter(aggregate: ExpressionWithColumnType<Long?>, key: Column<String>, cursor: String?): Op<Boolean> {
    val (sortValue, keyValue) = cursor?.let(::parseCursor) ?: return Op.TRUE
    return keysetPast(listOf(keysetKey(aggregate, sortValue), keysetKey(key, keyValue)))
}

/** The cursor after a full page of [rows] ([pageSize] of them), from its last row by [cursorFor]; null after a short page, the last. */
internal inline fun <T> nextCursor(rows: List<T>, pageSize: Int, cursorFor: (T) -> String?): String? =
    if (rows.size == pageSize) rows.lastOrNull()?.let(cursorFor) else null

/**
 * The cursor after the page of the first [pageSize] of [merged], entries merged in order from several keyset reads of [pageSize] rows each,
 * whose sizes are [reads], from the page's last entry by [cursorFor]: more may follow while entries were left over or any read was full, or
 * when [more] says so (asked last, for a source that wasn't read a page at a time); else null, the last page.
 */
internal inline fun <T> mergedNextCursor(
    merged: List<T>,
    pageSize: Int,
    reads: List<Int>,
    more: () -> Boolean = { false },
    cursorFor: (T) -> String?,
): String? =
    if (merged.size > pageSize || reads.any { it == pageSize } || more()) merged.take(pageSize).lastOrNull()?.let(cursorFor) else null

/**
 * A page of [rows] read with `limit + 1`, so a page knows whether another follows: its first [limit] items, and the cursor after the last
 * of them by [cursorFor] while more were read, null on the last page; [page] builds the caller's page type from the two.
 */
internal inline fun <T, P> pageOf(rows: List<T>, limit: Int, cursorFor: (T) -> String, page: (List<T>, String?) -> P): P {
    val items = rows.take(limit)
    return page(items, items.lastOrNull()?.takeIf { rows.size > limit }?.let(cursorFor))
}

/** The row offset an offset-paged query's [cursor] names: 0 without one, or when it isn't a number. */
internal fun offsetOf(cursor: String?): Int = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0

/** One page of [all] at the offset in [cursor], [Paging.clamp]ed to [limit], and the next page's cursor while there may be more. */
internal fun <T> offsetPage(all: List<T>, limit: Int?, cursor: String?): OffsetPage<T> =
    offsetPageAt(all, offsetOf(cursor), Paging.clamp(limit))

/** The [pageSize] items of [all] from [offset], and the next page's cursor while [all] holds more past it. */
internal fun <T> offsetPageAt(all: List<T>, offset: Int, pageSize: Int): OffsetPage<T> =
    OffsetPage(all.drop(offset).take(pageSize), (offset + pageSize).toString().takeIf { offset + pageSize < all.size })

/** One offset-paged page: its [items], and the [cursor] of the next page, null on the last. */
internal data class OffsetPage<T>(val items: List<T>, val cursor: String?)

/** The cursor of the page after [offset] when [read] filled it ([pageSize] rows); null when it was the last. */
internal fun nextOffset(offset: Int, pageSize: Int, read: Int): String? = (offset + pageSize).toString().takeIf { read == pageSize }

/** Splits a `"<sort>::<key>"` cursor; null when it is malformed. */
internal fun parseCursor(cursor: String): SortCursor? = parseCursor(cursor, 2) { SortCursor(long(0), string(1)) }

/**
 * [cursor] read as [count] `::`-separated parts (the last taking the rest) by [read], which takes each part as the type it needs; null when
 * there is no cursor, it has fewer parts, or a part isn't of its type, so a malformed cursor reads as none.
 */
internal inline fun <T : Any> parseCursor(cursor: String?, count: Int, read: CursorParts.() -> T?): T? {
    val parts = cursor?.let { cursorParts(it, count) } ?: return null
    return try {
        CursorParts(parts).read()
    } catch (_: MalformedCursor) {
        null
    }
}

/** A cursor's parts as [parseCursor] reads them: each typed getter throws [MalformedCursor], which [parseCursor] turns into null. */
internal class CursorParts(private val parts: List<String>) {
    /** The part at [index] as text. */
    fun string(index: Int): String = parts[index]

    /** The part at [index] as a [Long]. */
    fun long(index: Int): Long = parts[index].toLongOrNull() ?: throw MalformedCursor()

    /** The part at [index] as an [Int]. */
    fun int(index: Int): Int = parts[index].toIntOrNull() ?: throw MalformedCursor()

    /** The part at [index], which must be one of [allowed]. */
    fun oneOf(index: Int, allowed: Set<String>): String = parts[index].takeIf { it in allowed } ?: throw MalformedCursor()
}

/** A cursor part that isn't of its type: caught by [parseCursor]. */
internal class MalformedCursor : RuntimeException("malformed cursor")

/** A `"<sort>::<key>"` keyset cursor: the [sort] value of the last row served, and its [key] (a URI or DID) breaking ties. */
internal data class SortCursor(val sort: Long, val key: String)

/**
 * Whether a row at ([sort], [key]) lies strictly past this cursor in descending (sort, key) order: [keysetBefore] for rows already read,
 * such as entries merged in memory. Every row does without a cursor.
 */
internal fun SortCursor?.admitsBefore(sort: Long, key: String): Boolean =
    this == null || sort < this.sort || (sort == this.sort && key < this.key)

/** A keyset cursor of [parts], each written as a string and joined by `::`, as [cursorParts] reads it back. */
internal fun cursorOf(vararg parts: Any?): String = parts.joinToString(CURSOR_SEPARATOR)

/** A cursor of [parts] joined with `::`, for a cursor whose number of parts varies. */
internal fun cursorOf(parts: List<Any?>): String = parts.joinToString(CURSOR_SEPARATOR)

/** The [count] `::`-separated parts of [cursor], the last taking the rest; null when it has fewer. */
internal fun cursorParts(cursor: String, count: Int): List<String>? =
    cursor.split(CURSOR_SEPARATOR, limit = count).takeIf { it.size == count }

private const val CURSOR_SEPARATOR = "::"
