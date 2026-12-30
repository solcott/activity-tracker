package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveRecorded
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTankRecorded
import io.github.solcott.activitytracker.lexicon.app.TypedDiveFigure
import io.github.solcott.activitytracker.lexicon.app.TypedTankFigure
import io.github.solcott.activitytracker.lexicon.app.WaterType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** What an edit of a recorded dive does to it (feed/dive-editor): nothing its computer measured is lost, and all of it can come back. */
class RecordedDiveChangeTest {
    private val air = ActivityDiveGas(21, helium = 0)
    private val ean32 = ActivityDiveGas(32, helium = 0)
    private val ean50 = ActivityDiveGas(50, helium = 0)

    /** One transmitter, everything recorded. */
    private val back = ActivityDiveTank(startPressure = 200_000, endPressure = 60_000, volume = 11_100, volumeUsed = 1_500_000)
    private val full =
        ActivityDive(
            maxDepth = 3020,
            avgDepth = 1450,
            minTemperature = 260,
            visibility = 0,
            diveNumber = 14,
            waterType = WaterType.SALT,
            gases = listOf(air),
            tanks = listOf(back),
            rmv = 12_345,
            sac = 1100,
            otu = 9,
            site = "Blue Hole",
        )

    /** No transmitter, and no water. */
    private val plain = ActivityDive(maxDepth = 3020, avgDepth = 1450, gases = listOf(air))

    private fun ActivityDive?.after(change: DiveChange, all: Set<String> = TypedDiveFigure.all.toSet()) =
        corrected(change, all, SECONDS).dive

    private fun ActivityDive?.tanks(place: TankPlace, edit: TankEdit) =
        after(DiveChange(recordedTanks = RecordedTanksChange.of(this).with(place, edit)))

    private fun ActivityDive.adding(vararg tanks: ActivityDiveTank) =
        after(DiveChange(recordedTanks = RecordedTanksChange.of(this).copy(added = tanks.toList())))

    private val first = TankPlace(tank = 0)

    @Test
    fun filledInFiguresAreMarkedAndClearAgain() {
        val change = DiveChange(minTemperature = FigureEdit(250), visibility = FigureEdit(2500), waterType = TokenEdit(WaterType.FRESH))
        val filled = plain.after(change)
        assertEquals(
            plain.copy(
                minTemperature = 250,
                visibility = 2500,
                waterType = WaterType.FRESH,
                typedFigures = TypedDiveFigure.all.filter { it in setOf("visibility", "minTemperature", "waterType") },
            ),
            filled,
        )
        assertEquals(filled, filled.after(change), "sent twice")
        val none = FigureEdit(null)
        assertEquals(plain, filled.after(DiveChange(minTemperature = none, visibility = none, waterType = TokenEdit())))
    }

    @Test
    fun aCorrectedNumberKeepsTheFirstRecordedOne() {
        val once = full.after(DiveChange(diveNumber = FigureEdit(212)))
        assertEquals(ActivityDiveRecorded(diveNumber = 14), once?.recorded)
        assertEquals(listOf(TypedDiveFigure.DIVE_NUMBER), once?.typedFigures)
        val twice = once.after(DiveChange(diveNumber = FigureEdit(213)))
        assertEquals(listOf<Any?>(213, 14), listOf(twice?.diveNumber, twice?.recorded?.diveNumber))
        assertEquals(full, twice.after(DiveChange(diveNumber = FigureEdit(null))), "restored")
        assertEquals(full, twice.after(DiveChange(diveNumber = FigureEdit(14))), "typed again")
    }

    @Test
    fun aRecordedNothingComesBackAsItWas() {
        val seen = full.after(DiveChange(visibility = FigureEdit(2500)))
        assertEquals(ActivityDiveRecorded(visibility = 0), seen?.recorded)
        assertEquals(full, seen.after(DiveChange(visibility = FigureEdit(null))))
    }

