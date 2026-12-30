@file:Suppress("TooManyFunctions") // A goal's calendar rules, and the progress the AppView derives from them.

package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/*
 * A goal's calendar (goals/goal-records, goals/goal-progress, goals/goal-pauses): its periods, the target each counts against, and which
 * days a pause or skip takes out. Clients write skips as the periods' first dates and the AppView derives outcomes from the same rules, so
 * both read them here. Dates are local calendar dates; weeks start on Monday.
 */

/** Most periods a goal's history derives, so a malformed start can't make the AppView walk centuries of weeks. */
const val GOAL_MAX_PERIODS: Int = 1_000

/** A goal date (`YYYY-MM-DD`), or null when it isn't one. */
fun goalDate(text: String?): LocalDate? = text?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

/** Whether the goal repeats every week, month or year. */
val GoalRecord.repeats: Boolean
    get() = every in GoalEvery.all

/**
 * Whether a client counts the goal itself: a known kind with what that kind needs. A goal from a newer version is listed, not counted. A
 * club goal isn't known here: its progress is its club goal's ([clubGoal]).
 */
val GoalRecord.known: Boolean
    get() =
        when (kind) {
            GoalKind.VOLUME -> measure in GoalMeasure.all && !targets.isNullOrEmpty() && hasPeriods
            GoalKind.SESSIONS -> !targets.isNullOrEmpty() && hasPeriods
            GoalKind.EVENT -> goalDate(event?.date) != null
            GoalKind.MARK -> !targets.isNullOrEmpty() && mark?.known == true
            else -> false
        }

/** The `club.goal` a club-kind goal follows (goals/club-goals), when it names one; null for any other kind. */
val GoalRecord.clubGoal: AtUri?
    get() = club?.goal?.uri?.takeIf { kind == GoalKind.CLUB && it.collection == Nsid.CLUB_GOAL && it.rkey != null }

/**
 * The widest visibility a goal of this kind may be stored at, or null for any (goals/club-goals): a club-kind goal names the club goal it
 * follows, which may be a members-only club's, so it never goes to the repo, where every record is read by anyone.
 */
val GoalRecord.widestVisibility: String?
    get() = Visibility.FOLLOWERS.takeIf { kind == GoalKind.CLUB }

/** Whether a mark's subject is one this version counts, with what it needs: a segment, or one of the standard distances. */
val GoalMark.known: Boolean
    get() =
        when (subject) {
            MarkSubject.SEGMENT_TIME -> segment != null
            MarkSubject.FTP -> true
            MarkSubject.DISTANCE_TIME -> distance in ActivityRecord.BEST_EFFORT_DISTANCES
            else -> false
        }

/** Whether a mark of [subject] is reached by going under its target (a time) rather than over it (an FTP). */
fun markLowerIsBetter(subject: String?): Boolean = subject != MarkSubject.FTP

/** Whether [value] reaches a mark of [subject]'s [target]: at or under it for a time, at or over it for an FTP. */
fun markReached(subject: String?, value: Long, target: Long): Boolean = if (markLowerIsBetter(subject)) value <= target else value >= target

/**
 * A mark of [subject]'s best among [attempts]: the fastest time, or for an FTP the latest entry (the last of the latest day's, in the order
 * given); null with none.
 */
fun markBest(subject: String?, attempts: List<MarkAttempt>): Long? =
    if (markLowerIsBetter(subject)) attempts.minOfOrNull { it.value } else attempts.sortedBy { it.day }.lastOrNull()?.value

/**
 * Whether a mark of [subject] may say when it's met (goals/goal-marks, goals/goal-met-marks): a segment time or distance time, whose
 * attempts each name the activity they came from, never an FTP, whose entries name none.
 */
fun markCanSayWhenMet(subject: String?): Boolean = subject == MarkSubject.SEGMENT_TIME || subject == MarkSubject.DISTANCE_TIME

private val GoalRecord.hasPeriods: Boolean
    get() =
        if (every != null) {
            every in GoalEvery.all
        } else {
            val start = goalDate(start)
            val end = goalDate(end)
            start != null && end != null && start <= end
        }

