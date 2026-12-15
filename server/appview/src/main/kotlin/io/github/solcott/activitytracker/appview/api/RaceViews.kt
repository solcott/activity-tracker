@file:Suppress("TooManyFunctions") // Races' rules (organizers, courses, states), finishes, boards and the athlete's own races.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.ClubEventRaceCourse
import io.github.solcott.activitytracker.appview.db.ClubEventRaces
import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.LeaderboardBrackets
import io.github.solcott.activitytracker.appview.db.Organizations
import io.github.solcott.activitytracker.appview.db.RaceOptIns
import io.github.solcott.activitytracker.appview.db.SegmentBoardEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.segments.Tracks
import io.github.solcott.activitytracker.appview.segments.boardRowsVisibleTo
import io.github.solcott.activitytracker.appview.segments.linksOf
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityRace
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.LeaderboardAgeGroup
import io.github.solcott.activitytracker.lexicon.app.LeaderboardGender
import io.github.solcott.activitytracker.lexicon.app.LeaderboardWeightClass
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RaceEntry
import io.github.solcott.activitytracker.lexicon.app.RaceFinish
import io.github.solcott.activitytracker.lexicon.app.RaceSegmentView
import io.github.solcott.activitytracker.lexicon.app.RaceState
import io.github.solcott.activitytracker.lexicon.app.RaceView
import io.github.solcott.activitytracker.lexicon.app.RaceViewerState
import io.github.solcott.activitytracker.lexicon.app.SegmentBoard
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.clampText
import io.github.solcott.activitytracker.lexicon.app.ranked
import io.github.solcott.activitytracker.lexicon.app.unranked
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.of
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.notInList
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

// Races (clubs/race-events) and their boards (segments/race-boards), read when served. A race counts only while its club is a race
// organizer ([raceOrganizerClubs]) and its course keeps a segment ([countedRaces]); a finish is assembled from the efforts segment boards
// rank (`segment_board_efforts`), so whatever keeps an effort off a segment board keeps it off a race board, and only efforts the viewer
// may see on a board ([boardRowsVisibleTo], blocks and withholding included) make one.

/** A race as served: its event, club, window and the course segments that count, in order. */
internal data class CountedRace(
    val event: String,
    val club: String,
    val windowStart: Long,
    val windowEnd: Long,
    val course: List<CourseSegment>,
)

/** A course segment that counts: live, ranked and of the event's sport group. */
internal data class CourseSegment(val uri: String, val name: String, val distanceM: Long, val line: String?)

/** One athlete's finish: one activity over the full course, timed from its first effort's start to its last's end. */
internal data class Finish(val athlete: String, val activity: String, val board: String, val startedAt: Long, val elapsedS: Long)

/** A board effort on a course segment, as a finish reads it. */
private data class CourseEffort(
    val id: String,
    val segment: String,
    val athlete: String,
    val activity: String,
    val board: String,
    val startedAt: Long,
    val elapsedS: Long,
)

/** Those of [clubs] that are race organizers: of kind `raceOrganizer`, or with a counted link to a `raceOrganizer` account. */
internal fun JdbcTransaction.raceOrganizerClubs(clubs: Collection<String>): Set<String> {
    if (clubs.isEmpty()) return emptySet()
    val own =
        clubs.distinct().inChunks { chunk ->
            Clubs.select(Clubs.did).where { (Clubs.did inList chunk) and (Clubs.kind eq ClubKind.RACE_ORGANIZER) }.map { it[Clubs.did] }
        }
    val links = linksOf(clubs = clubs.filter { it !in own })
    val raceOrgs =
        links
            .map { it.org }
            .distinct()
            .inChunks { chunk ->
                Organizations.select(Organizations.did)
                    .where { (Organizations.did inList chunk) and (Organizations.kind eq OrganizationKind.RACE_ORGANIZER) }
                    .map { it[Organizations.did] }
            }
            .toSet()
    return own.toSet() + links.filter { it.org in raceOrgs }.map { it.club }
}

