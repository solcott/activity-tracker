@file:Suppress("TooManyFunctions") // Every cursor and paging helper the views share, in one place.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.lexicon.app.Paging
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ExpressionWithColumnType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.less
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
 * the same way unless [keyDescending] says otherwise. Ascending, the redundant `sort >= value` lets an index on (…, sort) seek to the
 * position instead of filtering every earlier row, which Postgres doesn't do for the `OR` alone.
 */
@Suppress("LongParameterList") // Two columns, their values and their directions.
internal fun <S : Comparable<S>, K : Comparable<K>> keysetPast(
    sort: ExpressionWithColumnType<in S>,
    sortValue: S,
    key: ExpressionWithColumnType<in K>,
    keyValue: K,
    descending: Boolean,
    keyDescending: Boolean = descending,
): Op<Boolean> {
    val pastSort = if (descending) sort less sortValue else sort greater sortValue
    val pastKey = if (keyDescending) key less keyValue else key greater keyValue
    val past = pastSort or ((sort eq sortValue) and pastKey)
    return if (descending) past else (sort greaterEq sortValue) and past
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

/** [keysetBefore] for an aggregate in a `GROUP BY … HAVING` keyset, such as each athlete's latest like, broken by [key]. */
internal fun havingBefore(aggregate: ExpressionWithColumnType<Long?>, key: Column<String>, cursor: String?): Op<Boolean> {
    val (sortValue, keyValue) = cursor?.let(::parseCursor) ?: return Op.TRUE
    return (aggregate less sortValue) or ((aggregate eq sortValue) and (key less keyValue))
}

/**
 * [keysetAfter] for an aggregate in a `GROUP BY … HAVING` keyset, such as each thread's first place, or one read from a grouped subquery (a
 * leaderboard's bests), broken by [key].
 */
internal fun havingAfter(aggregate: ExpressionWithColumnType<Long?>, key: Column<String>, cursor: String?): Op<Boolean> {
    val (sortValue, keyValue) = cursor?.let(::parseCursor) ?: return Op.TRUE
    return (aggregate greaterEq sortValue) and ((aggregate greater sortValue) or ((aggregate eq sortValue) and (key greater keyValue)))
}

/** The cursor after a full page of [rows] ([pageSize] of them), from its last row by [cursorFor]; null after a short page, the last. */
internal inline fun <T> nextCursor(rows: List<T>, pageSize: Int, cursorFor: (T) -> String?): String? =
    if (rows.size == pageSize) rows.lastOrNull()?.let(cursorFor) else null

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
internal fun parseCursor(cursor: String): SortCursor? {
    val (sortAt, uri) = cursorParts(cursor, 2) ?: return null
    return sortAt.toLongOrNull()?.let { SortCursor(it, uri) }
}

/** A `"<sort>::<key>"` keyset cursor: the [sort] value of the last row served, and its [key] (a URI or DID) breaking ties. */
internal data class SortCursor(val sort: Long, val key: String)

/** A keyset cursor of [parts], each written as a string and joined by `::`, as [cursorParts] reads it back. */
internal fun cursorOf(vararg parts: Any?): String = parts.joinToString(CURSOR_SEPARATOR)

/** A cursor of [parts] joined with `::`, for a cursor whose number of parts varies. */
internal fun cursorOf(parts: List<Any?>): String = parts.joinToString(CURSOR_SEPARATOR)

/** The [count] `::`-separated parts of [cursor], the last taking the rest; null when it has fewer. */
internal fun cursorParts(cursor: String, count: Int): List<String>? =
    cursor.split(CURSOR_SEPARATOR, limit = count).takeIf { it.size == count }

private const val CURSOR_SEPARATOR = "::"