/** The first date of the [every] period (week from Monday, month, year) holding [day]. */
fun goalPeriodStart(every: String, day: LocalDate): LocalDate =
    when (every) {
        GoalEvery.MONTH -> LocalDate(day.year, day.month, 1)
        GoalEvery.YEAR -> LocalDate(day.year, 1, 1)
        else -> day.minus(DatePeriod(days = day.dayOfWeek.ordinal - DayOfWeek.MONDAY.ordinal))
    }

/** The last date of the [every] period starting on [start]. */
fun goalPeriodEnd(every: String, start: LocalDate): LocalDate = goalNextPeriod(every, start).minus(DatePeriod(days = 1))

/** The first date of the [every] period after the one starting on [start]. */
fun goalNextPeriod(every: String, start: LocalDate): LocalDate =
    when (every) {
        GoalEvery.MONTH -> start.plus(DatePeriod(months = 1))
        GoalEvery.YEAR -> start.plus(DatePeriod(years = 1))
        else -> start.plus(DatePeriod(days = 7))
    }

/** The first date the goal counts: its start, else the day it was made (in UTC, which is all the record says). */
val GoalRecord.firstDay: LocalDate
    get() = goalDate(start) ?: createdAt.toLocalDateTime(TimeZone.UTC).date

/** The day the athlete ended the goal (in UTC), if they did. */
val GoalRecord.endedOn: LocalDate?
    get() = endedAt?.toLocalDateTime(TimeZone.UTC)?.date

/** The target a period starting on [periodStart] counts against: the latest whose `from` is on or before it, else the first. */
fun GoalRecord.targetFor(periodStart: LocalDate): Int? {
    val all = targets.orEmpty()
    return all.lastOrNull { goalDate(it.from)?.let { from -> from <= periodStart } == true }?.value ?: all.firstOrNull()?.value
}

/**
 * Whether the goal never pauses: an event, which is one day, and a mark, whose span is one period with no Pause or skip to resume it from
 * (goals/goal-marks).
 */
val GoalRecord.neverPauses: Boolean
    get() = kind == GoalKind.EVENT || kind == GoalKind.MARK

/** Whether [day] falls in one of the goal's pauses: from its first date until (not including) its `until`, or on while it has none. */
fun GoalRecord.pausedOn(day: LocalDate): Boolean =
    !neverPauses &&
        pauses.orEmpty().any { pause ->
            val from = goalDate(pause.from) ?: return@any false
            val until = goalDate(pause.until)
            day >= from && (until == null || day < until)
        }

/** The pause holding [day], if any. */
fun GoalRecord.pauseOn(day: LocalDate): GoalPause? =
    if (neverPauses) {
        null
    } else {
        pauses.orEmpty().lastOrNull { pause ->
            val from = goalDate(pause.from) ?: return@lastOrNull false
            val until = goalDate(pause.until)
            day >= from && (until == null || day < until)
        }
    }

/** Whether the athlete skipped the period starting on [periodStart]. */
fun GoalRecord.skipped(periodStart: LocalDate): Boolean = skips.orEmpty().any { goalDate(it) == periodStart }

/** What one day counted toward a goal: [value] (meters, seconds or activities, by kind and measure) from [activities] activities. */
data class GoalDay(val value: Long, val activities: Int)

/**
 * An activity on an event's date that may meet it: its meters, elapsed seconds and its AT-URI ([key]; the AppView's met marks need it,
 * progress never serves it).
 */
data class GoalEventTry(val distance: Long?, val elapsed: Long?, val key: String? = null) {
    /** Whether this try meets [event]: it covered the event's distance, within its time when it names one. */
    fun meets(event: GoalEvent): Boolean =
        (distance ?: 0) >= (event.distance ?: 0) && (event.time == null || (elapsed != null && elapsed <= event.time))
}

/**
 * One attempt at a mark (goals/goal-marks): its local [day], its [value] (seconds of an effort or a run's best, or an FTP's watts) and the
 * AT-URI of the activity it came from ([key]; none for an FTP entry). Attempts on one day keep the order they're given in.
 */
data class MarkAttempt(val day: LocalDate, val value: Long, val key: String? = null)

/** An activity counted toward a period (goals/goal-met-marks): its [key] (its AT-URI) and what it adds, in meters, seconds or 1. */
data class GoalStep(val key: String, val amount: Long)

