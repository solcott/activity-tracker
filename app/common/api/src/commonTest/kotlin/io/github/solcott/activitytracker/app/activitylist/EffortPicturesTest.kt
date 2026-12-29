package io.github.solcott.activitytracker.app.activitylist

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CardPreview
import io.github.solcott.activitytracker.lexicon.app.CardSet
import io.github.solcott.activitytracker.lexicon.app.ClimbResult
import io.github.solcott.activitytracker.lexicon.app.SkiRun
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** feed/effort-pictures: which picture an activity shows, on its card and its page, and what each draws. */
class EffortPicturesTest {
    private val start = Instant.parse("2026-12-20T07:00:00Z")
    private val metric = UnitSystem.Metric

    private fun record(sport: String = Sport.STRENGTH) =
        ActivityRecord(sport = sport, startedAt = start, elapsedTime = 3_600, createdAt = start)

    private fun set(exercise: String, reps: Int? = 10, kg: Int? = null) =
        CardSet(exercise = exercise, reps = reps, weight = kg?.let { it * 1_000 })

    private val legDay =
        record()
            .copy(
                setPreview =
                    listOf(set("squat", kg = 80), set("squat", kg = 90), set("squat", kg = 90), set("row", kg = 50), set("row", kg = 50)),
                setCount = 5,
                setVolume = 3_600_000,
            )
    private val heartRate = List(60) { 100 + it }
    private val power = List(60) { 200 }

    private fun ticks(vararg climbs: Pair<String, Boolean>) =
        TickSummary(climbs.size, sends = climbs.count { it.second }, firstSends = 0, climbs = climbs.map { (g, sent) -> climb(g, sent) })

    private fun climb(grade: String, sent: Boolean, system: String = "yds") = ClimbResult(grade, gradeSystem = system, sent = sent)

    private fun written(text: String) = AppText.written(text)

    private fun kg(text: String) = AppText.named("unit_weight_kg", written(text))

    private fun card(record: ActivityRecord, ticks: TickSummary? = null, units: UnitSystem = metric) =
        EffortPictures.card(record, ticks, units)

    private fun page(record: ActivityRecord, ticks: TickSummary? = null) = EffortPictures.page(record, ticks, metric)

    @Test
    fun theFirstKindItHasIsThePictureOnCardAndPage() {
        val everything =
            legDay.copy(
                lengthTimes = listOf(30, 31),
                skiRuns = listOf(SkiRun(100, descent = 400)),
                depthProfile = listOf(0, 900, 0),
                lapSpeeds = listOf(3_000, 3_100),
                powerProfile = power,
                heartRateProfile = heartRate,
            )
        val order =
            listOf(
                CardPreview.SETS to everything,
                CardPreview.LENGTHS to everything.copy(setPreview = null),
            )
        order.forEach { (kind, record) ->
            assertEquals(kind, card(record, ticks("5.10a" to true))?.kind)
            assertEquals(kind, page(record, ticks("5.10a" to true))?.kind)
        }
        assertEquals(
            listOf(
                CardPreview.SETS,
                CardPreview.LENGTHS,
                CardPreview.ROUTES,
                CardPreview.RUNS,
                CardPreview.DEPTH,
                CardPreview.SPLITS,
                CardPreview.POWER,
                CardPreview.HEART_RATE,
            ),
            CardPreviews.available(everything, ticks("5.10a" to true)),
        )
    }

    @Test
    fun aHiddenKindFallsThroughToTheNext() {
        val ride = record(Sport.RIDE).copy(powerProfile = power, heartRateProfile = heartRate)
        assertEquals(CardPreview.POWER, card(ride)?.kind)
        assertEquals(CardPreview.HEART_RATE, card(ride.copy(powerProfile = null))?.kind)
        assertNull(card(ride.copy(powerProfile = null, heartRateProfile = null)))
    }

    @Test
    fun theAthletesChoiceWinsAndNoneIsAboutTheCardAlone() {
        val session = legDay.copy(heartRateProfile = heartRate)
        val chosen = session.copy(cardPreview = CardPreview.HEART_RATE)
        assertEquals(CardPreview.HEART_RATE, card(chosen)?.kind)
        assertEquals(CardPreview.HEART_RATE, page(chosen)?.kind)
        val none = session.copy(cardPreview = CardPreview.NONE)
        assertNull(card(none))
        assertEquals(CardPreview.SETS, page(none)?.kind)
    }

