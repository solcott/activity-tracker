package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.isBoulder

// What an athlete's run, climb or hike was to them on its day (feed/activity-highlights), beside their segments' [PersonalMarks]: each
// judged only against their activities that started earlier, in [ACTIVITY_ORDER], so a later one never changes it.

/** An activity as records compare it: its URI and its start (epoch millis). */
internal interface DatedActivity {
    val activity: String
    val startedAt: Long
}

/** The order activities are judged in: by start, two that started together by URI. */
internal val ACTIVITY_ORDER = compareBy<DatedActivity> { it.startedAt }.thenBy { it.activity }

/** A run's best time over one distance, implausible ones left out. */
internal data class TimedRun(override val activity: String, override val startedAt: Long, val seconds: Int) : DatedActivity

/** The runs of [runs], all over one distance, that beat every earlier one; never the first, which has none to beat. */
internal fun distanceRecords(runs: List<TimedRun>): List<TimedRun> {
    var best: Int? = null
    return runs
        .groupBy { it.activity }
        .map { (_, listed) -> listed.minBy { it.seconds } }
        .sortedWith(ACTIVITY_ORDER)
        .filter { run ->
            val earlier = best
            best = minOf(run.seconds, earlier ?: run.seconds)
            earlier != null && run.seconds < earlier
        }
}

/** A send of a route graded in a known [system], at place [grade] on its scale, the climb's tick [index]. */
internal data class GradedSend(
    override val activity: String,
    override val startedAt: Long,
    val index: Int,
    val route: String,
    val system: String,
    val grade: Int,
) : DatedActivity

/**
 * The sends that were their athlete's new hardest, routes and boulders judged apart: on each climb the first of its hardest grade, when
 * that beats every earlier climb's. Grades compare only within one system, so only the system most of their earlier sends are in is judged:
 * a first trip on another scale is never called harder, nor does it end the marks at home.
 */
internal fun hardestSends(sends: List<GradedSend>): List<GradedSend> =
    sends.groupBy { GradeSystem.isBoulder(it.system) }.values.flatMap(::hardestOfFamily)

private fun hardestOfFamily(sends: List<GradedSend>): List<GradedSend> {
    val earlier = mutableMapOf<String, MutableList<Int>>()
    return sends
        .groupBy { it.activity }
        .values
        .sortedWith { a, b -> ACTIVITY_ORDER.compare(a.first(), b.first()) }
        .mapNotNull { climb ->
            val most = earlier.maxByOrNull { it.value.size }?.takeIf { top -> earlier.values.count { it.size == top.value.size } == 1 }
            val hardest = climb.filter { it.system == most?.key }.sortedBy { it.index }.maxByOrNull { it.grade }
            val record = hardest?.takeIf { most != null && it.grade > most.value.max() }
            climb.forEach { earlier.getOrPut(it.system) { mutableListOf() } += it.grade }
            record
        }
}

/** A visit to a summit or pass. */
internal data class DatedVisit(override val activity: String, override val startedAt: Long) : DatedActivity

/** The first of [visits], all to one summit or pass. */
internal fun firstVisit(visits: List<DatedVisit>): DatedVisit? = visits.minWithOrNull(ACTIVITY_ORDER)
