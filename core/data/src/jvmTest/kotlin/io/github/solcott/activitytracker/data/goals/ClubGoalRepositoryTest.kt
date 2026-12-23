package io.github.solcott.activitytracker.data.goals

import io.github.solcott.activitytracker.data.clubs.ClubGoalWrites
import io.github.solcott.activitytracker.data.clubs.ClubGoalsScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubRepositoryFixture
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.ClubAccess
import io.github.solcott.activitytracker.lexicon.app.ClubGoalMeasure
import io.github.solcott.activitytracker.lexicon.app.ClubGoalRecord
import io.github.solcott.activitytracker.lexicon.app.ClubGoalStatus
import io.github.solcott.activitytracker.lexicon.app.ClubGoalView
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.GetClubGoal
import io.github.solcott.activitytracker.lexicon.app.GetClubGoals
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** A club's goals in the data layer (goals/club-goals): read from the AppView, written as the club by its owners and admins. */
class ClubGoalRepositoryTest : ClubRepositoryFixture() {
    private val december =
        ClubGoalDraft(
            name = "  10,000 km in December ",
            measure = ClubGoalMeasure.DISTANCE,
            target = 10_000_000,
            start = LocalDate(2026, 12, 1),
            end = LocalDate(2026, 12, 31),
        )

    private suspend fun goals() = ClubGoalRepository(test.clients, test.db, ClubGoalWrites(sessions), repository(), Clock.System)

    private fun writes(method: String): List<JsonObject> =
        calls.filter { it.first == "host.test" && it.second == method }.map { AtJson.parseToJsonElement(it.third).jsonObject }

    private fun view(record: ClubGoalRecord) =
        ClubGoalView(
            uri = AtUri.of(club, Nsid.CLUB_GOAL, "3kgdec"),
            cid = Cid("bafygoal"),
            club =
                ClubViewBasic(
                    did = club,
                    handle = Handle("lonepeak.clubs.test"),
                    displayName = "Lone Peak Riders",
                    sports = listOf("ride"),
                    kind = ClubKind.CLUB,
                    joinPolicy = JoinPolicy.INVITE,
                    visibility = ClubVisibility.PUBLIC,
                    memberCount = 3,
                    access = ClubAccess.FULL,
                ),
            record = record,
            status = ClubGoalStatus.IN_PROGRESS,
            period = GoalPeriodView("2026-12-01", end = "2026-12-31", target = record.target, value = 0, outcome = GoalOutcome.IN_PROGRESS),
        )

    @Test
    fun aNewGoalIsWrittenAsTheClubIntoItsClubSpace() = runTest {
        repository().create("https://host.test", draft)
        val goals = goals()
        assertTrue(goals.canManage(club))
        calls.clear()

        val uri = goals.create(club, december)

        val put = writes("com.atproto.space.putRecord").single()
        assertEquals("at:space/${club.value}/${Nsid.SPACE_CLUB}/self", put.str("space"))
        assertEquals(Nsid.CLUB_GOAL, put.str("collection"))
        assertEquals(uri.rkey, put.str("rkey"))
        val record = AtJson.decodeFromJsonElement(ClubGoalRecord.serializer(), put.getValue("record"))
        assertEquals("10,000 km in December", record.name)
        assertEquals("2026-12-31", record.end)
        assertEquals(1, goals.changes.value)
    }

    @Test
    fun anEditKeepsWhenItWasMadeAndEndingStampsIt() = runTest {
        repository().create("https://host.test", draft)
        val goals = goals()
        val made = Instant.parse("2026-11-20T08:00:00Z")
        val stored =
            ClubGoalRecord(
                "Old name",
                measure = ClubGoalMeasure.DISTANCE,
                target = 5_000,
                start = "2026-12-01",
                end = "2026-12-31",
                createdAt = made,
            )
        calls.clear()

        goals.edit(view(stored), december.copy(target = 12_000_000))
        goals.end(view(stored))
        goals.delete(view(stored))

        val (edited, ended) =
            writes("com.atproto.space.putRecord").map { AtJson.decodeFromJsonElement(ClubGoalRecord.serializer(), it.getValue("record")) }
        assertEquals(made, edited.createdAt)
        assertEquals(12_000_000, edited.target)
        assertNotNull(ended.endedAt)
        assertEquals("3kgdec", writes("com.atproto.space.deleteRecord").single().str("rkey"))
    }