/**
 * The races among [events] (event rows of `club_events`) that count: a valid race row, its club a race organizer, and a course left with a
 * segment once those that aren't live, ranked and of the event's sport group are dropped. By event URI.
 */
@Suppress("ReturnCount") // Each reason a race doesn't count ends the read early.
internal fun JdbcTransaction.countedRaces(events: List<ResultRow>): Map<String, CountedRace> {
    if (events.isEmpty()) return emptyMap()
    val byUri = events.associateBy { it[ClubEvents.uri] }
    val races =
        byUri.keys.toList().inChunks { chunk ->
            ClubEventRaces.select(ClubEventRaces.columns).where { ClubEventRaces.eventUri inList chunk }.toList()
        }
    if (races.isEmpty()) return emptyMap()
    val organizers = raceOrganizerClubs(races.map { it[ClubEventRaces.clubDid] })
    val kept = races.filter { it[ClubEventRaces.clubDid] in organizers }
    if (kept.isEmpty()) return emptyMap()
    val course =
        kept
            .map { it[ClubEventRaces.eventUri] }
            .inChunks { chunk ->
                ClubEventRaceCourse.select(ClubEventRaceCourse.columns).where { ClubEventRaceCourse.eventUri inList chunk }.toList()
            }
            .groupBy({ it[ClubEventRaceCourse.eventUri] }, { it[ClubEventRaceCourse.position] to it[ClubEventRaceCourse.segmentUri] })
    val segments = rankedSegments(course.values.flatten().map { it.second })
    return kept
        .mapNotNull { race ->
            val uri = race[ClubEventRaces.eventUri]
            val sport = byUri[uri]?.get(ClubEvents.sportGroup) ?: return@mapNotNull null
            val counted =
                course[uri]
                    .orEmpty()
                    .sortedBy { it.first }
                    .mapNotNull { (_, segment) -> segments[segment]?.takeIf { it.first == sport }?.second }
            if (counted.isEmpty()) return@mapNotNull null
            uri to CountedRace(uri, race[ClubEventRaces.clubDid], race[ClubEventRaces.windowStart], race[ClubEventRaces.windowEnd], counted)
        }
        .toMap()
}

/** Each of [uris] that is an active, ranked segment (as segment boards rank them), with its sport group, by URI. */
private fun JdbcTransaction.rankedSegments(uris: List<String>): Map<String, Pair<String, CourseSegment>> =
    uris
        .distinct()
        .inChunks { chunk ->
            Segments.select(Segments.uri, Segments.sport, Segments.currentName, Segments.distanceM, Segments.line)
                .where { (Segments.uri inList chunk) and rankedSegment() and servedToAll(Segments.authorDid, Segments.uri, Segments.cid) }
                .map { row ->
                    val line = SegmentGeometry.decodePolyline(row[Segments.line])?.takeIf { it.size >= 2 }?.let(TrackMath::encodePoints)
                    row[Segments.uri] to
                        (row[Segments.sport] to CourseSegment(row[Segments.uri], row[Segments.currentName], row[Segments.distanceM], line))
                }
        }
        .toMap()

/** As segment boards' `rankable()`: an active segment of a ranked kind outside the unranked groups, or a ranked track. */
private fun rankedSegment(): Op<Boolean> =
    (Segments.status eq SegmentStatus.ACTIVE) and
        (((Segments.kind inList SegmentKind.ranked) and (Segments.sport notInList SegmentSportGroup.unranked)) or Tracks.rankedSql())

/** A race's state at [now]: cancelled whatever its window when [status] is, else by the window. */
internal fun raceState(race: CountedRace, status: String?, now: Long): String =
    when {
        CalendarEventStatus.of(status) == CalendarEventStatus.CANCELLED -> RaceState.CANCELLED
        now < race.windowStart -> RaceState.UPCOMING
        now < race.windowEnd -> RaceState.LIVE
        else -> RaceState.RESULTS
    }

/** How long after a window's end an effort of a finish that started inside it may still be read. */
private val FINISH_GRACE = 1.days

