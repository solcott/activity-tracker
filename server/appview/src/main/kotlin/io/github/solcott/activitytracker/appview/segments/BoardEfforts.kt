package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.LabelValues
import io.github.solcott.activitytracker.appview.api.effectiveFollowersOf
import io.github.solcott.activitytracker.appview.api.effectivelyFollowedBy
import io.github.solcott.activitytracker.appview.api.labelledUntil
import io.github.solcott.activitytracker.appview.api.notBlockedBySets
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.SegmentBoardEfforts
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.SegmentTracks
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.excludedFromLeaderboards
import io.github.solcott.activitytracker.appview.db.hidesFromLeaderboards
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SegmentBoard
import io.github.solcott.activitytracker.lexicon.app.Visibility
import org.jetbrains.exposed.v1.core.Case
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.intLiteral
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.longLiteral
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringLiteral
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select

// The efforts segment boards rank (dev/appview-read-path): `segment_board_efforts`, derived here alone, from the same predicates the rule
// was written with, and read by every leaderboard, Mayors board, activity rank and trail leader (`api/SegmentViews.kt`).
//
// Every writer of what a row derives from refreshes the row's scope in its own transaction:
// - `segment_efforts`: the matcher's `replaceEfforts` and tier update (`SegmentMatcher`), and every delete through `deleteEfforts`
//   (`SegmentElevation`), which `rewriteEfforts`, `dropSegmentUseOf…` and the segment deletes use, deleting the efforts' rows with them.
// - `activities`, details and streams (visibility, sport, cid, delete): every indexed write and delete, through `activityChanged`
//   (`index/MatchInputs.kt`): by activity. `dropSpace` deletes through the same path.
// - `segment_tracks` (`leaderboard_excluded`): the segment track upsert (`SegmentIndex`): by activity; a track's delete drops its
//   efforts.
// - `segment_prefs` (`hide_from_leaderboards`): its upsert and delete (`SegmentIndex`): by author.
// - `actors.status`: account events (`Indexer.account`) and `deleteActor`: by author.
// - `labels`: `LabelStore`'s upsert, negation and delete: by author for a DID, by activity for an activity URI. An expiry needs no write:
//   `withheld_until` lapses at `exp`.
// - `segments`: a changed line or sport (and so distance) and a delete drop the segment's efforts through `deleteEfforts`, and a changed
//   kind only re-derives what boards read with the table. Status, kind and served are read with the board, so their writers (status
//   passes, pins, labels on segments) need no refresh.
// - `LabelSources.trusted`: the startup rebuild ([rebuildBoardEffortsIfStale]).

/**
 * [rankable][SegmentViews] less the segment's status: the athlete doesn't hide, the activity isn't excluded, and the effort is plausible.
 */
internal fun rankableEffort(): Op<Boolean> =
    not(hidesFromLeaderboards(SegmentEfforts.authorDid)) and not(excludedFromLeaderboards()) and plausibleEffort()

/** Efforts joined to their activity, segment and segment track: what [rankableEffort] and the board rows read. */
internal fun effortSources() =
    SegmentEfforts.join(Activities, JoinType.INNER, SegmentEfforts.activityUri, Activities.uri)
        .join(Segments, JoinType.INNER, SegmentEfforts.segmentUri, Segments.uri)
        .join(SegmentTracks, JoinType.INNER, SegmentEfforts.trackUri, SegmentTracks.uri)

/**
 * Replaces [scope]'s rows of `segment_board_efforts` with those its sources give now, as of [now]: one delete and one `INSERT … SELECT`
 * over [effortSources] where [rankableEffort] holds. How many rows it wrote.
 */
internal fun JdbcTransaction.refreshBoardEfforts(scope: BoardScope, now: Long = System.currentTimeMillis()): Int {
    val source: Op<Boolean> =
        when (scope) {
            is BoardScope.Activity -> {
                SegmentBoardEfforts.deleteWhere { activityUri eq scope.uri }
                SegmentEfforts.activityUri eq scope.uri
            }
            is BoardScope.Author -> {
                SegmentBoardEfforts.deleteWhere { authorDid eq scope.did }
                SegmentEfforts.authorDid eq scope.did
            }
            is BoardScope.Segment -> {
                SegmentBoardEfforts.deleteWhere { segmentUri eq scope.uri }
                SegmentEfforts.segmentUri eq scope.uri
            }
            BoardScope.Everything -> {
                SegmentBoardEfforts.deleteAll()
                Op.TRUE
            }
        }
    val rows =
        effortSources()
            .select(
                SegmentEfforts.id,
                SegmentEfforts.segmentUri,
                SegmentEfforts.authorDid,
                SegmentEfforts.activityUri,
                boardOfEffort(),
                SegmentEfforts.elapsedS,
                SegmentEfforts.startedOn,
                SegmentEfforts.startedAt,
                narrowestTier(SegmentEfforts.visibility, Activities.visibility),
                withheldUntil(now),
            )
            .where { source and rankableEffort() }
    return SegmentBoardEfforts.insert(
        rows,
        listOf(
            SegmentBoardEfforts.id,
            SegmentBoardEfforts.segmentUri,
            SegmentBoardEfforts.authorDid,
            SegmentBoardEfforts.activityUri,
            SegmentBoardEfforts.board,
            SegmentBoardEfforts.elapsedS,
            SegmentBoardEfforts.startedOn,
            SegmentBoardEfforts.startedAt,
            SegmentBoardEfforts.tier,
            SegmentBoardEfforts.withheldUntil,
        ),
    ) ?: 0
}