/**
 * The activity a met period's mark goes on (goals/goal-met-marks): the first of [steps], in start order, whose running total reaches
 * [target], or null when the total never does.
 */
fun goalCrossing(steps: List<GoalStep>, target: Int): String? {
    var total = 0L
    for (step in steps) {
        total += step.amount.coerceAtLeast(0)
        if (total >= target) return step.key
    }
    return null
}

/**
 * A goal's progress for one viewer (goals/goal-progress), derived from [days], the totals of the activities that count for that viewer by
 * local start date (paused days included: they're taken out here), and for an event [tries], the activities of its sport on its date.
 * [today] is the viewer's date.
 */
class GoalProgress(
    private val goal: GoalRecord,
    val today: LocalDate,
    private val days: Map<LocalDate, GoalDay>,
    private val tries: List<GoalEventTry> = emptyList(),
    private val attempts: List<MarkAttempt> = emptyList(),
) {
    /** Whether the goal counts today: upcoming before its start, paused on a paused date, ended once ended or past its end. */
    val state: String
        get() {
            // Ending takes effect when chosen: endedAt's UTC date can be the viewer's tomorrow in the evening west of UTC.
            return when {
                goal.endedAt != null -> GoalState.ENDED
                lastDay?.let { it < today } == true -> GoalState.ENDED
                // Upcoming only by a start it names: createdAt's UTC date can be the viewer's tomorrow, the evening it was made.
                goal.kind != GoalKind.EVENT && goal.start != null && goal.firstDay > today -> GoalState.UPCOMING
                goal.pausedOn(today) -> GoalState.PAUSED
                else -> GoalState.ACTIVE
            }
        }

    /** While paused, the date it counts again; null when not paused or paused until resumed. */
    val pausedUntil: String?
        get() = goal.pauseOn(today)?.until

    /** The goal's last date: a one-span goal's end, an event's date, else none. */
    private val lastDay: LocalDate?
        get() =
            when {
                goal.kind == GoalKind.EVENT -> goalDate(goal.event?.date)
                goal.repeats -> null
                else -> goalDate(goal.end)
            }

    /** Every period up to the current one, oldest first, the current last (none for a goal of a kind this version doesn't count). */
    val periods: List<GoalPeriodView> by lazy { if (goal.known) derive() else emptyList() }

    /** The current period: the one holding today, else (ended, or past a one-span goal's end) the last, else (upcoming) the first. */
    val current: GoalPeriodView?
        get() = periods.lastOrNull()

    /** Past periods, newest first, not counting the current one. */
    val past: List<GoalPeriodView>
        get() = periods.dropLast(1).asReversed().filter { it.outcome != GoalOutcome.UPCOMING }

    /**
     * How many periods in a row a repeating goal was met, ending with the latest that has an outcome; skipped and paused ones neither add
     * nor break it, and the current one adds once met. Null for a goal that doesn't repeat.
     */
    val run: Int?
        get() {
            if (!goal.repeats) return null
            var run = 0
            for (period in periods.asReversed()) {
                when (period.outcome) {
                    GoalOutcome.MET -> run++
                    GoalOutcome.MISSED -> return run
                }
            }
            return run
        }

    /** A repeating goal's history summary over its past periods, or null for one that doesn't repeat. */
    val summary: GoalHistorySummary?
        get() {
            if (!goal.repeats) return null
            val past = past
            val counted = past.filter { it.outcome == GoalOutcome.MET || it.outcome == GoalOutcome.MISSED }
            val best = past.maxByOrNull { it.value }
            return GoalHistorySummary(
                counted = counted.size,
                met = counted.count { it.outcome == GoalOutcome.MET },
                skipped = past.count { it.outcome == GoalOutcome.SKIPPED },
                paused = past.count { it.outcome == GoalOutcome.PAUSED },
                average = if (counted.isEmpty()) 0 else (counted.sumOf { it.value.toLong() } / counted.size.toDouble()).roundToIntSafe(),
                best = best?.value ?: 0,
                bestStart = best?.takeIf { it.value > 0 }?.start,
            )
        }

    /** A one-span goal of a week or more: its running total by day from its start to today (or its end), else null. */
    val series: List<GoalDayValue>?
        get() {
            if (goal.repeats || goal.kind in DATED_KINDS || !goal.known) return null
            val start = goalDate(goal.start) ?: return null
            val end = goalDate(goal.end) ?: return null
            if (start.daysUntil(end) < WEEK_DAYS) return null
            val last = minOf(end, today, goal.endedOn ?: end)
            return goalRunningTotals(start, last) { day -> counted(day)?.value ?: 0 }
        }

    /** The value [day] counts: none on a paused day. */
    private fun counted(day: LocalDate): GoalDay? = if (goal.pausedOn(day)) null else days[day]

    private fun derive(): List<GoalPeriodView> =
        when {
            goal.kind == GoalKind.EVENT -> listOf(eventPeriod())
            goal.kind == GoalKind.MARK -> listOf(markPeriod())
            goal.repeats -> repeatingPeriods()
            else -> listOf(spanPeriod())
        }

    @Suppress("ReturnCount")
    private fun repeatingPeriods(): List<GoalPeriodView> {
        val every = requireNotNull(goal.every)
        val ended = goal.endedOn
        val last = minOf(today, ended ?: today)
        val first = goalPeriodStart(every, goal.firstDay)
        if (first > today) return listOf(period(first, goalPeriodEnd(every, first), every))
        val out = ArrayList<GoalPeriodView>()
        var start = first
        while (start <= last && out.size < GOAL_MAX_PERIODS) {
            val end = goalPeriodEnd(every, start)
            val view = period(start, end, every)
            // A goal ended within a period that hadn't run its course keeps that period only once it was met.
            val cutShort = ended != null && ended < end && ended <= today
            if (!cutShort || view.outcome == GoalOutcome.MET) out += view
            start = goalNextPeriod(every, start)
        }
        if (out.size == GOAL_MAX_PERIODS) return out.takeLast(GOAL_MAX_PERIODS)
        return out
    }

    private fun spanPeriod(): GoalPeriodView {
        val start = requireNotNull(goalDate(goal.start))
        val end = requireNotNull(goalDate(goal.end))
        return period(start, end, every = null)
    }

    /** One period's view: its total of the days that count, and its outcome against its target. */
    private fun period(start: LocalDate, end: LocalDate, every: String?): GoalPeriodView {
        val target = goal.targetFor(start) ?: 0
        val dates = generateSequence(start) { it.plus(DatePeriod(days = 1)) }.takeWhile { it <= end }.toList()
        // Ending a goal stops it: nothing after that day counts (goals/goal-records).
        val last = minOf(today, goal.endedOn ?: today)
        val countedDays = dates.filter { counted(it) != null && it <= last }
        val value = countedDays.sumOf { counted(it)?.value ?: 0 }.clampToInt()
        val isCurrent = today in start..end
        val wholePaused = dates.all { goal.pausedOn(it) }
        val outcome =
            when {
                start > today -> GoalOutcome.UPCOMING
                every != null && goal.skipped(start) -> GoalOutcome.SKIPPED
                wholePaused -> GoalOutcome.PAUSED
                value >= target -> GoalOutcome.MET
                isCurrent && goal.endedOn.let { it == null || it >= today } -> GoalOutcome.IN_PROGRESS
                else -> GoalOutcome.MISSED
            }
        return GoalPeriodView(
            start = start.toString(),
            end = end.toString(),
            target = target,
            value = value,
            outcome = outcome,
            elapsed = if (isCurrent) goalElapsed(start.daysUntil(today) + 1L, start.daysUntil(end) + 1L) else null,
            countedDays = countedDays.filter { (days[it]?.activities ?: 0) > 0 }.map { it.toString() },
        )
    }

    /**
     * The try a met event's page shows the time of, and its met mark goes on (goals/goal-met-marks): the fastest that meets it, the first
     * given of equally fast ones; null before its date, while none has, and for a goal that isn't a known event.
     */
    val eventMetBy: GoalEventTry?
        get() {
            val dated = goal.kind == GoalKind.EVENT && goal.known && goalDate(goal.event?.date)?.let { it <= today } == true
            val event = goal.event?.takeIf { dated } ?: return null
            return tries.filter { it.meets(event) }.minWithOrNull(compareBy(nullsLast()) { it.elapsed })
        }

    private fun eventPeriod(): GoalPeriodView {
        val event = requireNotNull(goal.event)
        val date = requireNotNull(goalDate(event.date))
        val distance = event.distance ?: 0
        val meeting = tries.filter { it.meets(event) }
        val fastest = eventMetBy
        val met = fastest != null
        return GoalPeriodView(
            start = date.toString(),
            end = date.toString(),
            target = distance,
            value = (if (met) meeting.maxOf { it.distance ?: 0 } else tries.maxOfOrNull { it.distance ?: 0 } ?: 0).clampToInt(),
            outcome =
                when {
                    met -> GoalOutcome.MET
                    date > today -> GoalOutcome.UPCOMING
                    date == today -> GoalOutcome.IN_PROGRESS
                    else -> GoalOutcome.MISSED
                },
            eventTime = fastest?.elapsed?.clampToInt(),
        )
    }

    /** A mark's attempts that count: from its start to its date to reach it by (or ending) and today, oldest first. */
    private val markAttempts: List<MarkAttempt> by lazy {
        val last = listOfNotNull(today, goalDate(goal.end), goal.endedOn).min()
        attempts.filter { it.day >= goal.firstDay && it.day <= last }.sortedBy { it.day }
    }

    /** The first attempt that reached a mark's target, or null while none has (goals/goal-marks, goals/goal-met-marks). */
    val markMetBy: MarkAttempt?
        get() {
            if (goal.kind != GoalKind.MARK || !goal.known) return null
            val target = goal.targets.orEmpty().lastOrNull()?.value ?: return null
            return markAttempts.firstOrNull { markReached(goal.mark?.subject, it.value, target.toLong()) }
        }

    /** A mark as one period over its span: its best (the fastest time, or the latest FTP) against its latest target, and its attempts. */
    private fun markPeriod(): GoalPeriodView {
        val start = goal.firstDay
        val end = goalDate(goal.end)
        val target = goal.targets.orEmpty().last().value
        val counted = markAttempts
        val best = markBest(goal.mark?.subject, counted) ?: 0L
        val outcome =
            when {
                markMetBy != null -> GoalOutcome.MET
                start > today -> GoalOutcome.UPCOMING
                goal.endedOn != null || (end != null && end < today) -> GoalOutcome.MISSED
                else -> GoalOutcome.IN_PROGRESS
            }
        return GoalPeriodView(
            start = start.toString(),
            end = (end ?: maxOf(start, today)).toString(),
            target = target,
            value = best.clampToInt(),
            outcome = outcome,
            attempts =
                counted.takeLast(GoalPeriodView.MAX_ATTEMPTS).map { GoalAttempt(day = it.day.toString(), value = it.value.clampToInt()) },
        )
    }

    companion object {
        private const val WEEK_DAYS = 6

        /** Kinds dated by one day or a deadline, which never chart a running total by day. */
        private val DATED_KINDS = setOf(GoalKind.EVENT, GoalKind.MARK)

        /**
         * What a repeating goal of the viewer's own would have counted in each of the [count] periods before the one holding [today],
         * oldest first (`getGoalHistoryPreview`): no pauses, skips or targets, just the totals.
         */
        fun history(every: String, today: LocalDate, count: Int, days: Map<LocalDate, GoalDay>): List<Int> {
            val current = goalPeriodStart(every, today)
            val starts =
                generateSequence(current) { previous -> goalPeriodStart(every, previous.minus(DatePeriod(days = 1))) }.drop(1).take(count)
            return starts
                .map { start ->
                    val end = goalPeriodEnd(every, start)
                    days.filterKeys { it in start..end }.values.sumOf { it.value }.clampToInt()
                }
                .toList()
                .asReversed()
        }
    }
}

