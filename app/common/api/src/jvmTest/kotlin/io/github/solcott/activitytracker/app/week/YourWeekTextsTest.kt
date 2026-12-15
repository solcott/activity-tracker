package io.github.solcott.activitytracker.app.week

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.TextSource
import io.github.solcott.activitytracker.app.text.resolve
import io.github.solcott.activitytracker.data.activity.WeekDay
import io.github.solcott.activitytracker.data.activity.WeekSummary
import io.github.solcott.activitytracker.data.units.UnitSystem
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/** What the Your week card says and draws (ui/app-shell), read in English from `strings.xml` as a UI resolves it. */
class YourWeekTextsTest {
    // Monday, December 8, 2025.
    private val monday = LocalDate(2025, 12, 8)

    private fun AppText.read(): String = resolve(EnglishStrings)

    /** A week whose [today] is [monday] plus a number of days, with this week's and last week's days by offset from Monday. */
    private fun week(today: Int, thisWeek: Map<Int, WeekDay.() -> WeekDay>, lastWeek: Map<Int, WeekDay.() -> WeekDay> = emptyMap()) =
        WeekSummary(
            monday.plus(DatePeriod(days = today)),
            days(monday, thisWeek),
            days(monday.plus(DatePeriod(days = -7)), lastWeek),
        )

    private fun days(start: LocalDate, days: Map<Int, WeekDay.() -> WeekDay>) =
        List(7) { offset -> WeekDay(start.plus(DatePeriod(days = offset))).let { days[offset]?.invoke(it) ?: it } }

    private fun did(time: Duration, meters: Long = 0, activities: Int = 1): WeekDay.() -> WeekDay = {
        copy(movingTime = time, distance = meters, activities = activities)
    }

    @Test
    fun theCardReadsTheWeeksDatesAndItsThreeFigures() {
        val week =
            week(
                today = 3,
                thisWeek =
                    mapOf(
                        0 to did(1.hours + 10.minutes, 12_100),
                        2 to did(2.hours + 50.minutes, 26_000),
                        3 to did(2.hours + 12.minutes, 12_430, activities = 2),
                    ),
            )
        assertEquals("Your week", YourWeekTexts.kicker().read())
        assertEquals("Dec 8 – 14", YourWeekTexts.dates(week).read())
        assertEquals(
            listOf("Time" to "6 h 12", "Distance" to "31.4 mi", "Activities" to "4"),
            YourWeekTexts.figures(week, UnitSystem.Imperial).map { it.label.read() to it.value.read() },
        )
        assertEquals("50.5 km", YourWeekTexts.distance(week, UnitSystem.Metric).read())
        assertFalse(YourWeekTexts.folded(week))
    }

    @Test
    fun aWeekAcrossTwoMonthsNamesBoth() {
        val week = WeekSummary.build(LocalDate(2025, 12, 31), kotlinx.datetime.TimeZone.UTC, emptyList())
        assertEquals("Dec 29 – Jan 4", YourWeekTexts.dates(week).read())
    }

    @Test
    fun oneShortRunIsDrawnAgainstLastWeeksLongestDay() {
        val week = week(today = 4, thisWeek = mapOf(2 to did(32.minutes)), lastWeek = mapOf(2 to did(1.hours + 28.minutes)))
        val bars = YourWeekTexts.bars(week)
        assertEquals(7, bars.size)
        assertEquals(32.0 / 88.0, bars[2].fraction, 0.001)
        assertTrue(bars[2].active)
        assertEquals(listOf(0.0), bars.filterIndexed { index, _ -> index != 2 }.map { it.fraction }.distinct())
        assertEquals("32 min", YourWeekTexts.time(week).read())
    }

    @Test
    fun aNewBestDayIsFullHeightAndTheRestShrinkToItsScale() {
        val week =
            week(
                today = 5,
                thisWeek = mapOf(0 to did(1.hours + 30.minutes), 5 to did(3.hours)),
                lastWeek = mapOf(5 to did(2.hours)),
            )
        val bars = YourWeekTexts.bars(week)
        assertEquals(1.0, bars[5].fraction)
        assertEquals(0.5, bars[0].fraction)
    }

    @Test
    fun daysArePastTodayOrFutureAndCarryTheirInitials() {
        val bars = YourWeekTexts.bars(week(today = 2, thisWeek = emptyMap()))
        assertEquals(
            listOf(WeekDayWhen.Past, WeekDayWhen.Past, WeekDayWhen.Today) + List(4) { WeekDayWhen.Future },
            bars.map { it.day },
        )
        assertEquals("MTWTFSS", bars.joinToString("") { it.initial.read() })
    }

    @Test
    fun mondayMorningFoldsToOneLine() {
        val week = week(today = 0, thisWeek = emptyMap(), lastWeek = mapOf(5 to did(3.hours)))
        assertTrue(YourWeekTexts.folded(week))
        assertEquals("Nothing recorded this week", YourWeekTexts.nothingYet().read())
        assertEquals("Your week, nothing recorded yet", YourWeekTexts.spoken(week, UnitSystem.Imperial).read())
    }

    @Test
    fun aScreenReaderReadsTheCardAsOneSentence() {
        val week =
            week(
                today = 3,
                thisWeek = mapOf(0 to did(40.minutes, 7_000), 2 to did(30.minutes, 7_001)),
            )
        assertEquals(
            "Your week, Dec 8 to 14: 1 hour 10 minutes, 8.7 miles, 2 activities. Active Monday and Wednesday.",
            YourWeekTexts.spoken(week, UnitSystem.Imperial).read(),
        )
        val three = week(today = 4, thisWeek = mapOf(0 to did(1.hours, 1_000), 2 to did(1.minutes), 4 to did(1.minutes)))
        assertEquals(
            "Your week, Dec 8 to 14: 1 hour 2 minutes, 1 kilometer, 3 activities. Active Monday, Wednesday and Friday.",
            YourWeekTexts.spoken(three, UnitSystem.Metric).read(),
        )
    }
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