/** [refreshBoardEfforts] for each of [activities]. */
internal fun JdbcTransaction.refreshBoardEffortsOf(activities: Collection<String>) {
    activities.distinct().forEach { refreshBoardEfforts(BoardScope.Activity(it)) }
}

/**
 * After labels on [subjects] changed: each athlete's rows for an account DID, each activity's for an activity URI. Labels on anything else
 * (segments, proposals, profiles) don't touch these rows.
 */
internal fun JdbcTransaction.refreshBoardEffortsLabelled(subjects: Collection<String>) {
    for (subject in subjects) {
        when {
            subject.startsWith("did:") -> refreshBoardEfforts(BoardScope.Author(subject))
            runCatching { AtUri(subject).collection }.getOrNull() == Nsid.FEED_ACTIVITY -> refreshBoardEfforts(BoardScope.Activity(subject))
        }
    }
}

/**
 * Rows of `segment_board_efforts` [viewer] may see: each row's tier against what the viewer is to its athlete (themself; an effective
 * follower; one followed back too; in a block either way, admitted to nothing), read as sets of the viewer's follows and blocks, and
 * nothing withheld at [now] but their own. Signed out, public rows not withheld. The same rule as `Place.usesVisibleTo` gives over the
 * source tables, since admission is downward closed and [narrowestTier] keeps the narrower of the two tiers it checks.
 */
internal fun boardRowsVisibleTo(viewer: Did?, now: Long = System.currentTimeMillis()): Op<Boolean> {
    val tier = SegmentBoardEfforts.tier
    val author = SegmentBoardEfforts.authorDid
    val open = SegmentBoardEfforts.withheldUntil.isNull() or (SegmentBoardEfforts.withheldUntil lessEq now)
    if (viewer == null) return (tier eq TIER_PUBLIC) and open
    val me = viewer.value
    val follower = author inSubQuery effectivelyFollowedBy(me)
    val admitted =
        (tier eq TIER_PUBLIC) or
            ((tier eq TIER_FOLLOWERS) and follower) or
            ((tier eq TIER_MUTUALS) and follower and (author inSubQuery effectiveFollowersOf(me)))
    return (author eq me) or (admitted and notBlockedBySets(me, author) and open)
}

/** An effort's board type: [SegmentBoard.E_BIKE] for an e-bike effort, else its activity's sport. */
private fun boardOfEffort(): Expression<String> =
    Case().When(SegmentEfforts.eBike eq true, stringLiteral(SegmentBoard.E_BIKE)).Else(Activities.sport)

/** The narrower of tiers [a] and [b] as a level: public 0, followers 1, mutuals 2, anything else (only me, unknown) 3. */
private fun narrowestTier(a: Column<String>, b: Column<String>): Expression<Int> {
    fun both(levels: List<String>) = (a inList levels) and (b inList levels)
    return Case()
        .When(both(listOf(Visibility.PUBLIC)), intLiteral(TIER_PUBLIC.toInt()))
        .When(both(listOf(Visibility.PUBLIC, Visibility.FOLLOWERS)), intLiteral(TIER_FOLLOWERS.toInt()))
        .When(both(listOf(Visibility.PUBLIC, Visibility.FOLLOWERS, Visibility.MUTUALS)), intLiteral(TIER_MUTUALS.toInt()))
        .Else(intLiteral(TIER_SELF.toInt()))
}

/**
 * Until when an effort is withheld from everyone but its athlete, as of [now]: for good while the account isn't active (`actors.status`),
 * else until the trusted `!takedown` and `!hide` labels on the account and the activity lapse; null when nothing withholds it. As `served`
 * and `unhidden` judge the effort and its activity row together, a label naming another version of the activity counts too.
 */
private fun withheldUntil(now: Long): Expression<Long> {
    val inactive = exists(Actors.select(Actors.did).where { (Actors.did eq SegmentEfforts.authorDid) and Actors.status.isNotNull() })
    val labels =
        labelledUntil(
            listOf(SegmentEfforts.authorDid, SegmentEfforts.activityUri),
            listOf(LabelValues.TAKEDOWN, LabelValues.HIDE),
            now,
        )
    // Exposed types a CASE by its branches' type, which doesn't admit a nullable one; the SQL is the same either way.
    @Suppress("UNCHECKED_CAST") val otherwise = (labels ?: Op.nullOp<Long>()) as Expression<Long>
    return Case().When(inactive, longLiteral(Long.MAX_VALUE)).Else(otherwise)
}

internal const val TIER_PUBLIC: Short = 0
internal const val TIER_FOLLOWERS: Short = 1
internal const val TIER_MUTUALS: Short = 2
internal const val TIER_SELF: Short = 3