/**
 * The finishes over [race]'s course among efforts [visible] admits, by [athletes] when given, on [activities] when given: per activity, the
 * fastest way through its efforts in course order (each starting no earlier than the one before, never the same effort twice), the first
 * starting inside the window, all of one board type.
 */
internal fun JdbcTransaction.finishesOf(
    race: CountedRace,
    visible: Op<Boolean>,
    athletes: Collection<String>? = null,
    activities: Collection<String>? = null,
): List<Finish> {
    if (athletes != null && athletes.isEmpty()) return emptyList()
    val segments = race.course.map { it.uri }.distinct()
    var where =
        (SegmentBoardEfforts.segmentUri inList segments) and
            (SegmentBoardEfforts.startedAt greaterEq race.windowStart) and
            (SegmentBoardEfforts.startedAt less race.windowEnd + FINISH_GRACE.inWholeMilliseconds) and
            visible
    if (athletes != null) where = where and (SegmentBoardEfforts.authorDid inList athletes.distinct())
    if (activities != null) where = where and (SegmentBoardEfforts.activityUri inList activities.distinct())
    val efforts =
        SegmentBoardEfforts.select(
                SegmentBoardEfforts.id,
                SegmentBoardEfforts.segmentUri,
                SegmentBoardEfforts.authorDid,
                SegmentBoardEfforts.activityUri,
                SegmentBoardEfforts.board,
                SegmentBoardEfforts.startedAt,
                SegmentBoardEfforts.elapsedS,
            )
            .where { where }
            .map {
                CourseEffort(
                    it[SegmentBoardEfforts.id],
                    it[SegmentBoardEfforts.segmentUri],
                    it[SegmentBoardEfforts.authorDid],
                    it[SegmentBoardEfforts.activityUri],
                    it[SegmentBoardEfforts.board],
                    it[SegmentBoardEfforts.startedAt],
                    it[SegmentBoardEfforts.elapsedS],
                )
            }
    val course = race.course.map { it.uri }
    return efforts.groupBy { it.activity }.mapNotNull { (_, its) -> fastestThrough(course, its, race) }
}

/** The fastest finish through [course] among one activity's [efforts], or null when there's none. */
private fun fastestThrough(course: List<String>, efforts: List<CourseEffort>, race: CountedRace): Finish? {
    val ordered = efforts.sortedWith(compareBy({ it.startedAt }, { it.id }))
    val firsts = ordered.withIndex().filter { (_, e) -> e.segment == course.first() && e.startedAt < race.windowEnd }
    return firsts
        .mapNotNull { (index, first) ->
            var at = index
            val picked = mutableListOf(first)
            for (segment in course.drop(1)) {
                // The earliest effort on the next segment after the last one picked, of the same board type.
                val next =
                    (at + 1 until ordered.size).firstOrNull { ordered[it].segment == segment && ordered[it].board == first.board }
                        ?: return@mapNotNull null
                at = next
                picked += ordered[next]
            }
            val last = picked.last()
            val end = last.startedAt + last.elapsedS * MS_PER_SECOND
            Finish(first.athlete, first.activity, first.board, first.startedAt, (end - first.startedAt) / MS_PER_SECOND)
        }
        .minByOrNull { it.elapsedS }
}

/** Each athlete's fastest of [finishes], fastest first, ties by when they started, then by athlete. */
internal fun fastestPerAthlete(finishes: List<Finish>): List<Finish> =
    finishes
        .groupBy { it.athlete }
        .map { (_, its) -> its.minWith(compareBy({ it.elapsedS }, { it.startedAt })) }
        .sortedWith(compareBy({ it.elapsedS }, { it.startedAt }, { it.athlete }))

/** Competition ranks for [ordered] (fastest first): equal times share a rank, and the next skips. */
internal fun ranksOf(ordered: List<Finish>): List<Int> {
    var rank = 0
    return ordered.mapIndexed { i, finish ->
        if (i == 0 || finish.elapsedS != ordered[i - 1].elapsedS) rank = i + 1
        rank
    }
}

