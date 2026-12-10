package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.Follows
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.math.ceil
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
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
 * floor guessed from a few rows of each author ([perAuthor]), then the authors' rows above it, checked against the page. Both reads give
 * the same rows. The floor reads a few rows of every followed author, so which read is faster depends on how many athletes the viewer
 * follows and how deep the page is (measured at 100,000 athletes, docs/perf/appview-read-path.md): per author on every page up to
 * [PER_AUTHOR_ALWAYS] follows, after the [firstPage] up to [PER_AUTHOR_MAX], and never above it. Called inside the request's transaction;
 * [read]'s `where` must already limit rows to the viewer and their follows.
 */
internal class TimelineWalk(private val viewer: String, private val firstPage: Boolean) {
    /** How many athletes the viewer effectively follows, each once: two follow records of one athlete are one author. */
    private val follows: Long
        get() = authors.size - 1L

    /**
     * The viewer's effective follows of others: a follow of themself is left out, since the viewer is counted on their own, so no author is
     * counted twice in [perAuthor]'s floor.
     */
    private fun followedByViewer(): Op<Boolean> = effectivelyFollowing(viewer) and (Follows.subjectDid neq viewer)

    /** The first [limit] rows of [where] past [before] (a keyset condition), newest first. */
    fun read(where: Op<Boolean>, before: Op<Boolean>, limit: Int): List<ResultRow> =
        if (forced ?: perAuthorFaster()) {
            perAuthor(where, before, limit)
        } else {
            newest(Activities.selectAll(), where and before, limit).toList()
        }

    /**
     * [author] among the viewer and their follows, named, up to [PER_AUTHOR_MAX] follows: redundant with the timeline's own author
     * condition, but it lets a rarer table such as `posts` be read through its `(author_did, sort_at)` index rather than walked whole by
     * position (timeline-at-scale D6). Always true above that.
     */
    fun named(author: Column<String>): Op<Boolean> = if (forced == false || follows > PER_AUTHOR_MAX) Op.TRUE else author inList authors

    /** The athletes the viewer effectively follows, each once, then the viewer: read once per request (timeline-p95 D4). */
    private val authors: List<String> by lazy {
        Follows.select(Follows.subjectDid).where { followedByViewer() }.withDistinct().map { it[Follows.subjectDid] } + viewer
    }

    /**
     * The athletes the viewer effectively follows, for a statement that [use]s them: the list read once, where [followList] says that
     * statement is no slower with it (measured, docs/perf/appview-read-path.md), else the subquery each statement rebuilds. Above
     * [PER_AUTHOR_MAX] follows, the walk over every activity takes the list only with [FollowUse.HEAVY_ACTIVITIES].
     */
    fun followSet(use: FollowUse): FollowSet {
        val heavy = use == FollowUse.ACTIVITIES && follows > PER_AUTHOR_MAX
        val listed = use in followList && (!heavy || FollowUse.HEAVY_ACTIVITIES in followList)
        return FollowSet(viewer, if (listed) authors.dropLast(1) else null)
    }

    /** The timeline statements that name the viewer's follows, each switched to the list on its own ([followSet]). */
    internal enum class FollowUse {
        /** The activity rows: the walk, the card window and the cards' batches. */
        ACTIVITIES,

        /** [ACTIVITIES] when the viewer follows more than [PER_AUTHOR_MAX], whose walk passes over every activity. */
        HEAVY_ACTIVITIES,

        /** The post rows and the reposts that place a post later. */
        POSTS,

        /** The repost page. */
        REPOSTS,
    }

    private fun perAuthorFaster(): Boolean = follows <= PER_AUTHOR_ALWAYS || (!firstPage && follows <= PER_AUTHOR_MAX)

