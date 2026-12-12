package io.github.solcott.activitytracker.app.goals

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.resolve
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubGoalMeasure
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubGoalState
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** What a club goal says (goals/club-goals), read in English from `strings.xml` as a UI resolves it. */
class ClubGoalTextsTest {
    private val metric = UnitSystem.Metric

    // Day 11 of December's 31: 3,920 km is about a day ahead of even pace to 10,000.
    private val today = LocalDate(2026, 12, 11)

    private fun AppText?.read(): String? = this?.resolve(EnglishStrings)

    @Suppress("LongParameterList") // Each field a test varies.
    private fun goal(
        value: Int = 3_920_000,
        target: Int = 10_000_000,
        status: String = ClubGoalStatus.IN_PROGRESS,
        joined: Int? = null,
        sport: String? = ClubStatSport.RIDE,
        measure: String = ClubGoalMeasure.DISTANCE,
    ) =
        ClubGoalView(
            uri = AtUri.of(Did("did:plc:club"), Nsid.CLUB_GOAL, "3kgdec"),
            cid = Cid("bafygoal"),
            club =
                ClubViewBasic(
                    did = Did("did:plc:club"),
                    handle = Handle("wasatch.clubs.test"),
                    displayName = "Wasatch Riders",
                    sports = listOf("ride"),
                    kind = ClubKind.CLUB,
                    joinPolicy = JoinPolicy.INVITE,
                    visibility = ClubVisibility.PUBLIC,
                    memberCount = 52,
                    access = ClubAccess.FULL,
                ),
            record =
                ClubGoalRecord(
                    "10,000 km in December",
                    measure = measure,
                    target = target,
                    start = "2026-12-01",
                    end = "2026-12-31",
                    createdAt = Instant.parse("2026-11-28T08:00:00Z"),
                    sport = sport,
                ),
            status = status,
            period = GoalPeriodView("2026-12-01", end = "2026-12-31", target = target, value = value, outcome = GoalOutcome.IN_PROGRESS),
            joined = joined,
        )

    @Test
    fun inProgressItSaysTheTotalAndThePace() {
        assertEquals("3,920 km · 1 day ahead", ClubGoalTexts.line(goal(), today, metric).read())
        assertEquals("3,920 km · 1 day ahead · 38 joined", ClubGoalTexts.row(goal(joined = 38), today, metric).read())
    }

    @Test
    fun aPassedGoalSaysHowItEnded() {
        assertEquals(
            "Missed · 9,400 of 10,000 km",
            ClubGoalTexts.line(goal(value = 9_400_000, status = ClubGoalStatus.MISSED), today, metric).read(),
        )
        assertEquals("Met · 10,200 of 10,000 km", ClubGoalTexts.line(goal(10_200_000, status = ClubGoalStatus.MET), today, metric).read())
        assertEquals("Ended · 3,920 of 10,000 km", ClubGoalTexts.line(goal(status = ClubGoalStatus.ENDED), today, metric).read())
        assertEquals("Starts Dec 1, 2026", ClubGoalTexts.line(goal(status = ClubGoalStatus.UPCOMING), today, metric).read())
    }

    @Test
    fun theMembersShareAndTheKicker() {
        assertEquals("You gave 214 km", ClubGoalTexts.gave(goal(), 214_000, metric).read())
        assertEquals("Wasatch Riders · Ride · December", ClubGoalTexts.kicker("Wasatch Riders", goal().record).read())
        assertEquals("Wasatch Riders · Every club sport", ClubGoalTexts.clubLine("Wasatch Riders", goal(sport = null).record).read())
        assertEquals("Wasatch Riders · 39% there", ClubGoalTexts.there("Wasatch Riders", goal()).read())
    }

    @Test
    fun aJoinedGoalSaysWhyItCantShowItsClubGoal() {
        assertNull(ClubGoalTexts.state(ClubGoalState.SHOWN))
        assertEquals("This club goal was removed", ClubGoalTexts.state(ClubGoalState.REMOVED).read())
        assertEquals("You're no longer in this club", ClubGoalTexts.state(ClubGoalState.NOT_MEMBER).read())
    }

    @Test
    fun whoSeesItFollowsTheClub() {
        assertEquals(
            "This club is Public, so anyone signed in sees the goal and the club's total. Only members see who gave what.",
            ClubGoalTexts.whoSees(public = true).read(),
        )
        assertEquals("Only members see the goal, the club's total and who gave what.", ClubGoalTexts.whoSees(public = false).read())
    }

    @Test
    fun theChartIsReadAsOneSentence() {
        assertEquals("10,000 km in December: 3,920 km, 1 day ahead", ClubGoalTexts.chart(goal(), today, metric).read())
    }

    @Test
    fun aCountGoalCountsActivities() {
        assertEquals(
            "40 of 100 rides",
            ClubGoalTexts.progress(goal(value = 40, target = 100, measure = ClubGoalMeasure.COUNT), metric).read(),
        )
    }
}