    @Test
    fun aSessionGrantedBeforeGoalsIsRefusedBeforeWriting() = runTest {
        provisionScope = AppScopes.CLUB_SCOPE.split(' ').filterNot { Nsid.CLUB_GOAL in it }.joinToString(" ")
        repository().create("https://host.test", draft)
        val goals = goals()
        assertFalse(goals.canManage(club))
        calls.clear()

        assertFailsWith<ClubGoalsScopeMissingException> { goals.create(club, december) }
        assertTrue(writes("com.atproto.space.putRecord").isEmpty())
    }

    @Test
    fun noClubSessionMeansNoSettingGoals() = runTest {
        repository()
        assertFalse(goals().canManage(club))
    }

    @Test
    fun aDraftIsHeldToTheRulesTheAppViewKeeps() {
        assertTrue(december.isValid)
        assertFalse(december.copy(name = "  ").isValid)
        // Within the graphemes but past the characters the AppView takes: a family emoji is one grapheme of 11 characters.
        assertFalse(december.copy(name = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67\u200D\uD83D\uDC66".repeat(100)).isValid)
        assertFalse(december.copy(target = 0).isValid)
        assertFalse(december.copy(end = LocalDate(2026, 11, 30)).isValid)
        // 366 days, start and end counted, is the most.
        assertTrue(december.copy(end = LocalDate(2027, 12, 1)).isValid)
        assertFalse(december.copy(end = LocalDate(2027, 12, 2)).isValid)
        // "Other" has no distance or climbing.
        assertFalse(december.copy(sport = ClubStatSport.OTHER).isValid)
        assertTrue(december.copy(sport = ClubStatSport.OTHER, measure = ClubGoalMeasure.COUNT).isValid)
    }

    @Test
    fun theClubsGoalsAreReadFromTheAppView() = runTest {
        repository()
        val stored =
            ClubGoalRecord(
                "December",
                measure = ClubGoalMeasure.DISTANCE,
                target = 5_000,
                start = "2026-12-01",
                end = "2026-12-31",
                createdAt = Instant.parse("2026-11-20T08:00:00Z"),
            )
        appViewAnswers[Nsid.CLUB_GET_CLUB_GOALS] =
            AtJson.encodeToString(GetClubGoals.Output.serializer(), GetClubGoals.Output(listOf(view(stored))))
        assertEquals(listOf("December"), goals().goals(club).map { it.record.name })
    }

    private fun serve(vararg goals: ClubGoalView) {
        appViewAnswers[Nsid.CLUB_GET_CLUB_GOALS] =
            AtJson.encodeToString(GetClubGoals.Output.serializer(), GetClubGoals.Output(goals.toList()))
    }

    @Test
    fun aGoalSetShowsAtOnceUntilTheAppViewServesIt() = runTest {
        repository().create("https://host.test", draft)
        val goals = goals()
        serve()
        appViewErrors[Nsid.CLUB_GET_CLUB_GOAL] = GetClubGoal.GOAL_NOT_FOUND
        val basic =
            view(ClubGoalRecord("x", measure = ClubGoalMeasure.COUNT, target = 1, start = "", end = "", createdAt = Instant.DISTANT_PAST))
                .club

        val uri = goals.create(club, december, shownAs = basic)

        val shown = goals.goals(club).single()
        assertEquals(uri, shown.uri)
        assertEquals("10,000 km in December", shown.record.name)
        assertEquals(0, shown.period.value)
        assertEquals(true, shown.viewer?.canManage)
        assertEquals("10,000 km in December", goals.goal(uri).goal.record.name)

        // Served, it's the AppView's from then on, progress and all.
        val written =
            AtJson.decodeFromJsonElement(
                ClubGoalRecord.serializer(),
                writes("com.atproto.space.putRecord").last().getValue("record"),
            )
        serve(view(written).copy(uri = uri, period = view(written).period.copy(value = 1_000)))
        assertEquals(1_000, goals.goals(club).single().period.value)
        serve()
        assertTrue(goals.goals(club).isEmpty())
    }

    @Test
    fun aChangeOrDeleteShowsAtOnce() = runTest {
        repository().create("https://host.test", draft)
        val goals = goals()
        val stored =
            ClubGoalRecord(
                "Old name",
                measure = ClubGoalMeasure.DISTANCE,
                target = 5_000,
                start = "2026-12-01",
                end = "2026-12-31",
                createdAt = Instant.parse("2026-11-20T08:00:00Z"),
            )
        serve(view(stored))

        goals.edit(view(stored), december)
        assertEquals("10,000 km in December", goals.goals(club).single().record.name)
        assertEquals(10_000_000, goals.goals(club).single().period.target)

        goals.delete(view(stored))
        assertTrue(goals.goals(club).isEmpty())
    }
}
