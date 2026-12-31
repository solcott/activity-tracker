package io.github.solcott.activitytracker.app.goals

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.TextSource
import io.github.solcott.activitytracker.app.text.resolve
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.app.GoalEvent
import io.github.solcott.activitytracker.lexicon.app.GoalEvery
import io.github.solcott.activitytracker.lexicon.app.GoalHistorySummary
import io.github.solcott.activitytracker.lexicon.app.GoalKind
import io.github.solcott.activitytracker.lexicon.app.GoalMeasure
import io.github.solcott.activitytracker.lexicon.app.GoalOutcome
import io.github.solcott.activitytracker.lexicon.app.GoalPeriodView
import io.github.solcott.activitytracker.lexicon.app.GoalRecord
import io.github.solcott.activitytracker.lexicon.app.GoalState
import io.github.solcott.activitytracker.lexicon.app.GoalTarget
import io.github.solcott.activitytracker.lexicon.app.GoalView
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** What the goal screens say (goals/goals-page), read in English from `strings.xml` as a UI resolves it. */
class GoalTextsTest {
    private val metric = UnitSystem.Metric

    // Thursday, in the week of Monday Dec 7 to Sunday Dec 13.
    private val today = LocalDate(2026, 12, 10)
    private val weekEnd = LocalDate(2026, 12, 13)

    private fun AppText?.read(): String? = this?.resolve(EnglishStrings)

    @Test
    fun theWeeksSentenceAddsUpWhatsLeftAndTheDaysLeft() {
        val goals = listOf(runKm(22_000, 40_000), runs(2, 3))
        assertEquals("18 km and 1 run to go, 3 days left", GoalTexts.weekSentence(goals, today, weekEnd, metric).read())
    }

    @Test
    fun threeGoalsLeftAreJoinedAsAList() {
        val goals = listOf(runKm(22_000, 40_000), runKm(30_000, 40_000), runs(2, 3))
        assertEquals("18 km, 10 km and 1 run to go, 3 days left", GoalTexts.weekSentence(goals, today, weekEnd, metric).read())
        assertEquals("18 km, 10 km and 1 run to go", GoalTexts.weekLeft(goals, metric).read())
    }

    @Test
    fun aSkippedGoalIsLeftOutOfTheSentence() {
        val skipped = runKm(22_000, 40_000, outcome = GoalOutcome.SKIPPED)
        val goals = listOf(skipped, runs(2, 3)).filter { it.counts }
        assertEquals("1 run to go, 3 days left", GoalTexts.weekSentence(goals, today, weekEnd, metric).read())
    }

    @Test
    fun metGoalsSayHowManyDaysAreToSpare() {
        val goals = listOf(runKm(41_000, 40_000, GoalOutcome.MET), runs(3, 3, GoalOutcome.MET))
        assertEquals("Both weekly goals met, 3 days to spare", GoalTexts.weekSentence(goals, today, weekEnd, metric).read())
        assertEquals(
            "Weekly goal met, a day to spare",
            GoalTexts.weekSentence(goals.take(1), LocalDate(2026, 12, 12), weekEnd, metric).read(),
        )
        assertEquals("Weekly goal met", GoalTexts.weekSentence(goals.take(1), weekEnd, weekEnd, metric).read())
    }

    @Test
    fun aGoalWithNoAudienceIsOnlyTheAthletes() {
        assertEquals(Visibility.SELF, GoalTexts.audience(runs(2, 3).copy(visibility = null)))
        assertEquals(Visibility.PUBLIC, GoalTexts.audience(runs(2, 3).copy(visibility = Visibility.PUBLIC)))
    }

    @Test
    fun theWeeksKickerNamesItsDates() {
        assertEquals("This week · Dec 7–13", GoalTexts.weekKicker(LocalDate(2026, 12, 7), weekEnd).read())
        assertEquals("Nov 30–Dec 6", GoalTexts.dates(LocalDate(2026, 11, 30), LocalDate(2026, 12, 6)).read())
    }

