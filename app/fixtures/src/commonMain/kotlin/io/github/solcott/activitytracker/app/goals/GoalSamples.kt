package io.github.solcott.activitytracker.app.goals

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.fakeClub
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubGoalMeasure
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubGoalState as JoinedClubGoalState
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubGoalViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubLeaderEntry
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubStatsTotal
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.GetClubSpanTotals
import io.github.solcott.activitytracker.lexicon.app.GoalAttempt
import io.github.solcott.activitytracker.lexicon.app.GoalClub
import io.github.solcott.activitytracker.lexicon.app.GoalDayValue
import io.github.solcott.activitytracker.lexicon.app.GoalEvent
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalHistorySummary
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMark
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalMetBy
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalTarget
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.repeats
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.ContentState
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** The goals the screens' samples show, on the spec's Thursday, December 10, 2026 (goals/goals-page). */
object GoalFixtures {
    /** Thursday, in the week of Monday Dec 7 to Sunday Dec 13. */
    val today = LocalDate(2026, 12, 10)
    val weekStart = LocalDate(2026, 12, 7)
    val weekEnd = LocalDate(2026, 12, 13)

    /** What a weekly 40 km goal would have counted in the athlete's last 8 weeks, for the new goal form. */
    val formHistory = persistentListOf(31_000, 44_000, 38_000, 41_000, 29_000, 46_000, 35_000, 40_000)
    private val created = Instant.parse("2026-09-14T12:00:00Z")

    fun uri(rkey: String) = Fixed.uri(Fixed.ALICE, Nsid.GOAL_GOAL, rkey)

    private fun weekly(kind: String, target: Int, measure: String? = GoalMeasure.DISTANCE) =
        GoalRecord(
            kind = kind,
            createdAt = created,
            sports = listOf(Sport.RUN),
            measure = measure,
            every = GoalEvery.WEEK,
            start = "2026-09-14",
            targets = listOf(GoalTarget(from = "2026-09-14", value = target)),
        )

    private fun week(value: Int, target: Int, outcome: String = GoalOutcome.IN_PROGRESS, days: List<String> = emptyList()) =
        GoalPeriodView(
            start = weekStart.toString(),
            end = weekEnd.toString(),
            target = target,
            value = value,
            outcome = outcome,
            countedDays = days,
        )

    /** "Run 40 km a week", 22 km in on Thursday. */
    val runDistance =
        GoalView(
            uri = uri("3kgoalkm"),
            cid = Cid("bafygoalkm"),
            record = weekly(GoalKind.VOLUME, 40_000),
            state = GoalState.ACTIVE,
            visibility = Visibility.SELF,
            current = week(22_000, 40_000, days = listOf("2026-12-07", "2026-12-09")),
            run = 3,
        )

    /** "Run 40 km a week" met on Wednesday's run, which says so (goals/goal-met-marks). */
    val runDistanceMet =
        runDistance.copy(
            record = runDistance.record.copy(sayWhenMet = true),
            current =
                week(41_000, 40_000, outcome = GoalOutcome.MET, days = listOf("2026-12-07", "2026-12-09"))
                    .copy(
                        metBy =
                            GoalMetBy(
                                uri = AtUri("at://did:plc:alice/app.activitytracker.feed.activity/3kfrosty"),
                                startedOn = "2026-12-09",
                                title = "Frosty river loop",
                                sport = ClubStatSport.RUN,
                            ),
                    ),
        )

    /** "3 runs a week", 2 in. */
    val runSessions =
        GoalView(
            uri = uri("3kgoalruns"),
            cid = Cid("bafygoalruns"),
            record = weekly(GoalKind.SESSIONS, 3, measure = null),
            state = GoalState.ACTIVE,
            visibility = Visibility.FOLLOWERS,
            current = week(2, 3, days = listOf("2026-12-07", "2026-12-09")),
        )

    /** [runSessions] with its third run. */
    val runSessionsMet = runSessions.copy(current = week(3, 3, outcome = GoalOutcome.MET, days = listOf("2026-12-07", "2026-12-09")))

    /** "Ride 600 km in December", 248 km in on the 10th. */
    val december =
        GoalView(
            uri = uri("3kgoaldec"),
            cid = Cid("bafygoaldec"),
            record =
                GoalRecord(
                    kind = GoalKind.VOLUME,
                    createdAt = created,
                    sports = listOf(Sport.RIDE),
                    measure = GoalMeasure.DISTANCE,
                    start = "2026-12-01",
                    end = "2026-12-31",
                    targets = listOf(GoalTarget(from = "2026-12-01", value = 600_000)),
                ),
            state = GoalState.ACTIVE,
            visibility = Visibility.SELF,
            current =
                GoalPeriodView(
                    start = "2026-12-01",
                    end = "2026-12-31",
                    target = 600_000,
                    value = 248_000,
                    outcome = GoalOutcome.IN_PROGRESS,
                ),
        )

