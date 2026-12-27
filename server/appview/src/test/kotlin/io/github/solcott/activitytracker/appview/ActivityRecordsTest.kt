package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.segments.DatedVisit
import io.github.solcott.activitytracker.appview.segments.GradedSend
import io.github.solcott.activitytracker.appview.segments.TimedRun
import io.github.solcott.activitytracker.appview.segments.distanceRecords
import io.github.solcott.activitytracker.appview.segments.firstVisit
import io.github.solcott.activitytracker.appview.segments.hardestSends
import kotlin.test.Test
import kotlin.test.assertEquals

/** How distances, sends and visits are judged (feed/activity-highlights). */
class ActivityRecordsTest {
    private fun records(vararg runs: TimedRun) = distanceRecords(runs.toList()).map { it.activity }

    private var ticks = 0

    private fun send(climb: String, grade: Int, system: String = "yds") =
        GradedSend(climb, climb.last().code.toLong(), ticks++, route = "r$grade", system = system, grade = grade)

    private fun hardest(vararg sends: GradedSend) = hardestSends(sends.toList()).map { it.activity to it.grade }

    @Test
    fun aRunIsARecordOverEveryEarlierOneAndStaysOne() {
        assertEquals(
            listOf("c", "d"),
            records(TimedRun("a", 1, 1400), TimedRun("b", 2, 1450), TimedRun("c", 3, 1390), TimedRun("d", 4, 1300)),
        )
    }

    @Test
    fun aFirstRunAndATieAreNoRecords() {
        assertEquals(emptyList(), records(TimedRun("a", 1, 1400)))
        assertEquals(emptyList(), records(TimedRun("a", 1, 1400), TimedRun("b", 2, 1400)))
    }

    @Test
    fun runsAreJudgedInStartOrderThenByUriWhateverOrderTheyCome() {
        assertEquals(listOf("b"), records(TimedRun("b", 1, 1300), TimedRun("a", 1, 1400)))
        assertEquals(emptyList(), records(TimedRun("b", 1, 1400), TimedRun("a", 1, 1300)))
    }

    @Test
    fun aRunListedTwiceIsOneRunAtItsBest() {
        assertEquals(emptyList(), records(TimedRun("a", 1, 1400), TimedRun("a", 1, 1350)))
    }

    @Test
    fun aSendHarderThanEveryEarlierClimbsIsTheHardest() {
        assertEquals(listOf("b" to 12), hardest(send("a", 10), send("b", 12), send("c", 12), send("d", 11)))
        assertEquals(emptyList(), hardest(send("a", 10)), "the first ever has none to beat")
        assertEquals(emptyList(), hardest(send("a", 10), send("a", 12)), "nor does one the same day beat another")
    }

    @Test
    fun theFirstOfSeveralSendsOfTheHardestGradeHoldsTheMark() {
        val sends = listOf(send("a", 10), send("b", 11), send("b", 12), send("b", 12))
        assertEquals(listOf(sends[2]), hardestSends(sends.reversed()))
    }

    @Test
    fun routesAndBouldersAreJudgedApart() {
        assertEquals(emptyList(), hardest(send("a", 10), send("b", 4, "vScale")))
        assertEquals(listOf("c" to 5), hardest(send("a", 10), send("b", 4, "vScale"), send("c", 5, "vScale")))
    }

    @Test
    fun aTripOnAnotherScaleIsNeverHarderNorEndsTheMarksAtHome() {
        val home = arrayOf(send("a", 10), send("b", 10), send("c", 11))
        val away = arrayOf(send("d", 30, "french"), send("e", 31, "french"))
        assertEquals(listOf("c" to 11, "f" to 12), hardest(*home, *away, send("f", 12)))
        assertEquals(
            emptyList(),
            hardest(send("a", 10), send("b", 30, "french"), send("c", 31, "french")),
            "as many of each: neither is home",
        )
    }

    @Test
    fun theEarliestVisitIsTheFirst() {
        assertEquals("b", firstVisit(listOf(DatedVisit("a", 2), DatedVisit("c", 1), DatedVisit("b", 1)))?.activity)
        assertEquals(null, firstVisit(emptyList()))
    }
}
