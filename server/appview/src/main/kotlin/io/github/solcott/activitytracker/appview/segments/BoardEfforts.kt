package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.appview.api.LabelValues
import io.github.solcott.activitytracker.appview.api.TierTests
import io.github.solcott.activitytracker.appview.api.accountInactive
import io.github.solcott.activitytracker.appview.api.admitsBySets
import io.github.solcott.activitytracker.appview.api.labelledUntil
import io.github.solcott.activitytracker.appview.api.signedOutHidden
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.CourseBoardHolds
import io.github.solcott.activitytracker.appview.db.SegmentBoardEfforts
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.SegmentTracks
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.onBoardsByConsent
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.SegmentBoard
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.rank
import org.jetbrains.exposed.v1.core.Case
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.div
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.intLiteral
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.longLiteral
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringLiteral
import org.jetbrains.exposed.v1.core.times
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.Query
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
// - `course_board_holds` (`race_tier`): `refreshCourseHolds` (`CourseGrants.kt`), by segment and time range ([refreshBoardEffortsIn]),
//   called from course-grant decisions, event and event-details indexing and deletes, and club and organization changes that can end a
//   club's being a race organizer. `segment_efforts.race_visibility` is written with `visibility`, so the tier writers above cover it.
//
// Every write of these rows first holds its athletes' `actors` rows ([lockBoardAuthors]), so writers that share rows (an athlete's prefs
// and one of their activities, the matcher and the indexer, a rebuild and anything) run one after the other.

/**
 * [rankable][SegmentViews] less the segment's status: the athlete doesn't hide, the activity isn't excluded, and the effort is plausible.
 */
internal fun rankableEffort(): Op<Boolean> = onBoardsByConsent(SegmentEfforts.authorDid) and plausibleEffort()

/** Efforts joined to their activity and segment. */
internal fun visibleEfforts() =
    SegmentEfforts.join(Activities, JoinType.INNER, SegmentEfforts.activityUri, Activities.uri)
        .join(Segments, JoinType.INNER, SegmentEfforts.segmentUri, Segments.uri)

/** [visibleEfforts] with their segment track: what [rankableEffort] and the board rows read. */
internal fun effortSources() = visibleEfforts().join(SegmentTracks, JoinType.INNER, SegmentEfforts.trackUri, SegmentTracks.uri)

/**
 * Holds [authors]' `actors` rows (every row when null) until the transaction ends, in DID order, before any of their board rows is deleted
 * or written, as `recomputeStatTotals` does for totals. Two transactions refreshing rows of one athlete then run one after the other, the
 * second deleting what the first committed, instead of both inserting the same efforts and the second failing on the key.
 */
internal fun JdbcTransaction.lockBoardAuthors(authors: Collection<String>?) {
    if (authors != null && authors.isEmpty()) return
    val rows = if (authors == null) Actors.select(Actors.did) else Actors.select(Actors.did).where { Actors.did inList authors.distinct() }
    val _ = rows.orderBy(Actors.did).forUpdate().toList()
}

/**
 * Replaces [scope]'s rows of `segment_board_efforts` with those its sources give now, as of [now], holding its athletes first
 * ([lockBoardAuthors]): one delete and one `INSERT … SELECT` of [boardRowsOf]. How many rows it wrote.
 */
internal fun JdbcTransaction.refreshBoardEfforts(scope: BoardScope, now: Long = System.currentTimeMillis()): Int {
    val source: Op<Boolean> =
        when (scope) {
            BoardScope.Everything -> {
                lockBoardAuthors(null)
                SegmentBoardEfforts.deleteAll()
                Op.TRUE
            }
            is BoardScope.Keyed -> {
                lockBoardAuthors(listOf(scope.author))
                SegmentBoardEfforts.deleteWhere { scope.rows eq scope.value }
                scope.efforts eq scope.value
            }
        }
    return SegmentBoardEfforts.insert(boardRowsOf(source, now), BOARD_COLUMNS) ?: 0
}