/** The athletes who chose to be shown on [event]'s results. */
internal fun JdbcTransaction.optedIn(event: String): Set<String> =
    RaceOptIns.select(RaceOptIns.athleteDid).where { RaceOptIns.eventUri eq event }.map { it[RaceOptIns.athleteDid] }.toSet()

/** [viewer]'s own opt-in records, by event, among [events]: the first by URI for each. */
internal fun JdbcTransaction.ownOptIns(viewer: Did, events: Collection<String>): Map<String, String> =
    if (events.isEmpty()) emptyMap()
    else
        RaceOptIns.select(RaceOptIns.eventUri, RaceOptIns.uri)
            .where { (RaceOptIns.athleteDid eq viewer.value) and (RaceOptIns.eventUri inList events.distinct()) }
            .map { it[RaceOptIns.eventUri] to it[RaceOptIns.uri] }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, uris) -> uris.min() }

/** Of [athletes], those whose brackets match every one of [ageGroup], [weightClass] and [gender] given; all when none is. */
internal fun JdbcTransaction.inBrackets(athletes: Set<String>, ageGroup: String?, weightClass: String?, gender: String?): Set<String> {
    val filters =
        listOf(
                Triple(ageGroup, LeaderboardAgeGroup.all, LeaderboardBrackets.ageGroup),
                Triple(weightClass, LeaderboardWeightClass.all, LeaderboardBrackets.weightClass),
                Triple(gender, LeaderboardGender.all, LeaderboardBrackets.gender),
            )
            .mapNotNull { (value, known, column) ->
                value?.let {
                    if (it !in known) invalidRequest("Unknown bracket $it")
                    column eq it
                }
            }
    if (filters.isEmpty() || athletes.isEmpty()) return athletes
    return athletes
        .toList()
        .inChunks { chunk ->
            LeaderboardBrackets.select(LeaderboardBrackets.did)
                .where { filters.fold<Op<Boolean>, Op<Boolean>>(LeaderboardBrackets.did inList chunk) { all, filter -> all and filter } }
                .map { it[LeaderboardBrackets.did] }
        }
        .toSet()
}

/** Board efforts [viewer] may see on a race board: as on segment boards, the athlete's tier, blocks and withholding. */
internal fun raceBoardRows(viewer: Did): Op<Boolean> = boardRowsVisibleTo(viewer)

/** The listed finishes of [race] [viewer] may see, each athlete's fastest, fastest first: opted-in athletes only. */
internal fun JdbcTransaction.listedFinishes(race: CountedRace, viewer: Did, extra: Op<Boolean> = Op.TRUE): List<Finish> =
    fastestPerAthlete(finishesOf(race, raceBoardRows(viewer) and extra, athletes = optedIn(race.event)))

/** [viewer]'s own fastest finish in [race]'s window, whether or not they're listed. */
internal fun JdbcTransaction.ownFinish(race: CountedRace, viewer: Did): Finish? =
    fastestPerAthlete(finishesOf(race, raceBoardRows(viewer), athletes = listOf(viewer.value))).firstOrNull()

/** [race] as an event view's `race` for [viewer], in [status], at [now]. */
internal fun JdbcTransaction.raceViewOf(race: CountedRace, status: String?, viewer: Did, now: Long): RaceView {
    val listed = listedFinishes(race, viewer)
    val optIn = ownOptIns(viewer, listOf(race.event))[race.event]
    val own = ownFinish(race, viewer)
    return RaceView(
        course = race.course.map { RaceSegmentView(AtUri(it.uri), name = it.name, distanceMeters = it.distanceM.toInt(), line = it.line) },
        windowStart = Instant.fromEpochMilliseconds(race.windowStart),
        windowEnd = Instant.fromEpochMilliseconds(race.windowEnd),
        state = raceState(race, status, now),
        listedCount = listed.size,
        viewer =
            RaceViewerState(
                shownOnResults = optIn != null,
                optIn = optIn?.let(::AtUri),
                finish = own?.toView(),
                rank = listed.indexOfFirst { it.athlete == viewer.value }.takeIf { it >= 0 }?.let { ranksOf(listed)[it] },
            ),
    )
}

