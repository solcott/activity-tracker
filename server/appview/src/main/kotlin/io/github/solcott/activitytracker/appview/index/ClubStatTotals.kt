package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.api.SHARED_TIERS
import io.github.solcott.activitytracker.appview.api.isMember
import io.github.solcott.activitytracker.appview.api.notRecording
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityMembers
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.AthleteDayTotals
import io.github.solcott.activitytracker.appview.db.AthleteMonthTotals
import io.github.solcott.activitytracker.appview.db.AthleteStatTotalsBuilt
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.ops.drainBatches
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.maxSpeedMmPerS
import io.github.solcott.activitytracker.lexicon.app.of
import java.time.LocalDate
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.notInSubQuery
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.times
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update

// Club stats totals (clubs/club-stats): each athlete's counted activities summed per club sport and local day, and per month, kept true by
// recomputing the days an activity change touched from `activities`, so a replayed or reordered op can't drift them. Membership, the stats
// choices, account takedowns and record takedowns all apply when stats are read (`api/ClubStatsViews.kt`), so nothing here follows them.

/** What a row read under [countsInStats] always has. */
internal const val STAT_SPORT_REQUIRED = "countsInStats admits only rows with a stat sport"
private const val STARTED_ON_REQUIRED = "countsInStats admits only rows with a start day"

/**
 * The current [Activities] row counts in club stats, apart from takedowns: a Public, Followers or Mutuals activity the feeds show on its
 * own (not a second recording of one still indexed, not a valid member of a combined one) with a club sport and a local date, and an
 * average speed within its sport's cap.
 */
internal fun countsInStats(): Op<Boolean> =
    (Activities.visibility inList SHARED_TIERS) and
        notRecording() and
        Activities.statSport.isNotNull() and
        Activities.startedOn.isNotNull() and
        not(isMember()) and
        plausibleSpeed()

/** `time * cap >= distance * 1000` for the sports with a cap, time being moving time or else elapsed; any distance for those without. */
private fun plausibleSpeed(): Op<Boolean> {
    val capped = ClubStatSport.all.mapNotNull { sport -> ClubStatSport.maxSpeedMmPerS(sport)?.let { sport to it } }
    val uncapped = ClubStatSport.all - capped.map { it.first }.toSet()
    val withinCap =
        capped
            .map { (sport, cap) ->
                (Activities.statSport eq sport) and
                    (Activities.distance.isNull() or
                        (Activities.movingTime.isNotNull() and
                            (Activities.movingTime.times(cap.toLong()) greaterEq Activities.distance.times(MM_PER_M))) or
                        (Activities.movingTime.isNull() and
                            Activities.elapsedTime.isNotNull() and
                            (Activities.elapsedTime.times(cap.toLong()) greaterEq Activities.distance.times(MM_PER_M))))
            }
            .reduce { a, b -> a or b }
    return (Activities.statSport inList uncapped) or withinCap
}

/**
 * The local days [activity]'s totals sit on: its own, its claimed members', whose counting follows its claim, and its recordings', whose
 * counting follows whether it's indexed.
 */
internal fun JdbcTransaction.statDaysOf(activity: String): Set<Long> {
    val own = Activities.select(Activities.startedOn).where { Activities.uri eq activity }.mapNotNull { it[Activities.startedOn] }
    val members =
        ActivityMembers.select(ActivityMembers.memberUri)
            .where { ActivityMembers.combinedUri eq activity }
            .map { it[ActivityMembers.memberUri] }
    val memberDays =
        if (members.isEmpty()) emptyList()
        else Activities.select(Activities.startedOn).where { Activities.uri inList members }.mapNotNull { it[Activities.startedOn] }
    val recordingDays =
        Activities.select(Activities.startedOn).where { Activities.recordingOf eq activity }.mapNotNull { it[Activities.startedOn] }
    return (own + memberDays + recordingDays).toSet()
}

/**
 * Rebuilds [author]'s totals for [days] (and the months holding them) from their activities, or every day and month when null. Holds
 * [author]'s `actors` row first, so two recomputes of one athlete (Jetstream's, the space syncer's, the backfill's) run one after the
 * other, each reading the activities the one before committed, instead of both writing totals that miss the other's activity.
 */
internal fun JdbcTransaction.recomputeStatTotals(author: String, days: Set<Long>?) {
    if (days != null && days.isEmpty()) return
    val _ = Actors.select(Actors.did).where { Actors.did eq author }.forUpdate().toList()
    val dayRows =
        Activities.select(listOf(Activities.statSport, Activities.startedOn) + Totals.ACTIVITY_COLUMNS)
            .where { (Activities.authorDid eq author) and countsInStats() }
            .apply { if (days != null) andWhere { Activities.startedOn inList days } }
            .groupBy({
                checkNotNull(it[Activities.statSport]) { STAT_SPORT_REQUIRED } to
                    checkNotNull(it[Activities.startedOn]) { STARTED_ON_REQUIRED }
            }) {
                Totals.ofActivity(it)
            }
            .mapValues { (_, totals) -> totals.sum() }
    AthleteDayTotals.deleteWhere { (did eq author) and (if (days != null) day inList days else Op.TRUE) }
    AthleteDayTotals.batchInsert(dayRows.entries) { (key, totals) ->
        this[AthleteDayTotals.did] = author
        this[AthleteDayTotals.sport] = key.first
        this[AthleteDayTotals.day] = key.second
        this[AthleteDayTotals.distance] = totals.distance
        this[AthleteDayTotals.movingTime] = totals.movingTime
        this[AthleteDayTotals.elevationGain] = totals.elevationGain
        this[AthleteDayTotals.count] = totals.count
    }
    recomputeMonths(author, days?.map(::monthOf)?.toSet())
}