/** What [refreshBoardEfforts] writes for the efforts [source] selects, as of [now]: [BOARD_COLUMNS]' values, in order. */
internal fun boardRowsOf(source: Op<Boolean>, now: Long): Query =
    effortSources().select(boardRowValues(now)).where { source and rankableEffort() }

/** The values of [BOARD_COLUMNS] for an effort over [effortSources], as of [now], in the same order. */
internal fun boardRowValues(now: Long): List<Expression<*>> =
    listOf(
        SegmentEfforts.id,
        SegmentEfforts.segmentUri,
        SegmentEfforts.authorDid,
        SegmentEfforts.activityUri,
        BOARD_OF_EFFORT,
        SegmentEfforts.elapsedS,
        SegmentEfforts.startedOn,
        SegmentEfforts.startedAt,
        narrowestTier(SegmentEfforts.visibility, Activities.visibility),
        withheldUntil(now),
        RANK_MS_OF_EFFORT,
        RACE_TIER_OF_EFFORT,
    )

/** Every column of `segment_board_efforts`, in the order [boardRowValues] gives them. */
internal val BOARD_COLUMNS =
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
        SegmentBoardEfforts.rankMs,
        SegmentBoardEfforts.raceTier,
    )

/**
 * After labels on [subjects] changed: each athlete's rows for an account DID, each activity's for an activity URI, holding every athlete
 * named first, in order. Labels on anything else (segments, proposals, profiles) don't touch these rows.
 */
internal fun JdbcTransaction.refreshBoardEffortsLabelled(subjects: Collection<String>) {
    val scopes = subjects.mapNotNull { subject ->
        when {
            subject.startsWith("did:") -> BoardScope.Author(subject)
            runCatching { AtUri(subject).collection }.getOrNull() == Nsid.FEED_ACTIVITY -> BoardScope.Activity(subject)
            else -> null
        }
    }
    lockBoardAuthors(scopes.map { it.author })
    scopes.forEach { refreshBoardEfforts(it) }
}

/**
 * Rows of `segment_board_efforts` [viewer] may see: each row's level read as its tier by the tier rule `visibleTo` reads its sets with
 * ([admitsBySets]: the athlete; an effective follower; one followed back too; nothing across a block), and nothing withheld at [now] but
 * their own. Signed out, public rows not withheld, of athletes who haven't opted out ([signedOutHidden]). The same rule as
 * `Place.usesVisibleTo` gives over the source tables, since admission is downward closed and [narrowestTier] keeps the narrower of the two
 * tiers it checks.
 */
internal fun boardRowsVisibleTo(viewer: Did?, now: Long = System.currentTimeMillis()): Op<Boolean> {
    val tier = SegmentBoardEfforts.tier
    val author = SegmentBoardEfforts.authorDid
    val open = SegmentBoardEfforts.withheldUntil.isNull() or (SegmentBoardEfforts.withheldUntil lessEq now)
    // Signed out, an athlete who opted out of being shown then is on no board, so ranks count without them (profile/signed-out-visibility).
    if (viewer == null) return (tier eq TIER_PUBLIC) and open and not(signedOutHidden(author))
    val levels = TierTests(tier eq TIER_PUBLIC, tier eq TIER_FOLLOWERS, tier eq TIER_MUTUALS)
    return admitsBySets(viewer.value, levels, author) and (open or (author eq viewer.value))
}

/** An effort's board type: [SegmentBoard.E_BIKE] for an e-bike effort, else its activity's sport. */
private val BOARD_OF_EFFORT: Expression<String> =
    Case().When(SegmentEfforts.eBike eq true, stringLiteral(SegmentBoard.E_BIKE)).Else(Activities.sport)

/**
 * What an effort's row ranks by, in milliseconds (segments/lap-tracks): a track's best lap down to the tenth, else its elapsed seconds ×
 * 1000, so a run's order is its elapsed time's. A track effort with no best lap never ranks ([plausibleEffort]), so its value only fills
 * the column.
 */
