package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.sport.SportUsage
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals

/** How the pickers count and order the athlete's types. */
class SportUsageTest {
    private val run = ActivityType(Sport.RUN)
    private val trail = ActivityType(Sport.RUN, "trail")
    private val track = ActivityType(Sport.RUN, "track")
    private val ride = ActivityType(Sport.RIDE)
    private val gravel = ActivityType(Sport.RIDE, "gravel")

    @Test
    fun eachActivityCountsOnceAndARecentTypeNotYetAmongThemOnceMore() {
        val usage = SportUsage.of(tracked = listOf(run, run, trail), recent = listOf(run, gravel))

        assertEquals(2, usage.of(run))
        assertEquals(1, usage.of(gravel))
        assertEquals(3, usage.ofAll(listOf(run, trail)))
    }

    @Test
    fun aSportsFamilyMovesTogetherWithTheBareSportFirstThenItsMostTrackedSubSports() {
        val usage = SportUsage.of(listOf(gravel, gravel, track))

        assertEquals(listOf(ride, gravel, run, track, trail), usage.order(listOf(run, trail, track, ride, gravel)))
    }

    @Test
    fun nothingTrackedKeepsTheGivenOrder() {
        val types = listOf(run, trail, track, ride, gravel)

        assertEquals(types, SportUsage.None.order(types))
    }
}
