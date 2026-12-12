package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.ClubGoals
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.CLUB_GOAL_MAX_DAYS
import io.github.solcott.activitytracker.lexicon.app.ClubGoalMeasure
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.clubGoalMeasureFits
import io.github.solcott.activitytracker.lexicon.app.goalDate
import io.github.solcott.activitytracker.lexicon.graphemeCount
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonObject
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.upsert

/** The longest span a club goal may cover, in days counting both ends. */
internal const val MAX_CLUB_GOAL_DAYS = CLUB_GOAL_MAX_DAYS

/** The club goal at [rkey] in [club]'s repo, by its repo-style URI. */
internal fun clubGoalUri(club: Did, rkey: String): String = AtUri.of(club, Nsid.CLUB_GOAL, rkey).value

/**
 * The club's goal [rkey] (goals/club-goals), from the club's own copy of its club space only: a member's copy is never read for it, since
 * only the club's owners and admins hold the session that writes the club's own. Untrusted: a goal whose name is too long, whose dates
 * don't parse or run backwards or past [MAX_CLUB_GOAL_DAYS], whose sport isn't a club sport, whose measure is unknown, whose target isn't
 * positive, or that counts distance or climbing for "other" (which has neither) isn't indexed, and any earlier version goes with it, so a
 * rule it now breaks can't keep it served.
 *
 * Once the stored span has passed everywhere, the target it had then is frozen in [ClubGoals.targetAtEnd], so a later rewrite can't turn a
 * miss into a met.
 */
@Suppress("LongParameterList") // The record and where it came from.
internal fun JdbcTransaction.upsertClubGoal(club: Did, rkey: String, cid: String, json: JsonObject, now: Long) {
    val uri = clubGoalUri(club, rkey)
    val goal = runCatching { AtJson.decodeFromJsonElement(ClubGoalRecord.serializer(), json).also(::requireValid) }.getOrNull()
    if (goal == null) {
        ClubGoals.deleteWhere { ClubGoals.uri eq uri }
        return
    }
    val startDay = goalDate(goal.start)?.toEpochDays()
    val endDay = goalDate(goal.end)?.toEpochDays()
    if (startDay == null || endDay == null) return // requireValid refused it already; this is only for the compiler.
    val stored = ClubGoals.select(ClubGoals.endDay, ClubGoals.target, ClubGoals.targetAtEnd).where { ClubGoals.uri eq uri }.singleOrNull()
    val frozen = stored?.let { row ->
        row[ClubGoals.targetAtEnd] ?: row[ClubGoals.target].takeIf { row[ClubGoals.endDay] < lastEndedDay(now) }
    }
    ClubGoals.upsert {
        it[ClubGoals.uri] = uri
        it[clubDid] = club.value
        it[ClubGoals.rkey] = rkey
        it[ClubGoals.cid] = cid
        it[name] = goal.name
        it[measure] = goal.measure
        it[sport] = goal.sport
        it[target] = goal.target.toLong()
        it[targetAtEnd] = frozen
        it[ClubGoals.startDay] = startDay
        it[ClubGoals.endDay] = endDay
        it[endedAt] = goal.endedAt?.toEpochMilliseconds()
        it[createdAt] = goal.createdAt.toEpochMilliseconds()
        it[record] = AtJson.encodeToString(JsonObject.serializer(), json)
        it[indexedAt] = now
    }
}

private fun requireValid(goal: ClubGoalRecord) {
    require(
        goal.name.isNotBlank() &&
            graphemeCount(goal.name) <= ClubGoalRecord.MAX_NAME_GRAPHEMES &&
            goal.name.length <= ClubGoalRecord.MAX_NAME_LENGTH,
    ) {
        "club goal name"
    }
    require(goal.measure in ClubGoalMeasure.all) { "club goal measure" }
    require(goal.sport == null || goal.sport in ClubStatSport.all) { "club goal sport" }
    require(goal.target > 0) { "club goal target" }
    val start = requireNotNull(goalDate(goal.start)) { "club goal start" }
    val end = requireNotNull(goalDate(goal.end)) { "club goal end" }
    require(end >= start && start.daysUntil(end) < MAX_CLUB_GOAL_DAYS) { "club goal span" }
    // "Other" sums only moving time and counts: its activities have no distance or climbing that means anything together.
    require(clubGoalMeasureFits(goal.measure, goal.sport)) {
        "club goal measure for other"
    }
}

/**
 * The latest epoch day that has ended in every time zone at [now]: the day before yesterday in UTC, since a day lasts until 14 hours past
 * its UTC end in the latest zone.
 */
internal fun lastEndedDay(now: Long): Long = Instant.fromEpochMilliseconds(now).toLocalDateTime(TimeZone.UTC).date.toEpochDays() - 2

/** The club's goal [rkey] deleted. */
internal fun JdbcTransaction.deleteClubGoal(club: Did, rkey: String) {
    ClubGoals.deleteWhere { (clubDid eq club.value) and (ClubGoals.rkey eq rkey) }
}

/** The rkeys of [club]'s indexed goals, for a backfill to drop what its club space no longer lists. */
internal fun JdbcTransaction.clubGoalRkeys(club: Did): Set<String> =
    ClubGoals.select(ClubGoals.rkey).where { ClubGoals.clubDid eq club.value }.map { it[ClubGoals.rkey] }.toSet()

/** Every goal of [club], when its account goes. */
internal fun JdbcTransaction.deleteClubGoalsOf(club: Did) {
    ClubGoals.deleteWhere { clubDid eq club.value }
}
