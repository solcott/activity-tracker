package io.github.solcott.activitytracker.app.goals

import io.github.solcott.activitytracker.app.text.resolve
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.app.GoalEvent
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalTarget
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/** The record the new goal form makes from its fields, and how the Goals page sorts goals (goals/goals-page). */
class GoalFormTextsTest {
    private val today = LocalDate(2026, 12, 10)
    private val now = Instant.parse("2026-12-10T18:00:00Z")

    private fun fields(target: String = "40", kind: String = GoalKind.VOLUME, span: GoalSpan = GoalSpan.Repeating) =
        GoalFormFields(
            kind = kind,
            sports = persistentListOf(Sport.RUN),
            measure = GoalMeasure.DISTANCE,
            span = span,
            every = GoalEvery.WEEK,
            start = null,
            end = null,
            eventDate = null,
            target = target,
            eventDistance = "",
            eventTime = "",
            name = "",
        )

    @Test
    fun aWeeklyDistanceGoalIsStoredInMetersFromToday() {
        val record = GoalFormTexts.record(fields(), UnitSystem.Metric, today, now)!!
        assertEquals(GoalKind.VOLUME, record.kind)
        assertEquals(GoalEvery.WEEK, record.every)
        assertEquals("2026-12-10", record.start)
        assertEquals(listOf(GoalTarget(from = "2026-12-10", value = 40_000)), record.targets)
        assertEquals(64_374, GoalFormTexts.record(fields(), UnitSystem.Imperial, today, now)!!.targets!!.single().value, "40 mi")
    }

    @Test
    fun aTargetInTenthsAsChangeShowsItIsReadBackWhole() {
        // 10,000 km shown in miles is 6213.7: read back, it stays 10,000 km, not ten times that.
        val shown = GoalFormTexts.typedAmount(10_000_000, GoalMeasure.DISTANCE, sessions = false, UnitSystem.Imperial)
        assertEquals("6213.7", shown)
        val stored = GoalFormTexts.target(GoalKind.VOLUME, GoalMeasure.DISTANCE, shown, UnitSystem.Imperial)!!
        assertEquals(10_000_000.0, stored.toDouble(), 100.0)
        assertEquals(5_400, GoalFormTexts.target(GoalKind.VOLUME, GoalMeasure.MOVING_TIME, "1.5", UnitSystem.Metric), "1.5 hours")
        assertEquals(1_250, GoalFormTexts.target(GoalKind.VOLUME, GoalMeasure.ELEVATION_GAIN, "1250.4", UnitSystem.Metric), "meters")
        // A foot is 0.3048 m exactly: 625 ft is 190.5 m.
        assertEquals(191, GoalFormTexts.target(GoalKind.VOLUME, GoalMeasure.ELEVATION_GAIN, "625", UnitSystem.Imperial), "feet")
    }

    @Test
    fun aGoalWithAFieldMissingMakesNoRecord() {
        assertNull(GoalFormTexts.record(fields(target = ""), UnitSystem.Metric, today, now))
        assertNull(GoalFormTexts.record(fields(target = "-3"), UnitSystem.Metric, today, now))
        assertNull(GoalFormTexts.record(fields(span = GoalSpan.Once), UnitSystem.Metric, today, now), "a one-span goal needs its dates")
        assertNull(GoalFormTexts.record(fields(kind = GoalKind.EVENT), UnitSystem.Metric, today, now), "an event needs its date")
    }

    @Test
    fun sayWhenMetIsWrittenOnlyWhenOn() {
        assertNull(GoalFormTexts.record(fields(), UnitSystem.Metric, today, now)!!.sayWhenMet, "off by default, and off writes nothing")
        assertEquals(true, GoalFormTexts.record(fields().copy(sayWhenMet = true), UnitSystem.Metric, today, now)!!.sayWhenMet)
    }

    @Test
    fun anEditKeepsTheFieldsANewerClientAdded() {
        val stored =
            """{"${'$'}type":"app.activitytracker.goal.goal","kind":"volume","measure":"distance","every":"week",""" +
                """"start":"2026-11-02","targets":[{"from":"2026-11-02","value":40000}],"createdAt":"2026-11-01T12:00:00Z","colour":"teal"}"""
        val base = AtJson.decodeFromString(GoalRecord.serializer(), stored)
        val changed = GoalFormTexts.record(fields(target = "50"), UnitSystem.Metric, today, now, base)!!
        val written = AtJson.encodeToJsonElement(GoalRecord.serializer(), changed).jsonObject
        assertEquals(JsonPrimitive("teal"), written["colour"])
    }