    /** A marathon on May 2, 2027, in 3:30:00. */
    val marathon =
        GoalView(
            uri = uri("3kgoalmara"),
            cid = Cid("bafygoalmara"),
            record =
                GoalRecord(
                    kind = GoalKind.EVENT,
                    createdAt = created,
                    name = "Salt Lake Marathon",
                    sports = listOf(Sport.RUN),
                    start = "2026-09-14",
                    event = GoalEvent(date = "2027-05-02", distance = 42_195, time = 12_600),
                ),
            state = GoalState.ACTIVE,
            visibility = Visibility.PUBLIC,
        )

    /** "Climb 100,000 m in 2027", paused until resumed. */
    val climb =
        GoalView(
            uri = uri("3kgoalclimb"),
            cid = Cid("bafygoalclimb"),
            record =
                GoalRecord(
                    kind = GoalKind.VOLUME,
                    createdAt = created,
                    name = "Climb 100,000 m in 2027",
                    measure = GoalMeasure.ELEVATION_GAIN,
                    start = "2027-01-01",
                    end = "2027-12-31",
                    targets = listOf(GoalTarget(from = "2027-01-01", value = 100_000)),
                ),
            state = GoalState.PAUSED,
            visibility = Visibility.SELF,
        )

    /** A weekly goal under a name of its athlete's own, too long for one line of a phone. */
    val longName = runDistance.copy(record = runDistance.record.copy(name = "Base miles before the spring half marathon in Ogden"))

    /** "Ride 20,000 km in 2026", 18,420 km in. */
    val bigYear =
        december.copy(
            uri = uri("3kgoalyear"),
            cid = Cid("bafygoalyear"),
            record =
                december.record.copy(
                    start = "2026-01-01",
                    targets = listOf(GoalTarget(from = "2026-01-01", value = 20_000_000)),
                ),
            current = december.current?.copy(start = "2026-01-01", target = 20_000_000, value = 18_420_000),
        )

    /** Carol's Ridge Trail, which [ridgeMark] times. */
    /** Ridge Trail, the segment the mark samples time. */
    val ridgeTrailUri: String = Fixed.uri(Fixed.CAROL, Nsid.FEED_SEGMENT, "3kridge").value
    const val RIDGE_TRAIL_CID: String = "bafyridge"

    /** "Ridge Trail under 4:00 by Jan 31": four attempts, best 4:05, 5 s to go (goals/goal-marks). */
    val ridgeMark =
        GoalView(
            uri = uri("3kgoalridge"),
            cid = Cid("bafygoalridge"),
            record =
                GoalRecord(
                    kind = GoalKind.MARK,
                    createdAt = created,
                    name = "Ridge Trail under 4:00",
                    mark = GoalMark(MarkSubject.SEGMENT_TIME, segment = StrongRef(AtUri(ridgeTrailUri), Cid(RIDGE_TRAIL_CID))),
                    start = "2026-11-02",
                    end = "2027-01-31",
                    targets = listOf(GoalTarget(from = "2026-11-02", value = 240)),
                    sayWhenMet = true,
                ),
            state = GoalState.ACTIVE,
            visibility = Visibility.SELF,
            current =
                GoalPeriodView(
                    start = "2026-11-02",
                    end = "2027-01-31",
                    target = 240,
                    value = 245,
                    outcome = GoalOutcome.IN_PROGRESS,
                    attempts =
                        listOf("2026-11-08" to 262, "2026-11-19" to 251, "2026-11-29" to 249, "2026-12-06" to 245).map { (day, value) ->
                            GoalAttempt(day, value = value)
                        },
                ),
        )

    /** [ridgeMark] once a Saturday ride beat 4:00. */
    val ridgeMarkMet =
        ridgeMark.copy(
            current =
                ridgeMark.current?.copy(
                    value = 238,
                    outcome = GoalOutcome.MET,
                    attempts = ridgeMark.current?.attempts.orEmpty() + GoalAttempt("2026-12-09", value = 238),
                ),
        )