    @Test
    fun withARoutePowerAndHeartRateShowOnlyWhenChosen() {
        val run = record(Sport.RUN).copy(polyline = "abc", heartRateProfile = heartRate, powerProfile = power)
        assertNull(card(run))
        assertEquals(CardPreview.HEART_RATE, card(run.copy(cardPreview = CardPreview.HEART_RATE))?.kind)
        assertEquals(CardPreview.SPLITS, card(run.copy(lapSpeeds = listOf(3_000, 3_100)))?.kind)
        assertNull(page(run.copy(lapSpeeds = listOf(3_000, 3_100))), "the map leads its page")
    }

    @Test
    fun setsAreRowsByExerciseAsLongAsTheirWeight() {
        val picture = assertNotNull(card(legDay))
        val rows = picture.sets!!.rows
        assertEquals(listOf(3, 2), rows.map { it.blocks.size })
        assertEquals(listOf(80.0 / 90, 1.0, 1.0), rows[0].blocks.map { it.length })
        assertEquals(AppText.dotted(AppText.named("picture_times", written("3"), written("10")), kg("90")), rows[0].summary)
        assertEquals(listOf(AppText.count("picture_sets", 5), StatText.totalWeight(3_600_000, metric)), picture.captions)
        assertEquals(AppText.joined(listOf(AppText.named("card_preview_sets")) + picture.captions), picture.spoken)
        assertNull(picture.sets.more)
        assertEquals(listOf(false, false, false, true, false), picture.tileBars!!.bars.map { it.gapBefore })
    }

    @Test
    fun setsReadInPoundsWhenTheViewerDoes() {
        val picture = assertNotNull(card(legDay, units = UnitSystem.Imperial))
        assertEquals(StatText.totalWeight(3_600_000, UnitSystem.Imperial), picture.captions[1])
        assertEquals("unit_weight_lb", (picture.captions[1] as AppText.Named).name)
    }

    @Test
    fun bodyweightSetsAreAsLongAsTheirRepsAndSayNoWeight() {
        val picture = assertNotNull(card(record().copy(setPreview = listOf(set("push_up", 20), set("push_up", 10)), setCount = 2)))
        assertEquals(listOf(1.0, 0.5), picture.sets!!.rows[0].blocks.map { it.length })
        assertEquals(AppText.count("picture_sets", 2), picture.sets.rows[0].summary, "reps that differ are left out")
        assertEquals(1, picture.captions.size)
    }

    @Test
    fun aSetWithNoWeightAmongWeightedOnesIsShortAndOutlined() {
        val rows = card(record().copy(setPreview = listOf(set("squat", kg = 100), set("plank", reps = null))))!!.sets!!.rows
        assertTrue(rows[1].blocks.single().outlined)
        assertTrue(rows[1].blocks.single().length < 0.5)
    }

    @Test
    fun aHoldAmongBodyweightSetsIsShortAndOutlined() {
        val rows = card(record().copy(setPreview = listOf(set("push_up", 20), set("plank", reps = null))))!!.sets!!.rows
        assertEquals(1.0, rows[0].blocks.single().length)
        assertTrue(!rows[0].blocks.single().outlined)
        assertTrue(rows[1].blocks.single().outlined)
        assertTrue(rows[1].blocks.single().length < 0.5)
    }

    @Test
    fun aCircuitIsOneRowPerExercise() {
        val rounds = List(3) { listOf(set("squat", kg = 60), set("row", kg = 40)) }.flatten()
        assertEquals(listOf(3, 3), card(record().copy(setPreview = rounds))!!.sets!!.rows.map { it.blocks.size })
    }

    @Test
    fun aCardNamesFourExercisesAndAPageEight() {
        val session = record().copy(setPreview = List(10) { set("exercise$it", kg = 10) })
        assertEquals(4, card(session)!!.sets!!.rows.size)
        assertEquals(AppText.count("picture_more", 6), card(session)!!.sets!!.more)
        assertEquals(8, page(session)!!.sets!!.rows.size)
        assertEquals(10, card(session)!!.tileBars!!.bars.size, "the small tile still has every set")
    }

    @Test
    fun everyRowsBlocksFitAtOneScale() {
        for (count in listOf(12, 59)) {
            val picture = card(record().copy(setPreview = List(count) { set("squat", kg = 100) } + set("row", kg = 50)))!!.sets!!
            assertTrue(picture.blockUnit(104.0) * count + picture.blockGap(104.0) * (count - 1) <= 104.0 + 0.01)
            assertTrue(picture.blockUnit(104.0) > 1)
        }
        assertEquals(36.0, card(legDay)!!.sets!!.blockUnit(200.0))
    }

