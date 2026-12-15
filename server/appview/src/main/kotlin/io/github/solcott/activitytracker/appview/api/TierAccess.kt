package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.Follows
import io.github.solcott.activitytracker.appview.db.TierRow
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.rank
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.jdbc.select

/**
 * Rows a [viewer] may see, by the tier in [visibility] and the athlete in [author], as the managing app admits readers to each tier space
 * ([SpaceAccess]): public to anyone, followers to effective followers, mutuals to effective follows both ways, and everything to the
 * athlete, except that two athletes in a block see nothing of each other. An unknown tier admits only the athlete. A null viewer sees
 * public rows only. Rows of an account that isn't served, or of a [record] taken down at [cid], are the athlete's alone ([served]); a query
 * over another table than `activities` names its own activity column as [record], with no [cid]. With [viewerSets] the same rules read the
 * viewer's follows and blocks as sets ([admitsBySets]), for a query whose per-row checks Postgres misjudges.
 */
@Suppress("LongParameterList") // The tier's columns, and how to check the viewer's graph.
internal fun visibleTo(
    viewer: Did?,
    visibility: Column<String> = Activities.visibility,
    author: Column<String> = Activities.authorDid,
    record: Column<String>? = Activities.uri,
    cid: Column<String>? = Activities.cid,
    viewerSets: Boolean = false,
): Op<Boolean> =
    when {
        viewer == null -> (visibility eq Visibility.PUBLIC) and served(null as Expression<String>?, author, record, cid)
        viewerSets -> admitsBySets(viewer.value, visibility, author) and served(stringParam(viewer.value), author, record, cid)
        else -> admits(stringParam(viewer.value), visibility, author) and served(stringParam(viewer.value), author, record, cid)
    }

/**
 * Rows the athlete in [viewer], a column of the outer query, may see: [visibleTo] for a viewer that varies per row, such as a like's giver.
 * Public rows admit everyone, so their viewers are never looked up.
 */
internal fun visibleTo(
    viewer: Column<String>,
    visibility: Column<String> = Activities.visibility,
    author: Column<String> = Activities.authorDid,
    record: Column<String>? = Activities.uri,
    cid: Column<String>? = Activities.cid,
): Op<Boolean> = admits(viewer, visibility, author) and served(viewer, author, record, cid)

/** The rows of a [TierRow] table [viewer] may see: [visibleTo] over its tier, author and served record, by [viewerSets] when asked. */
internal fun TierRow.rowsVisibleTo(viewer: Did?, viewerSets: Boolean = false): Op<Boolean> =
    visibleTo(viewer, visibility, authorDid, servedRecord, servedCid, viewerSets)

/**
 * [visibleTo] for a timeline's rows (timeline-at-scale D3), whose authors are [viewer] or athletes they effectively follow: an effective
 * follow holds no block either way ([effectiveFollow]), so [admits]' follower and block checks already hold, and only Mutuals' follow back
 * is checked per row. Only for rows limited to those authors ([ownOrFollowed]); `RuleParityTest` compares it with [visibleTo] over them.
 */
internal fun timelineVisibleTo(viewer: Did): Op<Boolean> {
    val me = stringParam(viewer.value)
    val author = Activities.authorDid
    val followedBack = followExists(author, me)
    return tierAdmits(
        me,
        TierTests.of(Activities.visibility),
        author,
        follower = Op.TRUE,
        followedBack = followedBack,
        unblocked = Op.TRUE,
    ) and served(me, author, Activities.uri, Activities.cid)
}

/** A viewer in a block with the athlete ([blocked]) is admitted to nothing of theirs, Public included. */
private fun admits(viewer: Expression<String>, visibility: Column<String>, author: Column<String>): Op<Boolean> =
    tierAdmits(
        viewer,
        TierTests.of(visibility),
        author,
        follower = followExists(viewer, author),
        followedBack = followExists(author, viewer),
        unblocked = not(blocked(viewer, author)),
    )