    @Test
    fun aGoalWithNoNameIsNamedFromItsFields() {
        assertEquals("Run 40 km a week", GoalTexts.name(runKm(0, 40_000).record, metric).read())
        assertEquals("Run · Every week", GoalTexts.kicker(runKm(0, 40_000).record).read())
        val ride = december(248_000).record
        assertEquals("Ride 600 km in December", GoalTexts.name(ride, metric).read())
        assertEquals("3 runs a week", GoalTexts.name(runs(0, 3).record, metric).read())
        assertEquals("Mine", GoalTexts.name(runKm(0, 40_000).record.copy(name = "Mine"), metric).read())
    }

    @Test
    fun aLongerGoalsChartSaysHowItStandsAgainstEvenPace() {
        assertEquals("December: 248 of 600 km, 3 days ahead", GoalTexts.paceChart(december(248_000), today, metric).read())
    }

    @Test
    fun anEventSaysItsTargetAndWeeksToGo() {
        val event =
            GoalRecord(
                kind = GoalKind.EVENT,
                createdAt = Instant.parse("2026-11-01T00:00:00Z"),
                sports = listOf(Sport.RUN),
                event = GoalEvent(date = "2027-05-02", distance = 42_195, time = 12_600),
            )
        assertEquals("3:30:00 · 42.2 km · 20 weeks to go", GoalTexts.eventLine(event, today, metric).read())
        assertEquals("Event on May 2, 2027", GoalTexts.name(event, metric).read())
    }

    @Test
    fun theHistoryHeadlineAndItsLineLeaveOutWhatIsZero() {
        val summary =
            GoalHistorySummary(counted = 9, met = 7, skipped = 2, paused = 1, average = 38_000, best = 52_000, bestStart = "2026-11-16")
        assertEquals("Met 7 of 9 counted", GoalTexts.historyHeadline(summary).read())
        assertEquals("2 skipped · 1 paused · 3 in a row", GoalTexts.historyDetail(summary, 3)?.read())
        assertNull(GoalTexts.historyDetail(summary.copy(skipped = 0, paused = 0), 1))
        assertNull(GoalTexts.historyHeadline(summary.copy(counted = 0, met = 0, skipped = 0, paused = 0)))
    }

    @Test
    fun theFiguresAreStatBlocksDatedWithoutThisYear() {
        val summary =
            GoalHistorySummary(counted = 9, met = 7, skipped = 2, paused = 1, average = 38_000, best = 52_000, bestStart = "2026-11-16")
        val figures = GoalTexts.figures(runKm(0, 40_000).record, summary, LocalDate(2026, 12, 10), metric)
        assertEquals(
            listOf("38 km" to "Weekly average", "52 km" to "Best week", "Nov 2" to "Started"),
            figures.map { it.value.read() to it.label.read() },
        )
    }

    @Test
    fun aWeekWithNothingCountingStillHasASentence() {
        val paused = runKm(10_000, 40_000).copy(state = GoalState.PAUSED, pausedUntil = "2026-12-24")
        assertEquals("Paused until Dec 24, 2026", GoalTexts.weekSetAside(listOf(paused)).read())
        assertEquals("Nothing due this week", GoalTexts.weekSetAside(emptyList()).read())
    }

    @Test
    fun aChartIsReadAsOneSentence() {
        val periods = List(8) { period(if (it < 6) GoalOutcome.MET else GoalOutcome.MISSED) }
        assertEquals("Last 8 weeks: 40 km met 6 times", GoalTexts.recentChart(runKm(0, 40_000).record, periods, metric).read())
    }

    @Test
    fun timeAndElevationAreShownInTheirUnits() {
        assertEquals("5 h 20 min", GoalTexts.time(19_200).read())
        assertEquals("40 min", GoalTexts.time(2_400).read())
        assertEquals("1,000 m", GoalTexts.amount(GoalMeasure.ELEVATION_GAIN, 1_000, metric).read())
    }

