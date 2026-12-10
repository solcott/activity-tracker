package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CardRoute
import io.github.solcott.activitytracker.lexicon.app.ImportCardView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SportCount
import kotlin.time.Instant
import kotlinx.serialization.SerializationException
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/** A viewer sees a batch as one import card once they may see at least this many of its backfilled activities (feed/import-cards). */
internal const val MIN_CARD_ACTIVITIES = 5L

/**
 * One batch that collapses into an import card for a viewer: [count] of [author]'s backfilled activities in [batch] they may see, the
 * latest posted at [postedAt], which places the card.
 */
internal class CardBatch(val author: String, val batch: String, val postedAt: Long, val count: Long) {
    /** The card's keyset key: never equal to an activity URI (`at://…`), and after every one, so cards and activities order totally. */
    val key: String = "$CARD_KEY_PREFIX$author:$batch"

    /** The batch this card stands for. */
    val batchKey: BatchKey
        get() = BatchKey(author, batch)
}

private const val CARD_KEY_PREFIX = "batch:"

/** Rows posted more than the grace after they ended: their feed position ([Activities.sortAt]) is earlier than their post time. */
internal fun backfilled(): Op<Boolean> = Activities.sortAt less Activities.postedAt

/**
 * The batches whose backfilled [rows] (the timeline's rows for one viewer) number at least [MIN_CARD_ACTIVITIES]: over the viewer's whole
 * history, which [PageCards] reads only on a timeline's last pages.
 */
internal fun JdbcTransaction.cardBatches(rows: Op<Boolean>): List<CardBatch> {
    val count = Activities.uri.count()
    val postedAt = Activities.postedAt.max()
    return Activities.select(Activities.authorDid, Activities.importBatch, postedAt, count)
        .where { rows and backfilled() and Activities.importBatch.isNotNull() }
        .groupBy(Activities.authorDid, Activities.importBatch)
        .having { count greaterEq MIN_CARD_ACTIVITIES }
        .mapNotNull { row ->
            val batch = row[Activities.importBatch] ?: return@mapNotNull null
            CardBatch(row[Activities.authorDid], batch, row[postedAt] ?: return@mapNotNull null, row[count])
        }
}

/** Whether [PageCards]' card window names its authors; the load harness turns it off to measure it (timeline-p95 D3). */
@Volatile internal var namedWindow: Boolean = true

/** One import batch: [author]'s activities saved with [batch]. */
internal data class BatchKey(val author: String, val batch: String)

/** [row]'s batch when it is a backfilled row in one, which a card may stand for; null otherwise. */
internal fun batchOf(row: ResultRow): BatchKey? = batchKeyOf(row)?.takeIf { row[Activities.sortAt] < row[Activities.postedAt] }

/** [row]'s batch, read with [Activities.authorDid] and [Activities.importBatch]; null for a row in none. */
private fun batchKeyOf(row: ResultRow): BatchKey? = row[Activities.importBatch]?.let { BatchKey(row[Activities.authorDid], it) }

/** Rows in one of [keys]' batches. */
private fun inBatches(keys: List<BatchKey>): Op<Boolean> =
    keys.map { (Activities.authorDid eq it.author) and (Activities.importBatch eq it.batch) }.reduceOrNull { a, b -> a or b } ?: Op.FALSE

/**
 * The import cards one page of a viewer's timeline needs, found from the page instead of the viewer's whole history (timeline-at-scale D2):
 * a batch is decided once per request, exactly as [cardBatches] decides it (at least [MIN_CARD_ACTIVITIES] of its backfilled [rows]), and
 * only for batches with rows the page reads ([activityPage]) or whose card may fall in the page's range ([cardsBefore]). Since a card's
 * rows are dropped wherever they fall, and a card shows only where its position is, pages are the same as from [cardBatches]. [walk] reads
 * the first rows of a condition past a keyset condition, newest first, such as a [TimelineWalk]'s. [named] names the authors of [rows]
 * where that lets the card window read by author ([TimelineWalk.named]); true when it doesn't.
 */