    /** "FTP 260 W": now 248 W, 12 W to go, with no date to reach it by. */
    val ftpMark =
        GoalView(
            uri = uri("3kgoalftp"),
            cid = Cid("bafygoalftp"),
            record =
                GoalRecord(
                    kind = GoalKind.MARK,
                    createdAt = created,
                    mark = GoalMark(MarkSubject.FTP),
                    start = "2026-10-01",
                    targets = listOf(GoalTarget(from = "2026-10-01", value = 260)),
                ),
            state = GoalState.ACTIVE,
            visibility = Visibility.FOLLOWERS,
            current =
                GoalPeriodView(
                    start = "2026-10-01",
                    end = "2026-12-10",
                    target = 260,
                    value = 248,
                    outcome = GoalOutcome.IN_PROGRESS,
                    attempts = listOf(GoalAttempt("2026-10-04", value = 240), GoalAttempt("2026-11-15", value = 248)),
                ),
        )

    /** The last 8 weeks of [runDistance], this one last: met 6 times. */
    val recentWeeks =
        listOf(41_000, 44_000, 36_000, 40_500, 42_000, 47_000, 40_000, 22_000)
            .mapIndexed { i, value ->
                val start = weekStart.plus(DatePeriod(days = (i - 7) * 7))
                GoalPeriodView(
                    start = start.toString(),
                    end = start.plus(DatePeriod(days = 6)).toString(),
                    target = 40_000,
                    value = value,
                    outcome =
                        when {
                            i == 7 -> GoalOutcome.IN_PROGRESS
                            value >= 40_000 -> GoalOutcome.MET
                            else -> GoalOutcome.MISSED
                        },
                )
            }
            .toImmutableList()

    /** Twelve weeks of [runDistance], oldest first: seven met of nine counted, two skipped, one paused, three in a row. */
    val history =
        listOf(
                42_000 to GoalOutcome.MET,
                30_000 to GoalOutcome.MISSED,
                0 to GoalOutcome.SKIPPED,
                41_000 to GoalOutcome.MET,
                44_000 to GoalOutcome.MET,
                0 to GoalOutcome.PAUSED,
                33_000 to GoalOutcome.SKIPPED,
                40_500 to GoalOutcome.MET,
                36_000 to GoalOutcome.MISSED,
                42_000 to GoalOutcome.MET,
                47_000 to GoalOutcome.MET,
                40_000 to GoalOutcome.MET,
            )
            .mapIndexed { i, (value, outcome) ->
                val start = weekStart.plus(DatePeriod(days = (i - 12) * 7))
                GoalPeriodView(
                    start.toString(),
                    end = start.plus(DatePeriod(days = 6)).toString(),
                    target = 40_000,
                    value = value,
                    outcome = outcome,
                )
            }
            .plus(listOfNotNull(runDistance.current))
            .toImmutableList()

    val summary =
        GoalHistorySummary(counted = 9, met = 7, skipped = 2, paused = 1, average = 40_700, best = 47_000, bestStart = "2026-11-23")

    /** December's running total by day. */
    val decemberSeries =
        listOf(0, 32_000, 32_000, 71_000, 71_000, 118_000, 160_000, 160_000, 204_000, 248_000)
            .mapIndexed { i, value ->
                GoalDayValue(LocalDate(2026, 12, i + 1).toString(), value = value)
            }
            .toImmutableList()
}

private fun GoalView.withValue(value: Int) = copy(current = current?.copy(value = value, countedDays = emptyList()))

private fun GoalView.pausedUntil(until: String) =
    copy(state = GoalState.PAUSED, pausedUntil = until, current = current?.copy(outcome = GoalOutcome.PAUSED))

/**
 * Lone Peak Riders' December distance goal for rides (goals/club-goals), at 3,920 of 10,000 km on Dec 10, and the goal Alice joined it
 * with.
 */
object ClubGoalFixtures {
    private const val CLUB = "did:plc:lonepeak"
    private val created = Instant.parse("2026-11-28T08:00:00Z")

    val uri: AtUri = Fixed.uri(Did(CLUB), Nsid.CLUB_GOAL, "3kclubdec")

    /** Friday, December 11, 2026: the day the club goal samples are drawn on. */
    val today = LocalDate(2026, 12, 11)

    /** The span of the December goal. */
    val decemberFirst = LocalDate(2026, 12, 1)
    val decemberLast = LocalDate(2026, 12, 31)

    /** The club's total by day, ten days in. */
    private val days =
        listOf(310_000, 720_000, 1_040_000, 1_480_000, 1_900_000, 2_350_000, 2_710_000, 3_080_000, 3_500_000, 3_920_000)
            .mapIndexed { i, v ->
                GoalDayValue(LocalDate(2026, 12, i + 1).toString(), value = v)
            }
            .toImmutableList()

