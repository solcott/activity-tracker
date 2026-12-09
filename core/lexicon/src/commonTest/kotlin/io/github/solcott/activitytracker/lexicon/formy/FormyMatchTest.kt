package io.github.solcott.activitytracker.lexicon.formy

import io.github.solcott.activitytracker.lexicon.formy.FormyMatch.Rule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class FormyMatchTest {
    private val created = Instant.parse("2026-06-01T20:00:00Z")

    @Suppress("LongParameterList") // The record fields the rules compare, each defaulted but the first two.
    private fun workout(
        rkey: String,
        start: String,
        sport: String = "run",
        elapsed: Long? = null,
        moving: Long? = null,
        distance: String? = null,
        day: Boolean = false,
        offset: Long? = null,
        sources: List<Source>? = null,
    ) =
        FormyWorkout(
            rkey,
            FormyActivityRecord(
                sport = sport,
                startedAt = Instant.parse(start),
                createdAt = created,
                startedAtPrecision = if (day) FormyMatch.DAY else null,
                utcOffsetMinutes = offset,
                elapsedTime = elapsed,
                movingTime = moving,
                distance = distance,
                sources = sources,
            ),
        )

    @Test
    fun rule1SameRkey() {
        val x = workout("3abc", "2026-06-01T09:00:00Z", sport = "ride")
        val w = workout("3abc", "2026-05-01T09:00:00Z")
        assertEquals(Rule.SAME_RKEY, FormyMatch.rule(x, w))
    }

    @Test
    fun rule2SameOriginalFile() {
        val hash = "a".repeat(64)
        val x = workout("3a", "2026-06-01T09:00:00Z", sources = listOf(Source(service = "file", originalFileSha256 = hash)))
        val w = workout("3b", "2026-06-03T09:00:00Z", sources = listOf(Source(service = "garmin", originalFileSha256 = hash.uppercase())))
        assertEquals(Rule.SAME_FILE, FormyMatch.rule(x, w))
    }

    @Test
    fun rule3SameSourceServiceAndId() {
        val x = workout("3a", "2026-06-01T09:00:00Z", sources = listOf(Source(service = "strava", id = "123")))
        val w = workout("3b", "2026-06-03T09:00:00Z", sources = listOf(Source(service = "strava", id = "123")))
        assertEquals(Rule.SAME_SOURCE, FormyMatch.rule(x, w))
        val other = workout("3c", "2026-06-03T09:00:00Z", sources = listOf(Source(service = "garmin", id = "123")))
        assertNull(FormyMatch.rule(x, other))
    }

    @Test
    fun rule4SameRaceInBothApps() {
        val here = workout("3a", "2026-06-01T09:00:00Z", elapsed = 12_600)
        val there = workout("3b", "2026-06-01T09:00:00Z", sport = "workout", elapsed = 12_600)
        // Overlap over half the longer: sport and distance don't matter.
        assertEquals(Rule.SAME_TIME, FormyMatch.rule(there, here))
        assertEquals(mapOf("3b" to "3a"), FormyMatch.pairs(listOf(there), listOf(here)))
    }

    @Test
    fun anEightHourHikeAndItsSummitPushAreTwoWorkouts() {
        val hike = workout("3a", "2026-06-01T05:00:00Z", sport = "hike", elapsed = 8 * 3600L, distance = "24000")
        val push = workout("3b", "2026-06-01T08:00:00Z", sport = "hike", elapsed = 2 * 3600L, distance = "4000")
        assertNull(FormyMatch.rule(push, hike))
        val hikeDay = workout("3c", "2026-06-01T12:00:00Z", sport = "hike", elapsed = 8 * 3600L, distance = "24000", day = true)
        val pushDay = workout("3d", "2026-06-01T12:00:00Z", sport = "hike", elapsed = 2 * 3600L, distance = "4000", day = true)
        assertNull(FormyMatch.rule(pushDay, hikeDay))
    }

    @Test
    fun aSkiDayWithMovingTimeOnlyIsOneWorkout() {
        val watch = workout("3a", "2026-02-01T09:00:00Z", sport = "ski", elapsed = 4 * 3600L + 20 * 60L, distance = "46900")
        val app = workout("3b", "2026-02-01T09:00:04Z", sport = "ski", moving = 75 * 60L, distance = "29500")
        assertEquals(Rule.SAME_TIME, FormyMatch.rule(app, watch))
    }

    @Test
    fun aNestedRecordingOfAnotherSportIsAnotherWorkout() {
        val ride = workout("3a", "2026-06-01T09:00:00Z", sport = "ride", elapsed = 4 * 3600L)
        val run = workout("3b", "2026-06-01T09:05:00Z", sport = "run", elapsed = 3600)
        assertNull(FormyMatch.rule(run, ride))
    }

    @Test
    fun missingDurationNeedsAStartWithinAMinuteAndMatchingDistance() {
        val x = workout("3a", "2026-06-01T09:00:00Z", distance = "10000")
        assertEquals(Rule.SAME_TIME, FormyMatch.rule(x, workout("3b", "2026-06-01T09:00:30Z", distance = "10150", elapsed = 3000)))
        assertNull(FormyMatch.rule(x, workout("3c", "2026-06-01T09:02:00Z", distance = "10000", elapsed = 3000)))
        assertNull(FormyMatch.rule(x, workout("3d", "2026-06-01T09:00:30Z", distance = "11000", elapsed = 3000)))
    }

    @Test
    fun dayPrecisionMatchesTheExactSidesLocalDay() {
        // 11:30 PM on 31 May in UTC-7 is 1 June in UTC, but 31 May for the athlete.
        val exact = workout("3a", "2026-06-01T06:30:00Z", elapsed = 3600, distance = "10000", offset = -420)
        val may31 = workout("3b", "2026-05-31T12:00:00Z", elapsed = 3620, distance = "10100", day = true)
        val june1 = workout("3c", "2026-06-01T12:00:00Z", elapsed = 3620, distance = "10100", day = true)
        assertEquals(Rule.SAME_TIME, FormyMatch.rule(may31, exact))
        assertNull(FormyMatch.rule(june1, exact))
    }

    @Test
    fun sportAndDayAloneNeverMatch() {
        val x = workout("3a", "2026-06-01T12:00:00Z", day = true)
        val w = workout("3b", "2026-06-01T12:00:00Z", day = true, elapsed = 3600)
        assertNull(FormyMatch.rule(x, w))
    }

    @Test
    fun dayPrecisionElapsedMustAgreeWithinFivePercent() {
        val x = workout("3a", "2026-06-01T12:00:00Z", day = true, elapsed = 3600)
        assertEquals(Rule.SAME_TIME, FormyMatch.rule(x, workout("3b", "2026-06-01T12:00:00Z", day = true, elapsed = 3700)))
        assertNull(FormyMatch.rule(x, workout("3c", "2026-06-01T12:00:00Z", day = true, elapsed = 4000)))
    }

    @Test
    fun twoCandidatesMakeNoPair() {
        val shared = workout("3x", "2026-06-01T12:00:00Z", day = true, distance = "10000")
        val morning = workout("3a", "2026-06-01T07:00:00Z", elapsed = 3600, distance = "10000")
        val evening = workout("3b", "2026-06-01T18:00:00Z", elapsed = 3600, distance = "10050")
        assertEquals(emptyMap(), FormyMatch.pairs(listOf(shared), listOf(morning, evening)))
        assertEquals(mapOf("3x" to "3a"), FormyMatch.pairs(listOf(shared), listOf(morning)))
    }

    @Test
    fun anExactRuleWinsOverTwoTimeCandidates() {
        val shared = workout("3a", "2026-06-01T12:00:00Z", day = true, distance = "10000")
        val sameRkey = workout("3a", "2026-06-01T07:00:00Z", elapsed = 3600, distance = "10000")
        val other = workout("3b", "2026-06-01T18:00:00Z", elapsed = 3600, distance = "10000")
        assertEquals(mapOf("3a" to "3a"), FormyMatch.pairs(listOf(shared), listOf(sameRkey, other)))
    }
}