/** Lexicons have only 32-bit integers: a total is served within them, at least 0 and at most the most they hold. */
fun Long.clampToInt(): Int = coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

private const val PER_MILLE = 1000

/**
 * How far into a period its first [daysIn] days of [spanDays] are, in thousandths: a current period's `elapsed`, for an athlete's goal and
 * a club goal alike.
 */
fun goalElapsed(daysIn: Long, spanDays: Long): Int = (daysIn * PER_MILLE / spanDays).toInt()

/**
 * The running total by day from [first] to [last], each day adding what [valueOf] counts on it: the `days` series of an athlete's goal and
 * a club goal alike. Empty when [last] is before [first].
 */
fun goalRunningTotals(first: LocalDate, last: LocalDate, valueOf: (LocalDate) -> Long): List<GoalDayValue> {
    var total = 0L
    return generateSequence(first) { it.plus(DatePeriod(days = 1)) }
        .takeWhile { it <= last }
        .map { day ->
            total += valueOf(day)
            GoalDayValue(day = day.toString(), value = total.clampToInt())
        }
        .toList()
}

/**
 * A club goal's [status] ([ClubGoalStatus]) as its period's outcome: met, upcoming and in progress as they are, anything else (missed,
 * ended early, unknown) missed.
 */
fun GoalOutcome.ofClubGoal(status: String): String =
    when (status) {
        ClubGoalStatus.MET -> MET
        ClubGoalStatus.UPCOMING -> UPCOMING
        ClubGoalStatus.IN_PROGRESS -> IN_PROGRESS
        else -> MISSED
    }