    /** The goal as a member who joined it is served it: their share, 214 km. */
    val december: ClubGoalView =
        ClubGoalView(
            uri = uri,
            cid = Cid("bafyclubdec"),
            club = fakeClub(did = CLUB),
            record =
                ClubGoalRecord(
                    "10,000 km in December",
                    measure = ClubGoalMeasure.DISTANCE,
                    target = 10_000_000,
                    start = "2026-12-01",
                    end = "2026-12-31",
                    createdAt = created,
                    sport = ClubStatSport.RIDE,
                ),
            status = ClubGoalStatus.IN_PROGRESS,
            period =
                GoalPeriodView("2026-12-01", end = "2026-12-31", target = 10_000_000, value = 3_920_000, outcome = GoalOutcome.IN_PROGRESS),
            days = days,
            contributors = 41,
            joined = 38,
            viewer = ClubGoalViewerState(listed = true, joinedGoal = GoalFixtures.uri("3kjoined"), share = 214_000),
        )

    /** The goal Alice joined it with, Only me. */
    val joined: GoalView =
        GoalView(
            uri = GoalFixtures.uri("3kjoined"),
            cid = Cid("bafyjoined"),
            record =
                GoalRecord(
                    kind = GoalKind.CLUB,
                    createdAt = Instant.parse("2026-12-01T07:00:00Z"),
                    name = "10,000 km in December",
                    club = GoalClub(goal = StrongRef(uri, cid = Cid("bafyclubdec"))),
                ),
            state = GoalState.ACTIVE,
            visibility = Visibility.SELF,
            clubGoal = december,
            clubGoalState = JoinedClubGoalState.SHOWN,
        )

    /** Alice left the club's stats, so her rides count nowhere. */
    val notListed: GoalView = joined.copy(clubGoal = december.copy(viewer = december.viewer?.copy(listed = false, share = null)))

    /** The club deleted the goal. */
    val removed: GoalView = joined.copy(clubGoal = null, clubGoalState = JoinedClubGoalState.REMOVED)
}

/**
 * The feed's goal tiles once met (goals/goals-page): a weekly distance, a weekly count of sessions, and a segment time, with an FTP still
 * to go beside them. Their moments have played, or are to play when [celebrating].
 */
fun goalGlanceMet(celebrating: Boolean = false): GoalGlance {
    val sessions =
        GoalFixtures.runSessions.let { goal ->
            goal.copy(current = goal.current?.let { it.copy(value = it.target, outcome = GoalOutcome.MET) })
        }
    val met = listOf(GoalFixtures.runDistanceMet, sessions, GoalFixtures.ridgeMarkMet)
    return GoalGlance(
        (met + GoalFixtures.ftpMark).toImmutableList(),
        isOwn = true,
        today = GoalFixtures.today,
        units = UnitSystem.Metric,
        celebrating = if (celebrating) met.map { it.uri.value }.toImmutableSet() else persistentSetOf(),
    )
}

/**
 * The feed's goal tiles and the profile's Goals card: two weekly goals and December's, the athlete's own when [isOwn], or with an FTP mark
 * and a segment time after the first in place of the others when [withMarks] (goals/goal-marks), or with the club goal Alice joined after
 * the first when [withClub] (goals/club-goals).
 */
fun goalGlance(isOwn: Boolean = true, withMarks: Boolean = false, withClub: Boolean = false): GoalGlance =
    GoalGlance(
        if (withClub) {
            persistentListOf(GoalFixtures.runDistance, ClubGoalFixtures.joined)
        } else if (withMarks) {
            persistentListOf(GoalFixtures.runDistance, GoalFixtures.ftpMark, GoalFixtures.ridgeMark)
        } else {
            persistentListOf(GoalFixtures.runDistance, GoalFixtures.runSessions, GoalFixtures.december)
        },
        isOwn = isOwn,
        today = GoalFixtures.today,
        units = UnitSystem.Metric,
    )

object GoalsSamples {
    private val page =
        GoalsPage.of(
                listOf(
                    GoalFixtures.runDistance,
                    GoalFixtures.runSessions,
                    GoalFixtures.december,
                    GoalFixtures.marathon,
                    GoalFixtures.climb,
                ),
                GoalFixtures.today,
            )
            .let { it.copy(week = it.week?.copy(recent = GoalFixtures.recentWeeks.toImmutableList())) }

    /** [page] with [GoalFixtures.ridgeMark] and [GoalFixtures.ftpMark] in a Marks card after Events. */
    val withMarks: GoalsPage
        get() =
            GoalsPage.of(
                    listOf(
                        GoalFixtures.runDistance,
                        GoalFixtures.runSessions,
                        GoalFixtures.marathon,
                        GoalFixtures.ridgeMark,
                        GoalFixtures.ftpMark,
                    ),
                    GoalFixtures.today,
                )
                .let { it.copy(week = it.week?.copy(recent = GoalFixtures.recentWeeks.toImmutableList())) }

