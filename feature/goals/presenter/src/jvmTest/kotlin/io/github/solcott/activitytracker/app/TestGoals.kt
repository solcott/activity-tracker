package io.github.solcott.activitytracker.app

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GoalAttempt
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMark
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalTarget
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.MarkSubject
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.goalPeriodEnd
import io.github.solcott.activitytracker.lexicon.app.goalPeriodStart
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.todayIn

/** Goals as the AppView serves them, counted in this week and month on the test machine's clock, as the presenters read it. */
internal object TestGoals {
    private val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    private val created = Instant.parse("2026-01-05T12:00:00Z")

    fun uri(owner: String, rkey: String) = AtUri("at://$owner/app.activitytracker.goal.goal/$rkey")

    /** "Run 40 km a week", 22 km in. */
    fun weekly(owner: String = "did:plc:alice", rkey: String = "3weekly", value: Int = 22_000): GoalView {
        val start = goalPeriodStart(GoalEvery.WEEK, today)
        return GoalView(
            uri = uri(owner, rkey),
            cid = Cid("bafygoal$rkey"),
            record =
                GoalRecord(
                    kind = GoalKind.VOLUME,
                    createdAt = created,
                    sports = listOf(Sport.RUN),
                    measure = GoalMeasure.DISTANCE,
                    every = GoalEvery.WEEK,
                    start = "2026-01-05",
                    targets = listOf(GoalTarget(from = "2026-01-05", value = 40_000)),
                ),
            state = GoalState.ACTIVE,
            visibility = Visibility.SELF,
            current =
                GoalPeriodView(
                    start = start.toString(),
                    end = goalPeriodEnd(GoalEvery.WEEK, start).toString(),
                    target = 40_000,
                    value = value,
                    outcome = GoalOutcome.IN_PROGRESS,
                ),
        )
    }

    /** "Ride 600 km a month", a repeating goal that isn't weekly. */
    fun monthly(owner: String = "did:plc:alice"): GoalView {
        val weekly = weekly(owner, "3monthly")
        val start = goalPeriodStart(GoalEvery.MONTH, today)
        return weekly.copy(
            record =
                weekly.record.copy(
                    sports = listOf(Sport.RIDE),
                    every = GoalEvery.MONTH,
                    targets = listOf(GoalTarget(from = "2026-01-05", value = 600_000)),
                ),
            current =
                weekly.current?.copy(start = start.toString(), end = goalPeriodEnd(GoalEvery.MONTH, start).toString(), target = 600_000),
        )
    }

    /** "Ridge Trail under 4:00": three attempts, the third beating it (goals/goal-marks). */
    fun mark(owner: String = "did:plc:alice", subject: String = MarkSubject.SEGMENT_TIME, target: Int = 240): GoalView {
        val weekly = weekly(owner, "3mark")
        val start = today.minus(DatePeriod(days = 30))
        return weekly.copy(
            record =
                GoalRecord(
                    kind = GoalKind.MARK,
                    createdAt = weekly.record.createdAt,
                    name = "Ridge Trail under 4:00",
                    mark =
                        GoalMark(
                            subject,
                            segment =
                                StrongRef(AtUri("at://did:plc:carol/${Nsid.FEED_SEGMENT}/3ks"), Cid("bafysegx")).takeIf {
                                    subject == MarkSubject.SEGMENT_TIME
                                },
                        ),
                    start = start.toString(),
                    targets = listOf(GoalTarget(from = start.toString(), value = target)),
                ),
            current =
                GoalPeriodView(
                    start = start.toString(),
                    end = today.toString(),
                    target = target,
                    value = 238,
                    outcome = GoalOutcome.MET,
                    attempts =
                        listOf(20, 10, 2).zip(listOf(262, 251, 238)).map { (ago, value) ->
                            GoalAttempt(today.minus(DatePeriod(days = ago)).toString(), value = value)
                        },
                ),
        )
    }
}
