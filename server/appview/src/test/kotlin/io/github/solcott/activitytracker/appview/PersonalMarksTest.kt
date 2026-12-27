package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.segments.MarkedPass
import io.github.solcott.activitytracker.appview.segments.PassMark
import io.github.solcott.activitytracker.appview.segments.PersonalMarks
import io.github.solcott.activitytracker.lexicon.app.PersonalMark
import kotlin.test.Test
import kotlin.test.assertEquals

/** The rules of an effort's mark on its day (segments/personal-marks), without a viewer or a database. */
class PersonalMarksTest {
    /** A pass in activity [activity], which started on [day], in [seconds] (null: implausibly fast). */
    @Suppress("LongParameterList") // A pass as each test varies it.
    private fun pass(activity: String, day: Int, seconds: Double?, lap: Int = 0, eBike: Boolean = false, segment: String = "s") =
        MarkedPass(
            "$segment $activity $lap",
            segment,
            activity,
            day * 86_400_000L,
            lap * 1000L,
            eBike,
            seconds?.let { (it * 1000).toLong() },
        )

    private fun marks(vararg passes: MarkedPass) = PersonalMarks.of(passes.toList().shuffled()).mapValues { it.value.mark }

    @Test
    fun aLaterFasterEffortLeavesAPrAsItWas() {
        val marks = marks(pass("may", 1, 920.0), pass("jun", 2, 908.0), pass("jul", 3, 890.0))
        assertEquals(mapOf("s may 0" to PersonalMark.FIRST_TIME, "s jun 0" to PersonalMark.PR, "s jul 0" to PersonalMark.PR), marks)
    }

    @Test
    fun aPrGainsOnTheBestOfEveryEarlierEffort() {
        val passes = listOf(pass("a", 1, 940.0), pass("b", 2, 920.0), pass("c", 3, 920.0), pass("d", 4, 908.0))
        assertEquals(PassMark(PersonalMark.PR, PassMark.Gain(12_000, listOf("s b 0", "s c 0"))), PersonalMarks.of(passes)["s d 0"])
    }

    @Test
    fun theSameTimeIsNoPr() {
        assertEquals(null, marks(pass("a", 1, 908.0), pass("b", 2, 908.0))["s b 0"])
        // It is second best once there's a slower one behind it.
        assertEquals(PersonalMark.SECOND_BEST, marks(pass("a", 1, 950.0), pass("b", 2, 908.0), pass("c", 3, 908.0))["s c 0"])
    }

    @Test
    fun aFirstAttemptIsAFirstTimeOnEachSegment() {
        val marks = marks(*Array(7) { pass("a", 1, 600.0, segment = "s$it") })
        assertEquals(List(7) { PersonalMark.FIRST_TIME }, marks.values.toList())
    }

    @Test
    fun eBikeAndRegularTimesAreComparedApart() {
        val marks =
            marks(pass("e1", 1, 700.0, eBike = true), pass("r1", 2, 920.0), pass("r2", 3, 908.0), pass("e2", 4, 690.0, eBike = true))
        assertEquals(mapOf("s e1 0" to PersonalMark.FIRST_TIME, "s r2 0" to PersonalMark.PR, "s e2 0" to PersonalMark.PR), marks)
    }

    @Test
    fun secondAndThirdBestNeedASlowerEffortBehindThem() {
        val earlier = arrayOf(pass("a", 1, 908.0), pass("b", 2, 940.0), pass("c", 3, 962.0))
        assertEquals(PersonalMark.SECOND_BEST, marks(*earlier, pass("d", 4, 920.0))["s d 0"])
        assertEquals(PersonalMark.THIRD_BEST, marks(*earlier, pass("d", 4, 950.0))["s d 0"])
        assertEquals(null, marks(*earlier, pass("d", 4, 970.0))["s d 0"])
        assertEquals(null, marks(pass("a", 1, 908.0), pass("d", 4, 920.0))["s d 0"])
        assertEquals(null, marks(*earlier, pass("c2", 4, 945.0), pass("d", 5, 950.0))["s d 0"], "fourth")
    }

    @Test
    fun onlyTheFastestPassOfAnActivityIsMarked() {
        val laps = arrayOf(pass("b", 2, 298.0), pass("b", 2, 292.0, lap = 1), pass("b", 2, 295.0, lap = 2))
        val marks = PersonalMarks.of(listOf(pass("a", 1, 300.0), *laps))
        assertEquals(setOf("s a 0", "s b 1"), marks.keys)
        assertEquals(8_000, marks.getValue("s b 1").gain?.ms)
        assertEquals(mapOf("s b 1" to PersonalMark.FIRST_TIME), marks(*laps))
        // An earlier activity counts once, however many of its passes were faster.
        assertEquals(PersonalMark.SECOND_BEST, marks(pass("a", 1, 400.0), *laps, pass("c", 3, 299.0))["s c 0"])
        // The first of equal passes.
        assertEquals(setOf("s b 1"), marks(pass("b", 2, 292.0, lap = 2), pass("b", 2, 292.0, lap = 1)).keys)
    }

    @Test
    fun anImplausibleEffortOnlyCountsAsHavingBeenThere() {
        val glitch = pass("glitch", 1, null)
        assertEquals(mapOf("s b 0" to PersonalMark.PR), marks(glitch, pass("a", 2, 920.0), pass("b", 3, 908.0)))
    }

    @Test
    fun tenthsOfALapAreCompared() {
        assertEquals(PersonalMark.PR, marks(pass("a", 1, 182.4), pass("b", 2, 182.1))["s b 0"])
    }

    @Test
    fun activitiesWithTheSameStartAreOrderedByUri() {
        assertEquals(mapOf("s a 0" to PersonalMark.FIRST_TIME, "s b 0" to PersonalMark.PR), marks(pass("b", 1, 900.0), pass("a", 1, 910.0)))
    }
}