    /** A page of [goal] alone in a Club card, so the card is on screen in a screenshot, not under the other cards. */
    private fun withClub(goal: GoalView): GoalsPage =
        GoalsPage(week = null, cards = persistentListOf(GoalCard(GoalCardKind.Club, persistentListOf(goal))), paused = persistentListOf())

    private fun withWeek(vararg goals: GoalView): GoalsPage = page.copy(week = page.week?.copy(goals = goals.toList().toImmutableList()))

    private fun state(content: ContentState<GoalsPage?>, isOwn: Boolean = true) =
        GoalsState(content = content, isOwn = isOwn, units = UnitSystem.Metric, today = GoalFixtures.today)

    val loaded: GoalsState
        get() = state(ContentStates.loaded(page))

    val all: Map<String, GoalsState>
        get() =
            contentSamples<GoalsPage?, GoalsState>(null, page) { state(it) } +
                (SampleKind.EMPTY to state(ContentStates.loaded(GoalsPage.of(emptyList(), GoalFixtures.today))))

    /** Beyond [all]: a skipped week, someone else's page and their empty one, a met week whose run says so, and a skip that failed. */
    val variants: Map<String, GoalsState>
        get() {
            val skipped = GoalFixtures.runDistance.copy(current = GoalFixtures.runDistance.current?.copy(outcome = GoalOutcome.SKIPPED))
            return mapOf(
                "skipped" to
                    state(
                        ContentStates.loaded(
                            page.copy(week = page.week?.copy(goals = persistentListOf(skipped, GoalFixtures.runSessions))),
                        ),
                    ),
                "others" to state(ContentStates.loaded(page), isOwn = false),
                // Someone else's page with no goals served to the viewer.
                "othersEmpty" to state(ContentStates.loaded(GoalsPage.of(emptyList(), GoalFixtures.today)), isOwn = false),
                // The week met, and Wednesday's run says so (goals/goal-met-marks).
                "weekMet" to
                    state(
                        ContentStates.loaded(
                            page.copy(
                                week = page.week?.copy(goals = persistentListOf(GoalFixtures.runDistanceMet, GoalFixtures.runSessions)),
                            ),
                        ),
                    ),
                "skipFailed" to loaded.copy(error = UiError(UiError.Kind.SaveGoal, DataError.Network)),
                // A club goal alone (goals/club-goals): one joined, one not listed, one removed.
                "oneClubGoal" to state(ContentStates.loaded(withClub(ClubGoalFixtures.joined))),
                "clubNotListed" to state(ContentStates.loaded(withClub(ClubGoalFixtures.notListed))),
                "clubRemoved" to state(ContentStates.loaded(withClub(ClubGoalFixtures.removed))),
                // No goals, and the club's goal to join (goals/goals-page).
                "fromYourClubs" to
                    state(
                        ContentStates.loaded(
                            GoalsPage.of(emptyList(), GoalFixtures.today)
                                .copy(
                                    fromClubs =
                                        persistentListOf(ClubGoalFixtures.december.copy(viewer = ClubGoalViewerState(listed = true))),
                                ),
                        ),
                    ),
                // Both weekly goals met.
                "allMet" to state(ContentStates.loaded(withWeek(GoalFixtures.runDistanceMet, GoalFixtures.runSessionsMet))),
                // A week that has started with nothing counted.
                "nothingYet" to
                    state(
                        ContentStates.loaded(
                            withWeek(GoalFixtures.runDistance.withValue(0), GoalFixtures.runSessions.withValue(0)),
                        ),
                    ),
                // A goal paused until a date keeps its empty panel in its card (goals/goal-pauses).
                "pausedUntil" to
                    state(
                        ContentStates.loaded(
                            GoalsPage.of(listOf(GoalFixtures.december.pausedUntil("2027-01-04")), GoalFixtures.today),
                        ),
                    ),
                // A name too long for one line, and a five-digit total.
                "longAndLarge" to
                    state(
                        ContentStates.loaded(
                            GoalsPage.of(listOf(GoalFixtures.longName, GoalFixtures.bigYear), GoalFixtures.today),
                        ),
                    ),
                // Two marks after Events (goals/goal-marks).
                "twoMarks" to state(ContentStates.loaded(withMarks)),
                // Every weekly goal paused until Dec 24: the card still opens on a sentence.
                "allPaused" to
                    state(
                        ContentStates.loaded(
                            page.copy(
                                week =
                                    page.week?.copy(
                                        goals =
                                            persistentListOf(GoalFixtures.runDistance, GoalFixtures.runSessions)
                                                .map { goal ->
                                                    goal.copy(
                                                        state = GoalState.PAUSED,
                                                        pausedUntil = "2026-12-24",
                                                        current = goal.current?.copy(outcome = GoalOutcome.PAUSED),
                                                    )
                                                }
                                                .toImmutableList(),
                                    ),
                            ),
                        ),
                    ),
            )
        }
}

