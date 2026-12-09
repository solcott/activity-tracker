package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.Follows
import kotlin.math.ceil
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.countDistinct
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.wrapAsExpression
import org.jetbrains.exposed.v1.jdbc.Query
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * Reads a timeline's activity rows newest first (feed position, then URI) for [viewer], whose rows come only from themself and the athletes
 * they effectively follow (timeline-at-scale D5). Walking every activity by feed position and keeping the followed authors' rows costs
 * little for someone following many athletes, whose rows turn up often, and a great deal for someone following a few quiet ones: the walk
 * passes everyone else's activities to find theirs. So the page may be read per author instead, through `(author_did, sort_at)`: first a
 * floor the page can't reach below ([perAuthor]), from a few rows of each author, then the authors' rows above it. Both reads give the same
 * rows. The floor reads every followed author's rows, so which read is faster depends on how many athletes the viewer follows and how deep
 * the page is (measured at 100,000 athletes, docs/perf/appview-read-path.md): per author on every page up to [PER_AUTHOR_ALWAYS] follows,
 * after the [firstPage] up to [PER_AUTHOR_MAX], and never above it. Called inside the request's transaction; [read]'s `where` must already
 * limit rows to the viewer and their follows.
 */
internal class TimelineWalk(private val viewer: String, private val firstPage: Boolean) {
    /** How many athletes the viewer effectively follows, each once: two follow records of one athlete are one author. */
    private val follows: Long by lazy {
        val count = Follows.subjectDid.countDistinct()
        Follows.select(count).where { followedByViewer() }.single()[count]
    }

    /**
     * The viewer's effective follows of others: a follow of themself is left out, since the viewer is counted on their own, so no author is
     * counted twice in [perAuthor]'s floor.
     */
    private fun followedByViewer(): Op<Boolean> = (Follows.authorDid eq viewer) and (Follows.subjectDid neq viewer) and effectiveFollow()

    /** The first [limit] rows of [where], newest first. */
    fun read(where: Op<Boolean>, limit: Int): List<ResultRow> =
        if (forced ?: perAuthorFaster()) perAuthor(where, limit) else newest(Activities.selectAll(), where, limit).toList()

    /**
     * [author] among the viewer and their follows, named, up to [PER_AUTHOR_MAX] follows: redundant with the timeline's own author
     * condition, but it lets a rarer table such as `posts` be read through its `(author_did, sort_at)` index rather than walked whole by
     * position (timeline-at-scale D6). Always true above that.
     */
    fun named(author: Column<String>): Op<Boolean> =
        if (forced == false || follows > PER_AUTHOR_MAX) {
            Op.TRUE
        } else {
            val followed = Follows.select(Follows.subjectDid).where { followedByViewer() }.map { it[Follows.subjectDid] }
            author inList (followed + viewer)
        }

    private fun perAuthorFaster(): Boolean = follows <= PER_AUTHOR_ALWAYS || (!firstPage && follows <= PER_AUTHOR_MAX)

    private fun perAuthor(where: Op<Boolean>, limit: Int): List<ResultRow> {
        // Each author's newest k rows, k enough for the authors together to fill a page: the page's last row is no older than the
        // position at which those rows add up to [limit], so nothing older is read. Too many quiet authors to get there: the newest of
        // the authors' own [limit]-th rows, since that author alone fills a page above it.
        val k = ceil(limit.toDouble() / (follows + 1)).toInt().coerceIn(1, limit)
        val kth = cutoffs(where, k)
        val floor = kth.mapNotNull { it.second }.sortedDescending().getOrNull((limit + k - 1) / k - 1) ?: newestFull(where, k, limit)
        val authors = Activities.authorDid inList kth.map { it.first }
        val byAuthor = if (floor == null) authors else authors and (Activities.sortAt greaterEq floor)
        return newest(Activities.selectAll(), where and byAuthor, limit).toList()
    }

    /** The newest of the authors' [limit]-th rows: none when [k] already was [limit], or no author has that many. */
    private fun newestFull(where: Op<Boolean>, k: Int, limit: Int): Long? =
        if (k < limit) cutoffs(where, limit).mapNotNull { it.second }.maxOrNull() else null

    /**
     * Each of the viewer's and their follows' feed position at their [n]-th row of [where], newest first; null with fewer. One entry per
     * author, however many follow records name them, since [perAuthor]'s floor counts entries as authors.
     */
    private fun cutoffs(where: Op<Boolean>, n: Int): List<Pair<String, Long?>> {
        val cutoff = wrapAsExpression<Number>(cutoffOf(where and (Activities.authorDid eq Follows.subjectDid), n))
        val followed =
            Follows.select(Follows.subjectDid, cutoff)
                .where { followedByViewer() }
                .withDistinct()
                .map { it[Follows.subjectDid] to it[cutoff] }
                .distinctBy { it.first }
        val own = cutoffOf(where and (Activities.authorDid eq viewer), n).singleOrNull()?.get(Activities.sortAt)
        return followed.map { (author, at) -> author to at?.toLong() } + (viewer to own)
    }

    /** The feed position of the [limit]-th row of [where], newest first; no row when there are fewer. */
    private fun cutoffOf(where: Op<Boolean>, limit: Int): Query = newest(Activities.select(Activities.sortAt), where, 1).offset(limit - 1L)

    private fun newest(query: Query, where: Op<Boolean>, limit: Int): Query =
        query.where { where }.orderBy(Activities.sortAt to SortOrder.DESC, Activities.uri to SortOrder.DESC).limit(limit)

    internal companion object {
        /** Follows up to which reading per author is faster on every page. */
        const val PER_AUTHOR_ALWAYS = 50L

        /** Follows up to which reading per author is faster past the first page; above it, the walk over every activity always is. */
        const val PER_AUTHOR_MAX = 500L

        /** Null for the measured choice; a test or the load harness forces per author (true) or the walk over every activity (false). */
        @Volatile internal var forced: Boolean? = null

        /**
         * Whether the timeline checks tiers with [timelineVisibleTo]; the load harness turns it off to measure it (timeline-at-scale D3).
         */
        @Volatile internal var scopedAdmits: Boolean = true
    }
}