    @Test
    fun lengthsAreTallerWhenFasterAndPartAtRests() {
        val swim =
            record(Sport.SWIM).copy(lengthTimes = listOf(30, 25, 35, 30), lengthRests = listOf(1), lengthCount = 4, poolLength = 2_500)
        val picture = assertNotNull(card(swim))
        val bars = picture.bars!!.bars
        assertEquals(1.0, bars[1].height)
        assertEquals(bars[2], bars.minBy { it.height })
        assertEquals(listOf(false, false, true, false), bars.map { it.gapBefore })
        assertEquals(AppText.named("picture_times", written("4"), AppText.named("unit_elevation_m", written("25"))), picture.caption)
        val averaged = card(swim.copy(lengthCount = 400, poolLength = 2_286))!!
        assertEquals(AppText.named("picture_times", written("400"), AppText.named("unit_pool_yd", written("25"))), averaged.caption)
        // As the page's own figure says them: whole meters before yards, and whole.
        for ((length, meters) in mapOf(3_200 to "32", 3_333 to "33")) {
            val pool = AppText.named("unit_elevation_m", written(meters))
            assertEquals(AppText.named("picture_times", written("4"), pool), card(swim.copy(poolLength = length))!!.caption)
        }
    }

    @Test
    fun longSummariesWrapBeforeTheySqueezeTheNames() {
        val picture = card(legDay)!!.sets!!
        assertEquals(ExerciseColumnWidths(names = 80.0, summaries = 60.0), picture.columns(328.0, 104.0, 12.0, 80.0, 60.0))
        assertEquals(ExerciseColumnWidths(names = 72.0, summaries = 128.0), picture.columns(320.0, 96.0, 12.0, 150.0, 200.0))
        assertEquals(0.0, picture.columns(100.0, 104.0, 12.0, 80.0, 60.0).names)
    }

    @Test
    fun barsFillTheWidthWithTheirGaps() {
        val swim = record(Sport.SWIM).copy(lengthTimes = List(40) { 30 }, lengthRests = listOf(7, 15))
        val spans = card(swim)!!.bars!!.place(width = 320.0, gap = 8.0)
        assertEquals(320.0, spans.last().x + spans.last().width, 1.0)
        assertTrue(spans[8].x - spans[7].x > spans[7].x - spans[6].x)
    }

    @Test
    fun routesRiseToTheirGradeSentOrNot() {
        val climbs = arrayOf("5.9" to true, "5.10a" to true, "5.12a" to false)
        val picture = assertNotNull(card(record(Sport.CLIMB), ticks(*climbs)))
        val lines = picture.routes!!.lines
        assertEquals(listOf(true, true, false), lines.map { it.sent })
        assertEquals(1.0, lines[2].height)
        assertTrue(lines[0].height < lines[1].height && lines[0].height > 0)
        assertEquals(climbs.map { written(it.first) }, lines.map { it.label })
        assertEquals(AppText.named("picture_routes_sent", written("2"), written("3")), picture.caption)
    }

    @Test
    fun manyRoutesLabelOnlyTheHardest() {
        val climbs = Array(14) { (if (it == 8) "5.11c" else "5.9") to true }
        val lines = card(record(Sport.CLIMB), ticks(*climbs))!!.routes!!.lines
        assertEquals(14, lines.size)
        assertEquals(listOf(8), lines.indices.filter { lines[it].label != null })
    }

    @Test
    fun hiddenTicksOrUnknownGradesAreNoRoutes() {
        assertNull(card(record(Sport.CLIMB)))
        val unknown = TickSummary(1, sends = 1, firstSends = 0, climbs = listOf(climb("hard", true, system = "ours")))
        assertNull(card(record(Sport.CLIMB), unknown))
    }

    @Test
    fun aSkiDayWithNoMapIsItsRunsAndTheirDescent() {
        val ski = record(Sport.SKI).copy(skiRuns = listOf(400L, 300, 300).map { SkiRun(100, descent = it) })
        val picture = assertNotNull(card(ski))
        assertEquals(listOf(1.0, 0.75, 0.75), picture.bars!!.bars.map { it.height })
        assertEquals(listOf(AppText.count("picture_runs", 3), StatText.elevation(1_000.0, metric)), picture.captions)
    }

    @Test
    fun aDropoutBreaksTheLineAndIsntDrawnAtZero() {
        val values = List(60) { if (it in 20..<30) 0 else 120 }
        val yoga = record(Sport.YOGA).copy(heartRateProfile = values, maxHeartRate = 141)
        val picture = assertNotNull(card(yoga))
        val points = picture.chart!!.points
        assertEquals(50, points.size)
        assertTrue(points.all { it.y == 120.0 })
        assertEquals(listOf(20), points.indices.filter { points[it].gapBefore })
        assertEquals(AppText.named("chart_max_only", StatText.heartRate(141)), picture.caption)
        assertNull(card(yoga.copy(heartRateProfile = List(60) { if (it == 3) 120 else 0 })), "one reading is no line")
    }
}
