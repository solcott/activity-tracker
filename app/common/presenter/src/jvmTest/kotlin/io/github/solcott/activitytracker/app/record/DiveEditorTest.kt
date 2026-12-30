package io.github.solcott.activitytracker.app.record

import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.presenterTestOf
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DiveText
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.CommonTank
import io.github.solcott.activitytracker.data.activity.DiveChange
import io.github.solcott.activitytracker.data.activity.FigureEdit
import io.github.solcott.activitytracker.data.activity.FiguresChange
import io.github.solcott.activitytracker.data.activity.TokenEdit
import io.github.solcott.activitytracker.data.activity.withFigures
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.WaterType
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone

/** The Dive strip and its tank sheet (feed/dive-editor), one test per scenario, over the entry form that holds them. */
@Suppress("TooManyFunctions") // One per scenario.
class DiveEditorTest {
    private data class Form(val fields: EntryFields, val editor: EntryEditor, val change: FiguresChange?) : CircuitUiState {
        val dive: DiveField
            get() = assertNotNull(fields.dive)

        val sheet: TankSheet
            get() = assertNotNull(dive.sheet)
    }

    private val now = Instant.parse("2026-12-27T01:30:00Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }
    private val air = ActivityDiveGas(21, helium = 0)
    private val al80 = ActivityDiveTank(gas = air, volume = 11_100, startPressure = 200_000, endPressure = 60_000)
    private val al40 =
        ActivityDiveTank(gas = ActivityDiveGas(50, helium = 0), volume = 5_700, startPressure = 190_000, endPressure = 120_000)
    private val scuba = ActivityType(Sport.DIVE)

    private lateinit var scheduler: TestCoroutineScheduler
    private var last: Form? = null
    private val type = androidx.compose.runtime.mutableStateOf(scuba)

    private fun saved(dive: ActivityDive?, sport: String = Sport.DIVE) =
        ActivityRecord(
            sport = sport,
            startedAt = Instant.parse("2026-12-26T00:41:23Z"),
            elapsedTime = 2_880,
            dive = dive,
            utcOffset = -420,
            createdAt = Instant.parse("2026-12-26T02:00:00Z"),
        )

    private fun form(
        record: ActivityRecord? = null,
        units: UnitSystem = UnitSystem.Metric,
        type: ActivityType = record?.let { ActivityType(it.sport) } ?: scuba,
        block: suspend CircuitReceiveTurbine<Form>.() -> Unit,
    ) = runTest {
        scheduler = testScheduler
        last = null
        this@DiveEditorTest.type.value = type
        presenterTestOf({
            val editor = rememberEntryEditor(clock, TimeZone.of("America/Denver"), units)
            androidx.compose.runtime.SideEffect { if (record != null && last == null) editor.seed(record, refill = false) }
            Form(editor.fields(this@DiveEditorTest.type.value), editor, editor.change)
        }) {
            block()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun CircuitReceiveTurbine<Form>.settled(): Form {
        scheduler.runCurrent()
        val next = runCatching { expectMostRecentItem() }.getOrNull() ?: last
        last = next
        return checkNotNull(next)
    }

    private fun CircuitReceiveTurbine<Form>.after(vararg events: DiveEvent): Form {
        events.forEach { settled().dive.eventSink(it) }
        return settled()
    }

    private fun CircuitReceiveTurbine<Form>.write(text: String, field: Form.() -> EntryFigureField): Form {
        settled().field().text.setTextAndPlaceCursorAtEnd(text)
        return settled()
    }

    private fun CircuitReceiveTurbine<Form>.write(figure: DiveFigure, text: String) = write(text) { dive.field(figure) }

    private fun CircuitReceiveTurbine<Form>.minutes(text: String) = write(text) { EntryFigureField(fields.minutes) }

    private fun CircuitReceiveTurbine<Form>.pick(type: ActivityType): Form {
        settled()
        this@DiveEditorTest.type.value = type
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        return settled()
    }

    private fun CircuitReceiveTurbine<Form>.addTank(size: CommonTank, start: String, end: String, oxygen: String? = null): Form {
        after(DiveEvent.AddTank, DiveEvent.SizePicked(size.name))
        if (oxygen != null) {
            after(DiveEvent.GasPicked(TankGas.Other))
            write(oxygen) { sheet.oxygen }
        }
        write(start) { sheet.start }
        write(end) { sheet.end }
        return after(DiveEvent.Confirm)
    }

    private fun Form.draft(): ActivityDraft =
        editor.applyTo(ActivityDraft(type = type.value, title = null, description = null, now, elapsed = Duration.ZERO))

    private fun Form.typedDive(): ActivityDive = assertNotNull(draft().dive)

    @Test
    fun aDiveFromAPaperLogbook() = form {
        minutes("48")
        write(DiveFigure.MaxDepth, "30.2")
        write(DiveFigure.WaterTemp, "26")
        write(DiveFigure.AvgDepth, "14.5")
        addTank(CommonTank.AL80, "200", "60")
        val typed = addTank(CommonTank.AL40, "190", "120", oxygen = "50")
        assertEquals(listOf(al80, al40), typed.dive.tanks.map { it.tank })
        assertEquals(3_020L to 260L, typed.dive.maxDepthCentimeters to typed.dive.waterTempTenths)
        assertEquals(
            DiveText.gasRate(checkNotNull(typed.dive.airUse) / 1_000.0, UnitSystem.Metric),
            DiveText.gasRate(16.6, UnitSystem.Metric),
        )
        assertTrue(typed.fields.complete)
        val dive = typed.typedDive()
        assertEquals(3_020L to 1_450L, dive.maxDepth to dive.avgDepth)
        assertEquals(260, dive.minTemperature)
        assertNull(typed.draft().avgTemperatureCelsius, "it's the water's")
        assertEquals(typed.dive.airUse, dive.rmv)
        assertEquals(listOf(21, 50), dive.gases.orEmpty().map { it.oxygen })
    }

    @Test
    fun nothingKnownStoresNothing() = form {
        val typed = minutes("40")
        assertEquals(AppText.named("dive_none"), DiveTexts.summary(typed.dive))
        assertNull(typed.draft().dive)
    }

    @Test
    fun theStripFollowsTheSportAndWhatIsHeld() {
        form(saved(ActivityDive(maxDepth = 300), sport = Sport.SWIM)) {
            assertNotNull(settled().fields.dive, "a swim that holds a depth")
            assertEquals(DiveChange(maxDepth = FigureEdit(null)), write(DiveFigure.MaxDepth, "").change?.dive)
        }
        form(saved(ActivityDive(site = "Blue Hole"), sport = Sport.SWIM)) { assertNull(settled().fields.dive, "a site has its own strip") }
        form(type = ActivityType(Sport.RUN)) { assertNull(settled().fields.dive) }
    }

    @Test
    fun aRecordedDiveHasNoStrip() = runTest {
        scheduler = testScheduler
        val record = saved(ActivityDive(maxDepth = 3_000))
        presenterTestOf({
            val editor = rememberEntryEditor(clock, TimeZone.UTC, UnitSystem.Metric)
            androidx.compose.runtime.SideEffect { editor.seedRecording(record, setOf("calories"), refill = false) }
            Form(editor.fields(scuba), editor, editor.change)
        }) {
            assertNull(settled().fields.dive)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun moreIsOpenOnceItHoldsSomething() {
        form { assertFalse(settled().dive.moreOpen) }
        form(saved(ActivityDive(maxDepth = 1_800))) { assertFalse(settled().dive.moreOpen) }
        for (held in listOf(ActivityDive(bottomTime = 1_800), ActivityDive(diveNumber = 3), ActivityDive(waterType = WaterType.SALT))) {
            form(saved(held)) { assertTrue(settled().dive.moreOpen, "$held") }
        }
        form {
            after(DiveEvent.MoreChanged(true), DiveEvent.WaterPicked(WaterType.SALT))
            val dive = write(DiveFigure.DiveNumber, "212").typedDive()
            assertEquals(212 to WaterType.SALT, dive.diveNumber to dive.waterType)
        }
    }

    @Test
    fun aStoredWaterTheFormDoesNotOfferIsKept() =
        form(saved(ActivityDive(waterType = WaterType.EN13319))) {
            val opened = settled()
            assertEquals(WaterType.EN13319, opened.dive.waters.single { it.selected }.token)
            assertNull(opened.change)
            assertEquals(DiveChange(waterType = TokenEdit(null)), after(DiveEvent.WaterPicked(null)).change?.dive)
        }

    @Test
    fun feetAndPsiAreStoredInTheRecordsUnits() =
        form(units = UnitSystem.Imperial) {
            minutes("30")
            write(DiveFigure.MaxDepth, "100")
            val typed = addTank(CommonTank.AL80, "3000", "700")
            assertEquals(3_048, typed.typedDive().maxDepth)
            val tank = typed.dive.tanks.single()
            assertEquals(
                AppText.named("stat_pressure_range", AppText.written("207"), DiveText.pressure(48.0, UnitSystem.Metric)),
                tank.pressures(UnitSystem.Metric),
            )
        }

    @Test
    fun anUnchangedFigureKeepsItsExactValueInOtherUnits() {
        val stored =
            ActivityDive(maxDepth = 3_048, avgDepth = 1_437, tanks = listOf(al80.copy(startPressure = 206_843, endPressure = 48_263)))
        for (units in UnitSystem.entries) {
            form(saved(stored), units) {
                assertNull(settled().change)
                assertEquals(
                    FiguresChange(dive = DiveChange(visibility = FigureEdit(if (units == UnitSystem.Metric) 2_500 else 762))),
                    write(DiveFigure.Visibility, "25").change,
                )
                after(DiveEvent.OpenTank(0))
                val sameText = settled().sheet.start.text.text.toString()
                assertNull(write(sameText) { sheet.start }.let { after(DiveEvent.Confirm) }.change?.dive?.tanks, "$units")
            }
        }
    }

    @Test
    fun switchingUnitsLeavesTypedDigits() =
        form(saved(ActivityDive(maxDepth = 3_000, avgDepth = 1_500, minTemperature = 260))) {
            write(DiveFigure.AvgDepth, "14")
            settled().fields.eventSink(EntryEvent.UnitsChanged(UnitSystem.Imperial))
            val dive = settled().dive
            assertEquals(
                listOf("98.4", "14", "78.8"),
                listOf(dive.maxDepth, dive.avgDepth, dive.waterTemp).map { it.text.text.toString() },
            )
        }

    @Test
    fun eachFigureHasItsLimits() = form {
        minutes("48")
        val limits =
            listOf(
                Triple(DiveFigure.MaxDepth, "400", "400.1"),
                Triple(DiveFigure.MaxDepth, "0.1", "0"),
                Triple(DiveFigure.WaterTemp, "45", "45.1"),
                Triple(DiveFigure.WaterTemp, "-5", "-5.1"),
                Triple(DiveFigure.Visibility, "150", "150.1"),
                Triple(DiveFigure.Visibility, "0", "-1"),
                Triple(DiveFigure.BottomTime, "1", "0"),
                Triple(DiveFigure.BottomTime, "48", "1.5"),
                Triple(DiveFigure.DiveNumber, "100000", "100001"),
                Triple(DiveFigure.DiveNumber, "1", "0"),
            )
        for ((figure, allowed, past) in limits) {
            assertTrue(write(figure, allowed).fields.complete, "$figure takes $allowed")
            for (wrong in listOf(past, "abc")) {
                val refused = write(figure, wrong)
                assertEquals(DiveTexts.wrong(figure, UnitSystem.Metric), refused.dive.field(figure).problem, "$figure refuses $wrong")
                assertFalse(refused.fields.complete)
            }
            write(figure, "")
        }
        assertEquals(0, write(DiveFigure.Visibility, "0").typedDive().visibility)
    }

    @Test
    fun averageAndBottomTimeAreHeldToTheDive() = form {
        minutes("48")
        write(DiveFigure.MaxDepth, "18")
        val deep = write(DiveFigure.AvgDepth, "21")
        assertEquals(DiveTexts.averageBelowMax, deep.dive.avgDepth.problem)
        assertFalse(deep.fields.complete)
        assertTrue(write(DiveFigure.AvgDepth, "18").fields.complete)
        val long = write(DiveFigure.BottomTime, "60")
        assertEquals(DiveTexts.bottomTimeTooLong, long.dive.bottomTime.problem)
        assertFalse(long.fields.complete)
        assertTrue(minutes("60").fields.complete)
    }

    @Test
    fun aStoredValueOutsideItsLimitIsKeptUntilChanged() =
        form(saved(ActivityDive(maxDepth = 1_000, avgDepth = 1_200, bottomTime = 9_000))) {
            assertTrue(settled().fields.complete)
            assertNull(settled().change)
            assertFalse(write(DiveFigure.AvgDepth, "11").fields.complete)
        }

    @Test
    fun onlyTheGasIsKnown() = form {
        assertEquals(TankGas.Air, after(DiveEvent.AddTank).sheet.gases.single { it.selected }.gas)
        assertTrue(settled().sheet.isNew)
        val added = after(DiveEvent.GasPicked(TankGas.EAN32), DiveEvent.Confirm)
        assertNull(added.dive.sheet)
        assertEquals(DiveText.gasName(32, 0), added.dive.tanks.single().title)
        assertEquals(listOf(ActivityDiveGas(32, helium = 0)), added.typedDive().gases)
    }

    @Test
    fun aCanceledTankIsAsItWas() =
        form(saved(ActivityDive(tanks = listOf(al80)))) {
            after(DiveEvent.OpenTank(0))
            assertEquals("60", settled().sheet.end.text.text.toString())
            write("90") { sheet.end }
            val canceled = after(DiveEvent.Cancel)
            assertNull(canceled.dive.sheet)
            assertNull(canceled.change)
            assertEquals("60", after(DiveEvent.OpenTank(0)).sheet.end.text.text.toString())
        }

    @Test
    fun tanksAreRemovedFromTheSheetOrTheRow() =
        form(saved(ActivityDive(tanks = listOf(al80, al40)))) {
            val one = after(DiveEvent.OpenTank(0), DiveEvent.Remove)
            assertEquals(listOf(al40), one.change?.dive?.tanks)
            assertNull(one.dive.sheet)
            assertEquals(emptyList(), after(DiveEvent.RemoveTank(0)).change?.dive?.tanks)
        }

    @Test
    fun aDiveHoldsEightTanks() =
        form(saved(ActivityDive(tanks = List(7) { al80 }))) {
            assertTrue(settled().dive.canAddTank)
            val full = after(DiveEvent.AddTank, DiveEvent.Confirm)
            assertFalse(full.dive.canAddTank)
            assertNull(after(DiveEvent.AddTank).dive.sheet)
        }

    @Test
    fun anotherMixIsTypedInPercents() = form {
        after(DiveEvent.AddTank)
        val empty = after(DiveEvent.GasPicked(TankGas.Other))
        assertFalse(empty.sheet.canConfirm, "a mix needs its oxygen")
        assertNull(empty.sheet.oxygen.problem)
        write("60") { sheet.oxygen }
        val over = write("50") { sheet.helium }
        assertEquals(DiveTexts.tooMuchGas, over.sheet.helium.problem)
        assertFalse(over.sheet.canConfirm)
        assertEquals(DiveTexts.wrongOxygen, write("0") { sheet.oxygen }.sheet.oxygen.problem)
        assertNotNull(write("18.5") { sheet.oxygen }.sheet.oxygen.problem)
        write("18") { sheet.oxygen }
        assertTrue(write("45") { sheet.helium }.sheet.canConfirm)
        val added = after(DiveEvent.Confirm)
        assertEquals(DiveText.gasName(18, 45), added.dive.tanks.single().title)
        val opened = after(DiveEvent.OpenTank(0)).sheet
        assertEquals(TankGas.Other, opened.gases.single { it.selected }.gas)
        assertEquals("18" to "45", opened.oxygen.text.text.toString() to opened.helium.text.text.toString())
    }

    @Test
    fun aSizeIsTypedInLitersOrCubicFeet() {
        form {
            after(DiveEvent.AddTank)
            val other = after(DiveEvent.SizePicked(TankSizeChoice.OTHER)).sheet
            assertTrue(other.typesSize && !other.typesCubicFeet && !other.canConfirm)
            for (wrong in listOf("0.4", "50.1", "x")) assertEquals(
                DiveTexts.wrongLiters,
                write(wrong) { sheet.liters }.sheet.liters.problem,
            )
            write("8.5") { sheet.liters }
            assertEquals(8_500, after(DiveEvent.Confirm).dive.tanks.single().tank.volume)
        }
        form(units = UnitSystem.Imperial) {
            after(DiveEvent.AddTank)
            assertTrue(after(DiveEvent.SizePicked(TankSizeChoice.OTHER)).sheet.typesCubicFeet)
            assertFalse(write("80") { sheet.cubicFeet }.sheet.canConfirm)
            assertEquals(DiveTexts.wrongRatedSize, write("30") { sheet.ratedPressure }.sheet.ratedPressure.problem)
            write("3000") { sheet.ratedPressure }
            val liters = checkNotNull(after(DiveEvent.Confirm).dive.tanks.single().tank.volume) / 1_000.0
            assertEquals(11.1, liters, absoluteTolerance = 0.2)
        }
    }

    @Test
    fun aStoredSizeThatIsNoCommonTanksIsKept() =
        form(saved(ActivityDive(tanks = listOf(al80.copy(volume = 11_600))))) {
            val picked = after(DiveEvent.OpenTank(0)).sheet.sizes.single { it.selected }
            assertEquals(TankSizeChoice.STORED to 11_600L, picked.id to picked.milliliters)
            write("90") { sheet.end }
            val tank = after(DiveEvent.Confirm).dive.tanks.single().tank
            assertEquals(11_600L to 90_000L, tank.volume to tank.endPressure)
        }

    @Test
    fun aChangedTankDropsTheGasItsTransmitterCounted() =
        form(saved(ActivityDive(tanks = listOf(al80.copy(volumeUsed = 1_500))))) {
            assertNull(after(DiveEvent.OpenTank(0), DiveEvent.Confirm).change)
            after(DiveEvent.OpenTank(0))
            write("90") { sheet.end }
            assertNull(after(DiveEvent.Confirm).dive.tanks.single().tank.volumeUsed)
        }

    @Test
    fun aStoredTankWithNoGasIsConfirmedAsItIs() =
        form(saved(ActivityDive(tanks = listOf(ActivityDiveTank(startPressure = 200_000))))) {
            val sheet = after(DiveEvent.OpenTank(0)).sheet
            assertTrue(sheet.gases.none { it.selected } && sheet.canConfirm)
            assertNull(after(DiveEvent.Confirm).change)
        }

    @Test
    fun pressuresHaveTheirLimits() = form {
        after(DiveEvent.AddTank)
        assertTrue(write("60") { sheet.end }.sheet.canConfirm, "either alone")
        write("60") { sheet.start }
        val swapped = write("200") { sheet.end }
        assertEquals(DiveTexts.endAboveStart, swapped.sheet.end.problem)
        assertFalse(swapped.sheet.canConfirm)
        assertTrue(write("0") { sheet.end }.sheet.canConfirm)
        for (wrong in listOf("3000", "0")) {
            assertEquals(DiveTexts.wrongStart(UnitSystem.Metric), write(wrong) { sheet.start }.sheet.start.problem)
        }
    }

    @Test
    fun airUseFollowsWhatItComesFrom() =
        form(saved(ActivityDive(maxDepth = 3_000, avgDepth = 1_450, tanks = listOf(al80, al40)))) {
            val first = checkNotNull(settled().dive.airUse)
            val longer = minutes("60")
            assertEquals(first * 48 / 60.0, checkNotNull(longer.dive.airUse).toDouble(), absoluteTolerance = 1.0)
            assertEquals(
                longer.dive.airUse,
                saved(ActivityDive(avgDepth = 1_450, tanks = listOf(al80, al40))).withFigures(longer.change).dive?.rmv,
            )
            after(DiveEvent.OpenTank(1))
            write("") { sheet.end }
            assertNull(after(DiveEvent.Confirm).dive.airUse)
        }

    @Test
    fun aComputersAirUseStaysThroughAnUnrelatedChange() {
        val stored = saved(ActivityDive(avgDepth = 1_450, tanks = listOf(al80), rmv = 14_200))
        form(stored) {
            val typed = write(DiveFigure.Visibility, "25")
            assertEquals(14_200, typed.dive.airUse)
            assertEquals(14_200, stored.withFigures(typed.change).dive?.rmv)
        }
    }

    @Test
    fun freedivingHasNoTanks() {
        for (sub in listOf(SubSport.APNEA, SubSport.APNEA_HUNT, SubSport.POOL_APNEA)) {
            form(type = ActivityType(Sport.DIVE, sub)) {
                val dive = settled().dive
                assertFalse(dive.offersTanks || dive.offers(DiveFigure.BottomTime), sub)
                assertTrue(listOf(DiveFigure.MaxDepth, DiveFigure.WaterTemp, DiveFigure.Visibility).all(dive::offers))
            }
        }
        form {
            addTank(CommonTank.AL80, "200", "60")
            write(DiveFigure.BottomTime, "20")
            val held = pick(ActivityType(Sport.DIVE, SubSport.APNEA)).dive
            assertTrue(held.offersTanks && held.offers(DiveFigure.BottomTime), "what it holds stays in reach")
            assertTrue(write(DiveFigure.BottomTime, "").dive.offers(DiveFigure.BottomTime), "the field stays while it's cleared")
        }
    }

    @Test
    fun aTemperatureTypedBeforeTheSportIsTheWaters() =
        form(type = ActivityType(Sport.RUN)) {
            minutes("30")
            write("26") { fields.temperature }
            write("5") { fields.elevationGain }
            val dive = pick(scuba)
            assertFalse(dive.fields.offers(EntryFigure.Temperature))
            assertFalse(dive.fields.offers(EntryFigure.Distance))
            assertTrue(dive.fields.offers(EntryFigure.ElevationGain), "one typed stays")
            assertEquals("26", dive.dive.waterTemp.text.text.toString())
            assertEquals(260, dive.typedDive().minTemperature)
            write(DiveFigure.MaxDepth, "18")
            val back = pick(ActivityType(Sport.RUN))
            assertEquals(EntryFigure.entries, back.fields.figures)
            assertEquals(26.0, back.draft().avgTemperatureCelsius)
            assertNull(back.draft().dive, "a run keeps no depth")
            assertEquals("18", pick(scuba).dive.maxDepth.text.text.toString())
        }

    @Test
    fun anOlderDivesTemperatureIsShownAndLeftAlone() {
        val older = saved(null).copy(avgTemperature = 240)
        form(older) {
            assertEquals("24", settled().dive.waterTemp.text.text.toString())
            assertNull(settled().change)
            val changed = write(DiveFigure.WaterTemp, "25")
            assertEquals(FiguresChange(dive = DiveChange(minTemperature = FigureEdit(250))), changed.change)
            assertTrue(changed.editor.diveChanged && !changed.editor.figuresChanged, "it's the Dive strip's")
            val saved = older.withFigures(changed.change)
            assertEquals(250L to null, saved.dive?.minTemperature to saved.avgTemperature)
        }
        form(saved(ActivityDive(minTemperature = 210)).copy(avgTemperature = 240)) {
            assertEquals("21", settled().dive.waterTemp.text.text.toString())
            assertNull(settled().change)
        }
    }

    @Test
    fun aFigurePutBackIsNoChange() =
        form(saved(ActivityDive(maxDepth = 3_000, waterType = WaterType.SALT, tanks = listOf(al80)))) {
            write(DiveFigure.MaxDepth, "31")
            assertTrue(after(DiveEvent.WaterPicked(WaterType.FRESH)).editor.diveChanged)
            write(DiveFigure.MaxDepth, "30")
            after(DiveEvent.WaterPicked(WaterType.SALT), DiveEvent.OpenTank(0))
            write("90") { sheet.end }
            assertTrue(after(DiveEvent.Confirm).editor.diveChanged)
            after(DiveEvent.OpenTank(0))
            write("60") { sheet.end }
            val back = after(DiveEvent.Confirm)
            assertFalse(back.editor.diveChanged)
            assertNull(back.change)
        }
}