    /**
     * The page read per author above a floor guessed from each author's newest k rows past [before] in a tier the viewer could be admitted
     * to, read in index order with no other check (timeline-p95 D2): the page's last row is no older than the position at which those rows
     * add up to [limit], had they all been shown. They may not be, since [where] also checks labels, blocks, mutes, recordings, members and
     * cards, so the guess may lie above rows the page needs: a full page above it is still the rule's page (every row of the page is no
     * older than its [limit]-th row, which is above the floor), and a short one doubles k and reads again, at most [FLOOR_TRIES] floors in
     * all and up to k = [limit], and then reads without a floor, since a page that keeps falling short is one the checks thin out, where
     * more guesses only add statements. Too many quiet authors to reach [limit]: the newest of the authors' own [limit]-th rows, since that
     * author alone would fill a page above it, read once however many floors are tried.
     */
    private fun perAuthor(where: Op<Boolean>, before: Op<Boolean>, limit: Int): List<ResultRow> {
        val rows = where and before and (Activities.authorDid inList authors)
        val newestFull = lazy { cutoffs(before, limit).maxOrNull() }
        val k = ceil(limit.toDouble() / (follows + 1)).toInt().coerceIn(1, limit)
        return floored(
            k,
            FLOOR_TRIES,
            limit,
            floorFor = { floorAt(before, it, limit, newestFull) },
            above = { floor -> newest(Activities.selectAll(), rows and (Activities.sortAt greaterEq floor), limit).toList() },
        ) ?: newest(Activities.selectAll(), rows, limit).toList()
    }

    /**
     * [perAuthor]'s full page above the floor for [k], doubling k up to [limit] while a page comes back short, at most [tries] floors; null
     * when no floor gives one.
     */
    private tailrec fun floored(
        k: Int,
        tries: Int,
        limit: Int,
        floorFor: (Int) -> Long?,
        above: (Long) -> List<ResultRow>,
    ): List<ResultRow>? {
        val page = above(floorFor(k) ?: return null)
        return when {
            page.size == limit -> page
            k == limit || tries <= 1 -> null
            else -> floored(minOf(k * 2, limit), tries - 1, limit, floorFor, above)
        }
    }

    /**
     * [perAuthor]'s floor for k: the position at which the authors' [k]-th rows add up to [limit], else [newestFull], the newest of their
     * own [limit]-th rows; none when no author has [limit] rows.
     */
    private fun floorAt(before: Op<Boolean>, k: Int, limit: Int, newestFull: Lazy<Long?>): Long? =
        cutoffs(before, k).sortedDescending().getOrNull((limit + k - 1) / k - 1) ?: (if (k < limit) newestFull.value else null)

    /**
     * Each of the viewer's and their follows' feed position at their [n]-th row past [before] that the viewer could be shown by tier alone
     * (any of the viewer's own; public, Followers and Mutuals of the athletes they follow), newest first; none with fewer. One entry per
     * author, however many follow records name them, since [perAuthor]'s floor counts entries as authors.
     */
    private fun cutoffs(before: Op<Boolean>, n: Int): List<Long> {
        val shareable = Activities.visibility inList SHAREABLE_TIERS
        val cutoff = wrapAsExpression<Number>(cutoffOf(before and shareable and (Activities.authorDid eq Follows.subjectDid), n))
        val followed =
            Follows.select(Follows.subjectDid, cutoff)
                .where { followedByViewer() }
                .withDistinct()
                .map { it[Follows.subjectDid] to it[cutoff] }
                .distinctBy { it.first }
                .mapNotNull { it.second?.toLong() }
        val own = cutoffOf(before and (Activities.authorDid eq viewer), n).singleOrNull()?.get(Activities.sortAt)
        return followed + listOfNotNull(own)
    }

    /** The feed position of the [limit]-th row of [where], newest first; no row when there are fewer. */
    private fun cutoffOf(where: Op<Boolean>, limit: Int): Query = newest(Activities.select(Activities.sortAt), where, 1).offset(limit - 1L)

    private fun newest(query: Query, where: Op<Boolean>, limit: Int): Query =
        query.keysetPage(where, Activities.sortAt, Activities.uri, cursor = null, pageSize = limit)

    internal companion object {
        /** The tiers a followed athlete's row may be shown at: anything else is theirs alone. */
        private val SHAREABLE_TIERS = listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS)

        /** The most floors [perAuthor] tries before reading without one. */
        private const val FLOOR_TRIES = 3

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

        /**
         * The statements that read the follow list rather than the subquery ([followSet]); the load harness sets it to measure each. At
         * 100,000 athletes the list made the post and repost reads faster for every viewer, and the activity reads slower for some (the
         * walk over every activity by 2.5 times), so only the first two take it (docs/perf/appview-read-path.md).
         */
        @Volatile internal var followList: Set<FollowUse> = setOf(FollowUse.POSTS, FollowUse.REPOSTS)
    }
}