private fun Double.roundToIntSafe(): Int = kotlin.math.round(this).toLong().clampToInt()

/*
 * The edits an athlete makes to a goal (goals/goal-pauses, goals/goal-records), as pure functions of the record, so a client can lay a
 * queued edit over what it read and the outbox can apply it again to what's stored when it sends it.
 */

/** The record with the period starting on [periodStart] skipped, keeping the newest [GoalRecord.MAX_SKIPS] skips. */
fun GoalRecord.skipping(periodStart: LocalDate): GoalRecord =
    if (skipped(periodStart)) this else copy(skips = (skips.orEmpty() + periodStart.toString()).takeLast(GoalRecord.MAX_SKIPS))

/** The record with the skip of the period starting on [periodStart] undone. */
fun GoalRecord.unskipping(periodStart: LocalDate): GoalRecord =
    if (!skipped(periodStart)) this else copy(skips = skips.orEmpty().filterNot { goalDate(it) == periodStart }.ifEmpty { null })

/**
 * The record paused from [from] until [until] (none: until resumed). A pause already in effect on [from] ends there instead, and pauses
 * starting within the new one are replaced by it, so pauses never overlap. An event or a mark never pauses ([neverPauses]): it's returned
 * unchanged.
 */
fun GoalRecord.pausing(from: LocalDate, until: LocalDate? = null): GoalRecord {
    if (neverPauses || (until != null && until <= from)) return this
    val kept =
        pauses.orEmpty().mapNotNull { pause ->
            val start = goalDate(pause.from) ?: return@mapNotNull null
            val end = goalDate(pause.until)
            when {
                start >= from && (until == null || start < until) -> null
                start < from && (end == null || end > from) -> pause.copy(until = from.toString())
                else -> pause
            }
        }
    val added = GoalPause(from = from.toString(), until = until?.toString())
    return copy(pauses = (kept + added).sortedBy { it.from }.takeLast(GoalRecord.MAX_PAUSES))
}

/** The record counting again from [on]: the pause in effect then ends on [on], and pauses set to start on or after it are dropped. */
fun GoalRecord.resuming(on: LocalDate): GoalRecord {
    val kept =
        pauses.orEmpty().mapNotNull { pause ->
            val start = goalDate(pause.from) ?: return@mapNotNull null
            val end = goalDate(pause.until)
            when {
                start >= on -> null
                end == null || end > on -> pause.copy(until = on.toString())
                else -> pause
            }
        }
    return copy(pauses = kept.ifEmpty { null })
}

/**
 * The start of the period this goal is met in now, a joined club goal's from its club goal; null while it isn't met. It names the period,
 * so the next one's differs.
 */
val GoalView.metPeriod: String?
    get() =
        clubGoal?.let { club -> club.period.start.takeIf { club.status == ClubGoalStatus.MET } }
            ?: current?.takeIf { it.outcome == GoalOutcome.MET }?.start