/** Rebuilds [author]'s month totals for [months] (or all) from their day totals. */
private fun JdbcTransaction.recomputeMonths(author: String, months: Set<Long>?) {
    val inMonths: Op<Boolean> =
        months?.map { (AthleteDayTotals.day greaterEq it) and (AthleteDayTotals.day less nextMonthOf(it)) }?.reduce { a, b -> a or b }
            ?: Op.TRUE
    val monthRows =
        AthleteDayTotals.selectAll()
            .where { (AthleteDayTotals.did eq author) and inMonths }
            .groupBy({ it[AthleteDayTotals.sport] to monthOf(it[AthleteDayTotals.day]) }) { Totals.ofDayRow(it) }
            .mapValues { (_, totals) -> totals.sum() }
    AthleteMonthTotals.deleteWhere { (did eq author) and (if (months != null) month inList months else Op.TRUE) }
    AthleteMonthTotals.batchInsert(monthRows.entries) { (key, totals) ->
        this[AthleteMonthTotals.did] = author
        this[AthleteMonthTotals.sport] = key.first
        this[AthleteMonthTotals.month] = key.second
        this[AthleteMonthTotals.distance] = totals.distance
        this[AthleteMonthTotals.movingTime] = totals.movingTime
        this[AthleteMonthTotals.elevationGain] = totals.elevationGain
        this[AthleteMonthTotals.count] = totals.count
    }
}

/** The epoch day of the first day of [day]'s month. */
internal fun monthOf(day: Long): Long = LocalDate.ofEpochDay(day).withDayOfMonth(1).toEpochDay()

/** The epoch day of the first day of the month after the one starting on [month]. */
internal fun nextMonthOf(month: Long): Long = LocalDate.ofEpochDay(month).plusMonths(1).toEpochDay()

/** A club's or an athlete's totals: meters, seconds, meters and activities. */
internal data class Totals(val distance: Long, val movingTime: Long, val elevationGain: Long, val count: Int) {
    operator fun plus(other: Totals) =
        Totals(distance + other.distance, movingTime + other.movingTime, elevationGain + other.elevationGain, count + other.count)

    companion object {
        val ZERO = Totals(0, 0, 0, 0)

        /** The [Activities] columns [ofActivity] reads. */
        val ACTIVITY_COLUMNS: List<Column<*>> =
            listOf(Activities.distance, Activities.movingTime, Activities.elapsedTime, Activities.elevationGain)

        /**
         * One activity's totals from its [Activities] row (read with [ACTIVITY_COLUMNS]): its time is its moving time, or else its elapsed
         * time, the one fallback both indexing and the take-down subtraction use.
         */
        fun ofActivity(row: ResultRow): Totals =
            Totals(
                distance = row[Activities.distance] ?: 0,
                movingTime = row[Activities.movingTime] ?: row[Activities.elapsedTime] ?: 0,
                elevationGain = row[Activities.elevationGain] ?: 0,
                count = 1,
            )

        /** An [AthleteDayTotals] row's totals. */
        fun ofDayRow(row: ResultRow): Totals =
            Totals(
                row[AthleteDayTotals.distance],
                row[AthleteDayTotals.movingTime],
                row[AthleteDayTotals.elevationGain],
                row[AthleteDayTotals.count],
            )

        /** An [AthleteMonthTotals] row's totals. */
        fun ofMonthRow(row: ResultRow): Totals =
            Totals(
                row[AthleteMonthTotals.distance],
                row[AthleteMonthTotals.movingTime],
                row[AthleteMonthTotals.elevationGain],
                row[AthleteMonthTotals.count],
            )
    }
}

/** These totals added up ([Totals.ZERO] when there are none). */
internal fun Iterable<Totals>.sum(): Totals = fold(Totals.ZERO, Totals::plus)

/**
 * Builds stats totals once for activities indexed before club stats (V87): gives every row its club sport, then each athlete not yet built
 * all their totals, one athlete per transaction, so a restart resumes with the athletes left. The indexer keeps them true after. Returns
 * how many athletes it built.
 */
internal suspend fun backfillStatTotals(db: Database): Int {
    db.tx {
        Activities.select(Activities.sport, Activities.subSport)
            .where { Activities.statSport.isNull() }
            .withDistinct()
            .map { it[Activities.sport] to it[Activities.subSport] }
            .forEach { (sport, subSport) ->
                Activities.update({
                    Activities.statSport.isNull() and
                        (Activities.sport eq sport) and
                        (if (subSport == null) Activities.subSport.isNull() else Activities.subSport eq subSport)
                }) {
                    it[statSport] = ClubStatSport.of(sport, subSport)
                }
            }
    }
    // Until a batch finds no athlete left: each one built leaves the selection.
    return drainBatches(1) {
        val authors = db.tx {
            Activities.select(Activities.authorDid)
                .where { Activities.authorDid notInSubQuery AthleteStatTotalsBuilt.select(AthleteStatTotalsBuilt.did) }
                .withDistinct()
                .limit(BACKFILL_BATCH)
                .map { it[Activities.authorDid] }
        }
        for (author in authors) {
            db.tx {
                recomputeStatTotals(author, null)
                AthleteStatTotalsBuilt.insertIgnore { it[did] = author }
            }
        }
        authors.size
    }
}

private const val MM_PER_M = 1_000L
private const val BACKFILL_BATCH = 200