/** A club goal's page (goals/club-goals): a member who joined, ranked 9th; one who hasn't; a non-member; and an owner. */
object ClubGoalSamples {
    private fun rider(rank: Int, who: Did, km: Int) =
        ClubLeaderEntry(
            rank,
            actor = fakeProfileBasic(who),
            distance = km * 1_000L,
            movingTime = km * 150L,
            elevationGain = km * 9L,
            count = km / 30,
        )

    private val riders =
        persistentListOf(
            rider(1, Fixed.BOB, 612),
            rider(2, Fixed.CAROL, 540),
            rider(3, Did("did:plc:erin"), 488),
            rider(4, Did("did:plc:dave"), 402),
        )

    private val own = rider(9, Fixed.ALICE, 214)

    private val member = ClubGoalContent(ClubGoalFixtures.december, riders, own)

    private fun state(content: ContentState<ClubGoalContent?>) =
        ClubGoalState(content = content, units = UnitSystem.Metric, today = ClubGoalFixtures.today)

    val loaded: ClubGoalState
        get() = state(ContentStates.loaded(member))

    val all: Map<String, ClubGoalState>
        get() = contentSamples<ClubGoalContent?, ClubGoalState>(null, member) { state(it) }

    /** Beyond [all]: a member who hasn't joined, a non-member, an owner with the menu's every action, and the question before deleting. */
    val variants: Map<String, ClubGoalState>
        get() =
            mapOf(
                "notJoined" to
                    state(
                        ContentStates.loaded(
                            member.copy(goal = ClubGoalFixtures.december.copy(viewer = ClubGoalViewerState(listed = true)), own = null),
                        ),
                    ),
                "nonMember" to state(ContentStates.loaded(ClubGoalContent(ClubGoalFixtures.december.copy(viewer = null)))),
                "owner" to
                    state(
                        ContentStates.loaded(
                            member.copy(
                                goal = ClubGoalFixtures.december.copy(viewer = ClubGoalFixtures.december.viewer?.copy(canManage = true)),
                            ),
                        ),
                    ),
                "confirmingDelete" to state(ContentStates.loaded(member)).copy(confirmingDelete = true),
            )
}

object GoalDetailSamples {
    private val weekly = GoalHistory(GoalFixtures.runDistance, GoalFixtures.history.toImmutableList(), GoalFixtures.summary)
    private val span = GoalHistory(GoalFixtures.december, series = GoalFixtures.decemberSeries.toImmutableList())

    private fun state(content: ContentState<GoalHistory?>, isOwn: Boolean = true) =
        GoalDetailState(content = content, isOwn = isOwn, units = UnitSystem.Metric, today = GoalFixtures.today)

    val loaded: GoalDetailState
        get() = state(ContentStates.loaded(weekly))

    val all: Map<String, GoalDetailState>
        get() = contentSamples<GoalHistory?, GoalDetailState>(null, weekly) { state(it) }

    /** Beyond [all]: a one-span goal, someone else's goal, the Pause or skip list, the question before ending, and a change waiting. */
    val variants: Map<String, GoalDetailState>
        get() =
            mapOf(
                "span" to state(ContentStates.loaded(span)),
                "others" to state(ContentStates.loaded(weekly), isOwn = false),
                "choosingPause" to loaded.copy(choosingPause = true, pauseUntil = LocalDate(2027, 1, 4)),
                "confirmingEnd" to loaded.copy(confirmingEnd = true),
                "saveWaiting" to state(ContentStates.loaded(weekly.copy(saveWaiting = true))),
                // Say when it's met on (goals/goal-met-marks).
                "sayWhenMet" to state(ContentStates.loaded(weekly.copy(goal = GoalFixtures.runDistanceMet))),
                // Paused until a date: its panel is empty.
                "paused" to state(ContentStates.loaded(weekly.copy(goal = GoalFixtures.runDistance.pausedUntil("2027-01-04")))),
                // A mark's attempts, the fifth beating 4:00 (goals/goal-marks).
                "mark" to state(ContentStates.loaded(GoalHistory(GoalFixtures.ridgeMarkMet))),
                // An FTP mark: no Say when it's met.
                "ftpMark" to state(ContentStates.loaded(GoalHistory(GoalFixtures.ftpMark))),
                // Made on Thursday: no week has finished, so History says when the first one ends.
                "firstWeek" to
                    state(
                        ContentStates.loaded(
                            GoalHistory(
                                GoalFixtures.runDistance.copy(
                                    record = GoalFixtures.runDistance.record.copy(start = "2026-12-10"),
                                    run = null,
                                ),
                                periods = listOfNotNull(GoalFixtures.runDistance.current).toImmutableList(),
                            ),
                        ),
                    ),
            )
}