internal fun Finish.toView() =
    RaceFinish(AtUri(activity), startedAt = Instant.fromEpochMilliseconds(startedAt), elapsedSeconds = elapsedS.toInt())

/** A finish with its competition rank on a board. */
internal data class RankedFinish(val finish: Finish, val rank: Int)

/** [page]'s finishes and ranks as views, with [profiles] by DID. */
internal fun raceEntries(page: List<RankedFinish>, profiles: Map<String, ProfileViewBasic>) = page.map { (finish, rank) ->
    RaceEntry(rank, athlete = profiles[finish.athlete] ?: unknownProfile(finish.athlete), finish = finish.toView())
}

/** [requested] (a [SegmentBoard] type, or null for the busiest); `InvalidRequest` when unknown. */
internal fun requestedRaceBoard(requested: String?): String? {
    if (requested != null && requested !in SegmentBoard.all) invalidRequest("Unknown board $requested")
    return requested
}

private const val MS_PER_SECOND = 1000L

/**
 * For [viewer]'s own [activities]: the races they may see whose full course one of them finished in the window, each with its time and
 * whether they chose to be shown (segments/race-boards "The choice wherever the racer is"), at most [MAX_ACTIVITY_RACES] each. Served to
 * the athlete alone: callers pass only activities [viewer] wrote.
 */
@Suppress("ReturnCount") // Each step that finds nothing ends the read early.
internal fun JdbcTransaction.ownRacesOf(viewer: Did, activities: List<String>): Map<String, List<ActivityRace>> {
    if (activities.isEmpty()) return emptyMap()
    val segments =
        SegmentBoardEfforts.select(SegmentBoardEfforts.segmentUri)
            .where { (SegmentBoardEfforts.activityUri inList activities) and (SegmentBoardEfforts.authorDid eq viewer.value) }
            .withDistinct()
            .map { it[SegmentBoardEfforts.segmentUri] }
    if (segments.isEmpty()) return emptyMap()
    val events =
        segments
            .inChunks { chunk ->
                ClubEventRaceCourse.select(ClubEventRaceCourse.eventUri)
                    .where { ClubEventRaceCourse.segmentUri inList chunk }
                    .withDistinct()
                    .map { it[ClubEventRaceCourse.eventUri] }
            }
            .distinct()
    if (events.isEmpty()) return emptyMap()
    val rows = events.inChunks { chunk ->
        ClubEvents.selectAll().where { (ClubEvents.uri inList chunk) and ClubEvents.cid.isNotNull() and eventNotTakenDown() }.toList()
    }
    val seen =
        rows
            .map { it[ClubEvents.clubDid] }
            .distinct()
            .filter { club -> shownClubRow(club, viewer)?.let { eventAudience(it, viewer) } != null }
            .toSet()
    val shown = rows.filter { it[ClubEvents.clubDid] in seen }
    val races = countedRaces(shown)
    if (races.isEmpty()) return emptyMap()
    val optIns = ownOptIns(viewer, races.keys)
    val names = shown.associate { it[ClubEvents.uri] to ActivityRecord.clampText(it[ClubEvents.name].orEmpty(), MAX_RACE_NAME_GRAPHEMES) }
    return races.values
        .flatMap { race ->
            finishesOf(race, raceBoardRows(viewer), athletes = listOf(viewer.value), activities = activities).map { finish ->
                finish.activity to
                    ActivityRace(
                        AtUri(race.event),
                        name = names[race.event].orEmpty(),
                        elapsedSeconds = finish.elapsedS.toInt(),
                        shownOnResults = optIns[race.event] != null,
                        optIn = optIns[race.event]?.let(::AtUri),
                    )
            }
        }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, its) -> its.sortedBy { it.name }.take(MAX_ACTIVITY_RACES) }
}

private const val MAX_ACTIVITY_RACES = 10
private const val MAX_RACE_NAME_GRAPHEMES = 120
