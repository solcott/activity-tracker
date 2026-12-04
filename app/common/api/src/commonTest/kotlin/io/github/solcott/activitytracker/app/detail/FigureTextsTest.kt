package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.AppText.Companion.named
import io.github.solcott.activitytracker.app.text.AppText.Companion.whole
import io.github.solcott.activitytracker.app.text.AppText.Companion.written
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone

/** The activity page's figures as both UIs read them (feed/activity-page-layout, dev/shared-display-text). */
class FigureTextsTest {
    private val now = Instant.parse("2026-06-01T18:00:00Z")

    private fun value(value: FigureValue, units: UnitSystem = UnitSystem.Metric) = FigureTexts.value(value, units, now, TimeZone.UTC)

    @Test
    fun aDistanceReadsInTheViewersUnits() {
        assertEquals(named("unit_distance_mi", written("7.83")), value(FigureValue.Distance(12_600.0), UnitSystem.Imperial))
    }

    @Test
    fun aDivesGasesReadInOrder() {
        val gases = FigureValue.Gases(persistentListOf(GasMix(21, 0), GasMix(50, 0)), closedCircuit = false)
        assertEquals(named("text_arrow_pair", named("dive_gas_air"), named("dive_gas_nitrox", written("50"))), value(gases))
    }

    @Test
    fun aPaceIsTheTimeAKilometerTakes() {
        // 3.2 m/s is 5:12.5 /km, rounded once as the chart rounds it.
        assertEquals(named("unit_pace_per_km", written("5:13")), value(FigureValue.Pace(3_200, swim = false)))
    }

    @Test
    fun aStreamValueReadsInItsUnit() {
        assertEquals(named("unit_speed_kmh", written("36.0")), value(FigureValue.Stream(StreamKind.Speed, 10_000.0)))
    }

    @Test
    fun aSensorIsItsKindThenItsMakeAndModel() {
        assertEquals(AppText.dotted(LabelText.sensorType("power"), written("SRAM Red")), LabelText.sensor("power", "SRAM", "Red"))
        assertEquals(LabelText.sensorType("power"), LabelText.sensor("power", null, null))
    }

    @Test
    fun staminaJoinsItsRangeAndMinimum() {
        assertEquals(
            AppText.dotted(named("page_stamina_range", written("100"), written("70")), named("page_stamina_min", written("48"))),
            value(FigureValue.Stamina(100, 70, 48)),
        )
    }

    @Test
    fun labelsNameEveryFigure() {
        FigureKey.entries
            .filterNot { it in setOf(FigureKey.StreamAverage, FigureKey.LeftRight) }
            .forEach { key -> FigureTexts.label(Figure(key, FigureValue.Missing)) }
        assertEquals(
            named("page_best_power", written("20")),
            FigureTexts.label(Figure(FigureKey.BestPower, FigureValue.Missing, index = 20)),
        )
    }

    @Test
    fun aPaceCardIsTitledPace() {
        val card = MetricCard(DetailSection.Speed, persistentListOf(), pace = PaceKind.Distance)
        assertEquals(named("chart_pace"), FigureTexts.cardTitle(card))
        assertEquals(named("chart_speed"), FigureTexts.cardTitle(card.copy(pace = null)))
    }

    @Test
    fun heroColumnsKeepAShortPageOnOneRow() {
        assertEquals(1, FigureTexts.heroColumns(0, narrow = false))
        assertEquals(1, FigureTexts.heroColumns(1, narrow = true))
        assertEquals(3, FigureTexts.heroColumns(3, narrow = true))
    }

    @Test
    fun heroColumnsSetFourTwoByTwo() {
        assertEquals(2, FigureTexts.heroColumns(4, narrow = false))
        assertEquals(2, FigureTexts.heroColumns(4, narrow = true))
    }

    @Test
    fun heroColumnsSetMoreThreeToARowUnlessNarrow() {
        assertEquals(3, FigureTexts.heroColumns(5, narrow = false))
        assertEquals(3, FigureTexts.heroColumns(9, narrow = false))
        assertEquals(2, FigureTexts.heroColumns(5, narrow = true))
    }

    @Test
    fun aCardReadsAsItsTitleThenTwoHeadlineFigures() {
        val card =
            MetricCard(
                DetailSection.HeartRate,
                persistentListOf(
                    Figure(FigureKey.Avg, FigureValue.Count(142)),
                    Figure(FigureKey.Max, FigureValue.Count(171)),
                    Figure(FigureKey.Min, FigureValue.Count(90)),
                ),
            )
        assertEquals(
            named(
                "text_list_pair",
                named("text_list_pair", named("chart_heart_rate"), named("text_space_pair", named("page_average"), whole(142))),
                named("text_space_pair", named("page_maximum"), whole(171)),
            ),
            FigureTexts.cardSpoken(card, UnitSystem.Metric, now, TimeZone.UTC),
        )
        assertEquals(
            named("chart_heart_rate"),
            FigureTexts.cardSpoken(card.copy(headline = persistentListOf()), UnitSystem.Metric, now, TimeZone.UTC),
        )
    }
}