/** The new club goal form (goals/club-goals): December's distance for a Public club, and Change of a goal that has ended. */
object NewClubGoalSamples {
    private val club = fakeClub(did = "did:plc:lonepeak")

    private fun state(
        subject: NewClubGoalSubject? = NewClubGoalSubject(club),
        content: ContentState<NewClubGoalSubject?> = ContentStates.loaded(subject),
        name: String = "10,000 km in December",
        target: String = "10000",
        isNew: Boolean = true,
    ): NewClubGoalState {
        val record = ClubGoalFixtures.december.record.takeIf { name.isNotBlank() && target.isNotBlank() }
        return NewClubGoalState(
            content = content,
            isNew = isNew,
            name = textFieldStateOf(name),
            sport = ClubStatSport.RIDE,
            measure = ClubGoalMeasure.DISTANCE,
            target = textFieldStateOf(target),
            start = ClubGoalFixtures.decemberFirst,
            end = ClubGoalFixtures.decemberLast,
            units = UnitSystem.Metric,
            draft = record,
        )
    }

    val loaded: NewClubGoalState
        get() = state()

    val all: Map<String, NewClubGoalState>
        get() =
            mapOf(
                SampleKind.LOADING to state(content = ContentStates.loading(null)),
                SampleKind.FAILED to state(content = ContentStates.failed(null)),
                SampleKind.LOADED to state(),
                SampleKind.INVALID to state(target = "").copy(incomplete = true),
            )

    /** Beyond [all]: a blank form, a members-only club, Change of an ended goal, and the question before dropping what was entered. */
    val variants: Map<String, NewClubGoalState>
        get() =
            mapOf(
                "blank" to state(name = "", target = ""),
                "privateClub" to state(NewClubGoalSubject(fakeClub(did = "did:plc:lonepeak", visibility = ClubVisibility.PRIVATE))),
                "ended" to state(NewClubGoalSubject(club, ClubGoalFixtures.december.record, ended = true), isNew = false),
                "confirmDiscard" to state().copy(confirmDiscard = true, edited = true),
                // What the club rode in the two 31-day spans before December, under the dates.
                "recentSpans" to state().copy(recentSpans = recentSpans),
            )

    private val recentSpans: GetClubSpanTotals.Output
        get() =
            GetClubSpanTotals.Output(
                31,
                recent = ClubStatsTotal(8_240_000, movingTime = 1_080_000, elevationGain = 96_400, count = 412, members = 38),
                earlier = ClubStatsTotal(9_105_000, movingTime = 1_190_000, elevationGain = 104_800, count = 455, members = 41),
            )
}

object NewGoalSamples {
    private fun state(
        target: String = "40",
        kind: String = GoalKind.VOLUME,
        isNew: Boolean = true,
        incomplete: Boolean = false,
    ): NewGoalState {
        val fields =
            GoalFormFields(
                kind = kind,
                sports = persistentListOf(Sport.RUN),
                measure = GoalMeasure.DISTANCE,
                span = GoalSpan.Repeating,
                every = GoalEvery.WEEK,
                start = null,
                end = null,
                eventDate = LocalDate(2027, 5, 2).takeIf { kind == GoalKind.EVENT },
                target = target,
                eventDistance = if (kind == GoalKind.EVENT) "42.2" else "",
                eventTime = if (kind == GoalKind.EVENT) "3:30:00" else "",
                name = "",
            )
        return NewGoalState(
            content = ContentStates.loaded(Unit),
            isNew = isNew,
            kind = kind,
            sports = persistentListOf(Sport.RUN),
            measure = GoalMeasure.DISTANCE,
            span = GoalSpan.Repeating,
            every = GoalEvery.WEEK,
            start = null,
            end = null,
            eventDate = fields.eventDate,
            target = textFieldStateOf(target),
            eventDistance = textFieldStateOf(fields.eventDistance),
            eventTime = textFieldStateOf(fields.eventTime),
            name = textFieldStateOf(),
            visibility = Visibility.SELF,
            units = UnitSystem.Metric,
            draft = GoalFormTexts.record(fields, UnitSystem.Metric, GoalFixtures.today, Fixed.NOW),
            history = GoalFixtures.formHistory.takeIf { kind != GoalKind.EVENT } ?: persistentListOf(),
            incomplete = incomplete,
            edited = target.isNotEmpty(),
        )
    }