    @Test
    fun whatIsNotOfferedStays() {
        val change = DiveChange(minTemperature = FigureEdit(1), waterType = TokenEdit(WaterType.FRESH), maxDepth = FigureEdit(1))
        assertEquals(full, full.after(change, setOf(TypedDiveFigure.VISIBILITY, TypedDiveFigure.DIVE_NUMBER)))
    }

    @Test
    fun aCorrectedGasReplacesTheRecordedOneAndRestores() {
        val nitrox = full.tanks(first, TankEdit(gas = GasEdit(ean32)))
        assertEquals(listOf(ean32), nitrox?.gases)
        assertEquals(listOf(air), nitrox?.recorded?.gases)
        assertEquals(listOf(TypedDiveFigure.GASES), nitrox?.typedFigures)
        assertEquals(12_345, nitrox?.rmv, "the computer's own air use stays")
        assertEquals(9, nitrox?.otu)
        assertEquals(1100, nitrox?.sac)
        assertEquals(1_500_000, nitrox?.tanks?.single()?.volumeUsed)
        assertEquals(full, nitrox.tanks(first, TankEdit(gas = GasEdit())))
        assertEquals(full, nitrox.tanks(first, TankEdit(gas = GasEdit(air))))
    }

    @Test
    fun aCorrectedSizeWorksOutTheAirUseAndRestoresTheComputers() {
        val twelve = full.tanks(first, TankEdit(volume = FigureEdit(12_000)))
        val tank = twelve?.tanks?.single()
        assertEquals(ActivityDiveTankRecorded(volume = 11_100, volumeUsed = 1_500_000), tank?.recorded)
        assertNull(tank?.volumeUsed)
        assertEquals(DiveTanks.airUse(listOf(back.copy(volume = 12_000)), 1450, SECONDS), twelve?.rmv)
        assertEquals(12_345, twelve?.recorded?.rmv)
        assertEquals(1100, twelve?.sac)
        assertEquals(full, twelve.tanks(first, TankEdit(volume = FigureEdit(11_100))))
        assertEquals(full, twelve.tanks(first, TankEdit(volume = FigureEdit(null))))
    }

    @Test
    fun aRecordedPressureStaysAndAMissingOneIsFilledIn() {
        val half = full.copy(tanks = listOf(back.copy(endPressure = null)), rmv = null)
        val edit = TankEdit(startPressure = FigureEdit(1), endPressure = FigureEdit(60_000))
        val filled = half.tanks(first, edit)
        val tank = filled?.tanks?.single()
        assertEquals(listOf(200_000L, 60_000L), listOf(tank?.startPressure, tank?.endPressure))
        assertEquals(listOf(TypedTankFigure.END_PRESSURE), tank?.typedFigures)
        assertEquals(DiveTanks.airUse(listOf(back), 1450, SECONDS), filled?.rmv)
        assertTrue(TypedDiveFigure.RMV in filled?.typedFigures.orEmpty())
        assertEquals(half, filled.tanks(first, TankEdit(endPressure = FigureEdit(null))))
    }

    @Test
    fun aGasWithNoTankIsGivenOne() {
        val place = TankPlace(gas = air)
        val edit =
            TankEdit(
                gas = GasEdit(ean32),
                volume = FigureEdit(11_100),
                startPressure = FigureEdit(200_000),
                endPressure = FigureEdit(60_000),
            )
        val given = plain.tanks(place, edit)
        val tank = given?.tanks?.single()
        assertEquals(listOf(TypedTankFigure.TANK), tank?.typedFigures)
        assertEquals(ActivityDiveTankRecorded(gas = air), tank?.recorded)
        assertEquals(listOf(ean32), given?.gases)
        assertEquals(DiveTanks.airUse(listOf(back), 1450, SECONDS), given?.rmv)
        assertEquals(1, DiveCorrections.rows(given).size)
        assertEquals(given, given.tanks(place, edit), "sent twice")
        val none = FigureEdit(null)
        assertEquals(plain, given.tanks(place, TankEdit(GasEdit(), none, none, none)), "emptied again")
    }