internal class PageCards(
    private val tx: JdbcTransaction,
    private val rows: Op<Boolean>,
    private val walk: (Op<Boolean>, Op<Boolean>, Int) -> List<ResultRow> = { where, before, limit ->
        Activities.selectAll().keysetPage(where and before, Activities.sortAt, Activities.uri, cursor = null, pageSize = limit).toList()
    },
    private val named: Op<Boolean> = Op.TRUE,
) {
    private val decided = mutableMapOf<BatchKey, CardBatch?>()

    /** Every batch decided so far that is a card. */
    private val cards: List<CardBatch>
        get() = decided.values.filterNotNull()

    /** Whether [row] is collapsed into a card: a backfilled row of a batch decided as one. */
    private fun collapsed(row: ResultRow): Boolean = batchOf(row)?.let { decided[it] } != null

    /** Decides [keys]' batches not yet decided, a chunk of them per statement. */
    private fun decide(keys: Collection<BatchKey>) {
        keys
            .filterNot { it in decided }
            .distinct()
            .chunked(DECIDE_CHUNK)
            .forEach { chunk ->
                val found = tx.cardBatches(rows and inBatches(chunk)).associateBy { it.batchKey }
                chunk.forEach { decided[it] = found[it] }
            }
    }

    /**
     * The first [pageSize] of [rows] after [cursor] (feed position, then URI, descending) that no card collapses: read in growing batches,
     * each one's batches decided before its rows are kept, until the page is full or the rows run out.
     */
    fun activityPage(pageSize: Int, cursor: String?): List<ResultRow> =
        fillKeysetPage(
            pageSize,
            cursor,
            Activities.sortAt,
            Activities.uri,
            GrowingReads(first = pageSize + PAGE_MARGIN, growth = READ_GROWTH, max = MAX_READ),
            read = { before, size -> walk(rows and notCollapsedInto(cards), before, size) },
            keep = { read, room ->
                decide(read.mapNotNull(::batchOf))
                read.filterNot(::collapsed).take(room)
            },
        )

    /**
     * The cards before [after] (all, without a cursor) that may be on the page: every one at or above [lowest], the page's lowest entry
     * that isn't a card, found among batches with a backfilled row posted between the two, since a card's position is its latest post time;
     * with no [lowest] (fewer entries than a page), every card. Others already decided may come too: they are cards all the same.
     */
    fun cardsBefore(after: SortCursor?, lowest: SortCursor?): List<CardBatch> {
        if (lowest == null) {
            tx.cardBatches(rows).forEach { decided[it.batchKey] = it }
        } else {
            val upper = after?.let { Activities.postedAt lessEq it.sort } ?: Op.TRUE
            val window =
                Activities.select(Activities.authorDid, Activities.importBatch)
                    .where {
                        rows and
                            (if (namedWindow) named else Op.TRUE) and
                            backfilled() and
                            Activities.importBatch.isNotNull() and
                            (Activities.postedAt greaterEq lowest.sort) and
                            upper
                    }
                    .withDistinct()
                    .mapNotNull(::batchKeyOf)
            decide(window)
        }
        return cards.filter { it.isBefore(after) }
    }

    /** Whether any card lies before [lowest]: read over the whole history, only when nothing else says whether a next page exists. */
    fun anyBefore(lowest: SortCursor): Boolean = tx.cardBatches(rows).any { it.isBefore(lowest) }

    private companion object {
        /** Rows past the page size the first read takes, so a few collapsed rows don't cost a second read. */
        const val PAGE_MARGIN = 10

        /** How much each further read grows. */
        const val READ_GROWTH = 2

        /** The largest read. */
        const val MAX_READ = 2000

        /** Batches decided in one statement, each an `OR` term. */
        const val DECIDE_CHUNK = 100
    }
}

/** Whether this card's position (latest post time, then key) is strictly before [cursor] in the timeline's descending order. */
internal fun CardBatch.isBefore(cursor: SortCursor?): Boolean = cursor.admitsBefore(postedAt, key)

/** The rows [batches]' cards stand for, which the timeline leaves out; nothing when there are no cards. */
internal fun collapsedInto(batches: List<CardBatch>): Op<Boolean> =
    if (batches.isEmpty()) Op.FALSE else backfilled() and inBatches(batches.map { it.batchKey })

/** Rows not collapsed into any of [batches]' cards. A row in no batch is tested apart, since `NOT` of its null comparison is null. */
internal fun notCollapsedInto(batches: List<CardBatch>): Op<Boolean> =
    if (batches.isEmpty()) Op.TRUE else Activities.importBatch.isNull() or not(collapsedInto(batches))

/**
 * [batch]'s card as its viewer sees it, from the same backfilled [rows] that [cardBatches] counted: the count, start range, sports and
 * distance from every one, and routes from the latest started that have one in their own record.
 */
internal fun JdbcTransaction.importCardView(batch: CardBatch, rows: Op<Boolean>, author: ProfileViewBasic): ImportCardView {
    val inBatch = rows and backfilled() and (Activities.authorDid eq batch.author) and (Activities.importBatch eq batch.batch)
    val members =
        Activities.select(Activities.startedAt, Activities.sport, Activities.distance)
            .where { inBatch }
            .map { Triple(it[Activities.startedAt], it[Activities.sport], it[Activities.distance]) }
    val routes =
        Activities.select(Activities.record)
            .where { inBatch }
            .orderBy(Activities.startedAt to SortOrder.DESC, Activities.uri to SortOrder.DESC)
            .limit(ROUTE_CANDIDATES)
            .asSequence()
            .mapNotNull { routeOf(it[Activities.record]) }
            .take(ImportCardView.MAX_ROUTES)
            .toList()
    val sports = members.groupingBy { it.second }.eachCount().entries.sortedWith(compareBy({ -it.value }, { it.key }))
    val distances = members.mapNotNull { it.third }
    return ImportCardView(
        author = author,
        batch = batch.batch,
        count = members.size.toLong(),
        earliestStartedAt = Instant.fromEpochMilliseconds(members.minOf { it.first }),
        latestStartedAt = Instant.fromEpochMilliseconds(members.maxOf { it.first }),
        sports = sports.map { SportCount(it.key, count = it.value.toLong()) },
        distance = distances.takeIf { it.isNotEmpty() }?.sum(),
        routes = routes.ifEmpty { null },
        postedAt = Instant.fromEpochMilliseconds(batch.postedAt),
    )
}

/** Latest started rows read for a card's routes, since not every activity has one. */
private const val ROUTE_CANDIDATES = 20

private fun routeOf(record: String): CardRoute? =
    try {
        AtJson.decodeFromString(ActivityRecord.serializer(), record).let { r ->
            r.polyline?.let { CardRoute(it, polylineGaps = r.polylineGaps) }
        }
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