    val loaded: NewGoalState
        get() = state()

    val all: Map<String, NewGoalState>
        get() =
            mapOf(
                SampleKind.LOADING to state().copy(content = ContentStates.loading(Unit)),
                SampleKind.FAILED to state().copy(content = ContentStates.failed(Unit)),
                SampleKind.LOADED to state(),
                SampleKind.INVALID to state(target = "", incomplete = true),
            )

    /**
     * Beyond [all]: a blank form, an event, changing a goal, saving, Say when it's met on, a save that failed, and the question before
     * dropping it.
     */
    val variants: Map<String, NewGoalState>
        get() =
            mapOf(
                "blank" to state(target = ""),
                "event" to state(kind = GoalKind.EVENT),
                "change" to state(isNew = false),
                "saving" to state().copy(saving = true),
                // Say when it's met switched on (goals/goal-met-marks).
                "sayWhenMet" to state().copy(sayWhenMet = true),
                "saveFailed" to state().copy(error = UiError(UiError.Kind.SaveGoal, DataError.Network)),
                "confirmDiscard" to state().copy(confirmDiscard = true),
                // A segment time on a starred segment, with the athlete's best (goals/goal-marks).
                "mark" to markState(MarkSubject.SEGMENT_TIME, "4:00"),
                // A distance time: 5 km, counting runs saved from now on.
                "distanceMark" to markState(MarkSubject.DISTANCE_TIME, "21:30", best = 1_335),
                // An FTP: no Say when it's met.
                "ftpMark" to markState(MarkSubject.FTP, "260", best = 248),
            )

    private val ridge = MarkSegment(GoalFixtures.ridgeTrailUri, GoalFixtures.RIDGE_TRAIL_CID, "Ridge Trail")

    private fun markState(subject: String, target: String, best: Int = 245): NewGoalState {
        val segment = ridge.takeIf { subject == MarkSubject.SEGMENT_TIME }
        val fields =
            GoalFormFields(
                kind = GoalKind.MARK,
                sports = persistentListOf(),
                measure = GoalMeasure.DISTANCE,
                span = GoalSpan.Repeating,
                every = GoalEvery.WEEK,
                start = null,
                end = LocalDate(2027, 3, 31),
                eventDate = null,
                target = target,
                eventDistance = "",
                eventTime = "",
                name = "",
                subject = subject,
                segment = segment,
            )
        return state(target = target, kind = GoalKind.MARK)
            .copy(
                sports = persistentListOf(),
                end = fields.end,
                subject = subject,
                segment = segment,
                segments =
                    persistentListOf(
                        ridge,
                        MarkSegment("at://did:plc:carol/app.activitytracker.feed.segment/3kc", "bafyc", "Canyon Climb"),
                    ),
                markBest = best,
                draft = GoalFormTexts.record(fields, UnitSystem.Metric, GoalFixtures.today, Fixed.NOW),
                history = persistentListOf(),
            )
    }
}

object GoalPausesSamples {
    private val list =
        GoalPauseList(persistentListOf(GoalFixtures.runDistance, GoalFixtures.runSessions, GoalFixtures.december, GoalFixtures.marathon))

    // As the presenter starts: the repeating goals ticked, December and the event not.
    private fun state(content: ContentState<GoalPauseList?>, chosen: List<GoalView> = list.goals.filter { it.record.repeats }) =
        GoalPausesState(
            content = content,
            chosen = chosen.map { it.uri.value }.toImmutableList(),
            note = textFieldStateOf(),
            units = UnitSystem.Metric,
            today = GoalFixtures.today,
        )

    val loaded: GoalPausesState
        get() = state(ContentStates.loaded(list))

    val all: Map<String, GoalPausesState>
        get() = contentSamples<GoalPauseList?, GoalPausesState>(null, list) { state(it) }

    /** Beyond [all]: one goal unticked with a date and a note, and a pause that failed. */
    val variants: Map<String, GoalPausesState>
        get() =
            mapOf(
                "until" to
                    state(ContentStates.loaded(list), chosen = list.goals.take(2))
                        .copy(until = LocalDate(2027, 1, 4), note = textFieldStateOf("Knee")),
                "pauseFailed" to loaded.copy(error = UiError(UiError.Kind.SaveGoal, DataError.Network)),
            )
}