internal val RANK_MS_OF_EFFORT: Expression<Long> = run {
    val tenths = SegmentEfforts.bestLapMs.div(MS_PER_TENTH).times(MS_PER_TENTH)
    // Exposed types a CASE by its branches' type, which doesn't admit a nullable one; the SQL is the same either way.
    @Suppress("UNCHECKED_CAST")
    Case()
        .When((Segments.kind eq SegmentKind.TRACK) and SegmentEfforts.bestLapMs.isNotNull(), tenths as Expression<Long>)
        .Else(SegmentEfforts.elapsedS.times(MS_PER_SECOND))
}

/**
 * A row's race tier (segments/segment-leaderboards): when a course hold on its segment holds its start, the narrowest of its tier and its
 * activity's Start time category's (`segment_efforts.race_visibility`, null read as Only me); else null.
 */
private val RACE_TIER_OF_EFFORT: Expression<Int?> = run {
    val held =
        exists(
            CourseBoardHolds.select(CourseBoardHolds.segmentUri).where {
                (CourseBoardHolds.segmentUri eq SegmentEfforts.segmentUri) and
                    (CourseBoardHolds.startsAt lessEq SegmentEfforts.startedAt) and
                    (CourseBoardHolds.endsAt greaterEq SegmentEfforts.startedAt)
            },
        )
    val tier = narrowestTier(SegmentEfforts.visibility, Activities.visibility, SegmentEfforts.raceVisibility)
    // Exposed types a CASE by its branches' type, which doesn't admit a nullable one; the SQL is the same either way.
    @Suppress("UNCHECKED_CAST")
    Case().When(held, tier).Else(Op.nullOp<Int>() as Expression<Int>) as Expression<Int?>
}

private const val MS_PER_TENTH = 100L
private const val MS_PER_SECOND = 1000L

/**
 * The narrower of tiers [a] and [b] as a level, its [Visibility.rank]: the first prefix of [Visibility.all] holding both, anything else
 * (only me, unknown) the last.
 */
private fun narrowestTier(vararg tiers: Column<*>): Expression<Int> {
    val order = Visibility.all
    // Every tier column holds a Visibility string; a null one (an effort's race visibility from before V131) is in no prefix.
    @Suppress("UNCHECKED_CAST")
    fun within(level: Int): Op<Boolean> =
        tiers.map<Column<*>, Op<Boolean>> { (it as Column<String?>) inList order.take(level + 1) }.reduce { all, one -> all and one }
    var levels = Case().When(within(0), intLiteral(0))
    for (level in 1 until order.lastIndex) levels = levels.When(within(level), intLiteral(level))
    return levels.Else(intLiteral(order.lastIndex))
}

/**
 * Until when an effort is withheld from everyone but its athlete, as of [now]: for good while the account isn't active ([accountInactive]),
 * else until the trusted `!takedown` and `!hide` labels on the account and the activity lapse; null when nothing withholds it. As `served`
 * and `unhidden` judge the effort and its activity row together, a label naming another version of the activity counts too.
 */
private fun withheldUntil(now: Long): Expression<Long> {
    val labels =
        labelledUntil(
            listOf(SegmentEfforts.authorDid, SegmentEfforts.activityUri),
            listOf(LabelValues.TAKEDOWN, LabelValues.HIDE),
            now,
        )
    // Exposed types a CASE by its branches' type, which doesn't admit a nullable one; the SQL is the same either way.
    @Suppress("UNCHECKED_CAST") val otherwise = (labels ?: Op.nullOp<Long>()) as Expression<Long>
    return Case().When(accountInactive(SegmentEfforts.authorDid), longLiteral(Long.MAX_VALUE)).Else(otherwise)
}

/** The level a public row is stored at: its [Visibility.rank]. */
internal val TIER_PUBLIC: Short = Visibility.rank(Visibility.PUBLIC).toShort()
internal val TIER_FOLLOWERS: Short = Visibility.rank(Visibility.FOLLOWERS).toShort()
internal val TIER_MUTUALS: Short = Visibility.rank(Visibility.MUTUALS).toShort()
internal val TIER_SELF: Short = Visibility.rank(Visibility.SELF).toShort()