    @Test
    fun aGasNobodyGaveATankKeepsAirUseOut() {
        val two = plain.copy(gases = listOf(air, ean50))
        val edit = TankEdit(volume = FigureEdit(11_100), startPressure = FigureEdit(200_000), endPressure = FigureEdit(60_000))
        assertNull(two.tanks(TankPlace(gas = air), edit)?.rmv)
        assertNull(plain.copy(closedCircuit = true).tanks(TankPlace(gas = air), edit)?.rmv)
    }

    @Test
    fun twoGasesCorrectedIntoOneAreListedOnce() {
        val two = plain.copy(gases = listOf(air, ean50))
        val once = two.tanks(TankPlace(gas = air), TankEdit(gas = GasEdit(ean32)))
        val both = once.tanks(TankPlace(gas = ean50), TankEdit(gas = GasEdit(ean32)))
        assertEquals(listOf(ean32), both?.gases)
        assertEquals(listOf(air, ean50), both?.recorded?.gases)
        val back = both.tanks(TankPlace(gas = air), TankEdit(gas = GasEdit()))
        assertEquals(two, back.tanks(TankPlace(gas = ean50), TankEdit(gas = GasEdit())))
    }

    @Test
    fun addedTanksFollowTheRecordedOnesUpToEight() {
        val pony = ActivityDiveTank(gas = ean50, volume = 5_700)
        val added = full.adding(pony)
        assertEquals(back, added?.tanks?.first())
        assertEquals(pony.copy(typedFigures = listOf(TypedTankFigure.TANK)), added?.tanks?.last())
        assertEquals(listOf(air, ean50), added?.gases)
        assertEquals(12_345, added?.rmv, "it measured the breathing")
        assertEquals(full, added?.adding())
        assertEquals(ActivityDive.MAX_TANKS, full.adding(*Array(9) { pony })?.tanks?.size)
    }

    @Test
    fun otherTanksRecordedSinceLeaveTheTanksAlone() {
        val change =
            DiveChange(
                visibility = FigureEdit(2500),
                recordedTanks = RecordedTanksChange.of(full).with(first, TankEdit(gas = GasEdit(ean32))),
            )
        val since = full.copy(tanks = listOf(back.copy(endPressure = 50_000)))
        val result = since.corrected(change, TypedDiveFigure.all.toSet(), SECONDS)
        assertTrue(result.tanksKept)
        assertEquals(since.tanks, result.dive?.tanks)
        assertEquals(2500, result.dive?.visibility)
    }

    @Test
    fun whatAnotherVersionKeptIsLeftAsItIs() {
        val theirs = JsonObject(mapOf("later" to JsonPrimitive(7)))
        val stored =
            full.copy(
                typedFigures = listOf("later"),
                recorded = ActivityDiveRecorded(unknownFields = theirs),
                tanks = listOf(back.copy(typedFigures = listOf("later"), recorded = ActivityDiveTankRecorded(unknownFields = theirs))),
            )
        val number = stored.after(DiveChange(diveNumber = FigureEdit(212)))
        assertEquals(ActivityDiveRecorded(diveNumber = 14, unknownFields = theirs), number?.recorded)
        val mixed = stored.tanks(first, TankEdit(gas = GasEdit(ean32)))?.tanks?.single()
        assertEquals(theirs, mixed?.recorded?.unknownFields)
        assertEquals(listOf(TypedTankFigure.GAS, "later"), mixed?.typedFigures)
    }

    @Test
    fun editsMergeTankByTank() {
        val none = RecordedTanksChange.of(full)
        val both = none.with(first, TankEdit(gas = GasEdit(ean32))).then(none.with(first, TankEdit(volume = FigureEdit(12_000))))
        assertEquals(listOf(PlacedTankEdit(first, TankEdit(GasEdit(ean32), FigureEdit(12_000)))), both.edits)
        val change = DiveChange(recordedTanks = none.with(first, TankEdit(gas = GasEdit(ean32)))).then(DiveChange(recordedTanks = both))
        assertEquals(both, change.recordedTanks)
    }

    private companion object {
        const val SECONDS = 2880L
    }
}