    @Test
    fun aChangedTargetIsAddedFromTodayKeepingPastOnes() {
        val base = GoalFormTexts.record(fields(), UnitSystem.Metric, LocalDate(2026, 11, 2), now)!!
        val changed = GoalFormTexts.record(fields(target = "50"), UnitSystem.Metric, today, now, base)!!
        assertEquals(listOf(40_000, 50_000), changed.targets!!.map { it.value })
        assertEquals("2026-11-02", changed.start, "the goal keeps its start")
        assertEquals(
            base.targets,
            GoalFormTexts.record(fields(), UnitSystem.Metric, today, now, base)!!.targets,
            "an unchanged target adds none",
        )
    }

    @Test
    fun theFormComparesItsTargetWithTheLastPeriods() {
        val draft = GoalFormTexts.record(fields(), UnitSystem.Metric, today, now)
        val history = listOf(31_000, 44_000, 38_000, 41_000, 29_000, 46_000, 35_000, 40_000)
        assertEquals(
            "You'd have met it in 4 of the last 8 weeks",
            GoalFormTexts.historyLine(draft, history, UnitSystem.Metric)?.resolve(EnglishStrings),
        )
        assertEquals(
            "You haven't reached it in the last 2 weeks; your best was 31 km",
            GoalFormTexts.historyLine(draft, listOf(20_000, 31_000), UnitSystem.Metric)?.resolve(EnglishStrings),
        )
        assertNull(GoalFormTexts.historyLine(draft, emptyList(), UnitSystem.Metric))
        assertEquals(
            "Nothing counted in the last 2 weeks",
            GoalFormTexts.historyLine(draft, listOf(0, 0), UnitSystem.Metric)?.resolve(EnglishStrings),
        )
        assertEquals("Run 25 mi a week", GoalTexts.kindExample(GoalKind.VOLUME, UnitSystem.Imperial).resolve(EnglishStrings))
        assertEquals("Run 3 times a week", GoalTexts.kindExample(GoalKind.SESSIONS, UnitSystem.Imperial).resolve(EnglishStrings))
        assertEquals(
            "Kilometers",
            GoalFormTexts.targetLabel(GoalKind.VOLUME, GoalMeasure.DISTANCE, UnitSystem.Metric).resolve(EnglishStrings),
        )
    }

    @Test
    fun theGoalsPageSortsWeeklyLongerAndPausedGoals() {
        fun goal(record: GoalRecord, state: String = GoalState.ACTIVE, pausedUntil: String? = null) =
            GoalView(
                uri = AtUri("at://did:plc:alice/app.activitytracker.goal.goal/${record.name}"),
                cid = Cid("c"),
                record = record,
                state = state,
                pausedUntil = pausedUntil,
            )
        val weekly = GoalFormTexts.record(fields(), UnitSystem.Metric, today, now)!!.copy(name = "weekly")
        val monthly = weekly.copy(name = "monthly", every = GoalEvery.MONTH)
        val climb = weekly.copy(name = "climb", every = null, start = "2027-01-01", end = "2027-12-31")
        val event = GoalRecord(kind = GoalKind.EVENT, createdAt = now, name = "event", event = GoalEvent(date = "2027-05-02"))
        val page =
            GoalsPage.of(
                listOf(
                    goal(weekly),
                    goal(monthly),
                    goal(climb, GoalState.PAUSED),
                    goal(event),
                    goal(weekly.copy(name = "until"), GoalState.PAUSED, "2027-01-04"),
                ),
                today,
            )
        assertEquals(listOf("weekly", "until"), page.week?.goals?.map { it.record.name })
        assertEquals(LocalDate(2026, 12, 7), page.week?.start)
        assertEquals(
            listOf(GoalCardKind.Volume to listOf("monthly"), GoalCardKind.Events to listOf("event")),
            page.cards.map { it.kind to it.goals.map { g -> g.record.name } },
        )
        assertEquals(listOf("climb"), page.paused.map { it.record.name }, "paused with no end date folds into the strip")
        assertEquals(true, GoalsPage.of(emptyList(), today).isEmpty)
    }
}