/**
 * [admits] for a known [viewer], by the same rules, with the viewer's effective follows ([effectivelyFollowedBy]), effective followers
 * ([effectiveFollowersOf]) and blocks either way ([notBlockedBySets]) read as uncorrelated sets rather than checked per row. Postgres reads
 * each set once and estimates it from statistics, where the per-row `EXISTS` chains make it guess one row and pick nested loops that can
 * take 18 s (Mayors, docs/perf/appview-read-path.md, problem 2). For a viewer who follows thousands the sets can make other plans worse, so
 * queries opt in one at a time.
 */
private fun admitsBySets(viewer: String, visibility: Column<String>, author: Column<String>): Op<Boolean> =
    admitsBySets(viewer, TierTests.of(visibility), author)

/**
 * [admitsBySets] over rows whose tier [tiers] tests, for a table that holds its tier as something other than a [Visibility] string: the
 * board efforts' levels (`segments/BoardEfforts.kt`).
 */
internal fun admitsBySets(viewer: String, tiers: TierTests, author: Column<String>): Op<Boolean> =
    tierAdmits(
        stringParam(viewer),
        tiers,
        author,
        follower = author inSubQuery effectivelyFollowedBy(viewer),
        followedBack = author inSubQuery effectiveFollowersOf(viewer),
        unblocked = notBlockedBySets(viewer, author),
    )

/**
 * The tier rule both forms share, given how each reads the graph: public to anyone, followers to an effective [follower], mutuals to one
 * [followedBack] too, everything to the athlete, and nothing at all unless [unblocked].
 */
@Suppress("LongParameterList") // The tier's columns and the three reads of the viewer's graph.
private fun tierAdmits(
    viewer: Expression<String>,
    tiers: TierTests,
    author: Column<String>,
    follower: Op<Boolean>,
    followedBack: Op<Boolean>,
    unblocked: Op<Boolean>,
): Op<Boolean> =
    (tiers.public or (author eq viewer) or (tiers.followers and follower) or (tiers.mutuals and follower and followedBack)) and unblocked

/**
 * The tiers that admit anyone but the athlete: every known tier but Only me, the three [TierTests] reads. A row at any other tier, known or
 * not, is the athlete's alone. Club stats count only these, posts live only at these, and the timeline's per-author floor reads only these.
 */
internal val SHARED_TIERS = listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS)

/**
 * Whether a row is at the [public], [followers] or [mutuals] tier, as predicates over its columns; a row at none of them is the athlete's
 * alone. [of] reads a [Visibility] column, where an unknown value is at none.
 */
internal class TierTests(val public: Op<Boolean>, val followers: Op<Boolean>, val mutuals: Op<Boolean>) {
    companion object {
        fun of(visibility: Column<String>) =
            TierTests(visibility eq Visibility.PUBLIC, visibility eq Visibility.FOLLOWERS, visibility eq Visibility.MUTUALS)
    }
}

/** [author]'s effective follow of [subject] ([effectivelyFollows]), correlated to the outer query's columns: whose follow admits a tier. */
private fun followExists(author: Expression<String>, subject: Expression<String>): Op<Boolean> =
    exists(Follows.select(Follows.uri).where { effectivelyFollows(author, subject) })

/**
 * The narrowest of an activity's [copies] that list something by tier (its ticks or its gear, one per origin and listing): the highest
 * [Visibility.rank] of [visibility], a tie going to the activity record over a details record ([listedIn], `record` after `details`), then
 * to the later [origin], so every read of the same copies picks the same one.
 */
internal fun <T> narrowestListing(copies: Iterable<T>, visibility: (T) -> String, listedIn: (T) -> String, origin: (T) -> String): T =
    copies.maxWith(compareBy<T> { Visibility.rank(visibility(it)) }.thenBy(listedIn).thenBy(origin))