    private fun goal(record: GoalRecord, current: GoalPeriodView?, state: String = GoalState.ACTIVE) =
        GoalView(
            uri = AtUri("at://did:plc:alice/app.activitytracker.goal.goal/${record.hashCode()}"),
            cid = Cid("c"),
            record = record,
            state = state,
            current = current,
        )

    private fun period(outcome: String, value: Int = 0, target: Int = 40_000, start: String = "2026-12-07", end: String = "2026-12-13") =
        GoalPeriodView(start = start, end = end, target = target, value = value, outcome = outcome)

    private fun runKm(value: Int, target: Int, outcome: String = GoalOutcome.IN_PROGRESS) =
        goal(weekly(GoalKind.VOLUME, target).copy(measure = GoalMeasure.DISTANCE), period(outcome, value, target))

    private fun runs(value: Int, target: Int, outcome: String = GoalOutcome.IN_PROGRESS) =
        goal(weekly(GoalKind.SESSIONS, target), period(outcome, value, target))

    private fun weekly(kind: String, target: Int) =
        GoalRecord(
            kind = kind,
            createdAt = Instant.parse("2026-11-01T00:00:00Z"),
            sports = listOf(Sport.RUN),
            every = GoalEvery.WEEK,
            start = "2026-11-02",
            targets = listOf(GoalTarget(from = "2026-11-02", value = target)),
        )

    private fun december(value: Int) =
        goal(
            GoalRecord(
                kind = GoalKind.VOLUME,
                createdAt = Instant.parse("2026-11-01T00:00:00Z"),
                sports = listOf(Sport.RIDE),
                measure = GoalMeasure.DISTANCE,
                start = "2026-12-01",
                end = "2026-12-31",
                targets = listOf(GoalTarget(from = "2026-12-01", value = 600_000)),
            ),
            period(GoalOutcome.IN_PROGRESS, value, 600_000, "2026-12-01", "2026-12-31"),
        )
}

/** The shared strings as `strings.xml` holds them, plurals by English's one and other, standing in for a UI's resolver. */
internal object EnglishStrings : TextSource {
    private val xml: String by lazy {
        var dir: File? = File("").absoluteFile
        while (dir != null && !File(dir, STRINGS).exists()) dir = dir.parentFile
        File(requireNotNull(dir) { "no $STRINGS above the working directory" }, STRINGS).readText()
    }
    private val strings by lazy {
        Regex("""<string name="([^"]+)">(.*?)</string>""").findAll(xml).associate { it.groupValues[1] to unescape(it.groupValues[2]) }
    }
    private val plurals by lazy {
        Regex("""<plurals name="([^"]+)">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL).findAll(xml).associate { match ->
            match.groupValues[1] to
                Regex("""<item quantity="(\w+)">(.*?)</item>""").findAll(match.groupValues[2]).associate {
                    it.groupValues[1] to unescape(it.groupValues[2])
                }
        }
    }

    private fun unescape(text: String) = text.replace("\\'", "'").replace("&amp;", "&")

    private fun format(format: String, args: List<String>) =
        args.foldIndexed(format) { i, text, arg -> text.replace("%${i + 1}\$s", arg).replace("%${i + 1}\$d", arg) }

    override fun string(name: String, args: List<String>): String? = strings[name]?.let { format(it, args) }

    override fun plural(name: String, quantity: Int, args: List<String>): String? =
        plurals[name]?.let { items -> items[if (quantity == 1) "one" else "other"] ?: items["other"] }?.let { format(it, args) }

    override fun zone(zoneId: String, epochSeconds: Long, long: Boolean): String = zoneId

    override fun time(epochSeconds: Long, utcOffsetMinutes: Int?): String = ""

    private const val STRINGS = "ui/resources/src/commonMain/composeResources/values/strings.xml"
}
