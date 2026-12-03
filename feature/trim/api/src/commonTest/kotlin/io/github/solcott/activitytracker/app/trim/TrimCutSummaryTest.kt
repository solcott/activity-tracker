package io.github.solcott.activitytracker.app.trim

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.activity.trim.TrimTotals
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf

class TrimCutSummaryTest {
    private val units = UnitSystem.Metric

    private fun editor(from: Int, to: Int, toMeters: Double = 29_140.0, efforts: List<TrimEffort> = emptyList()) =
        TrimEditor(
            elapsed = 5_000,
            from = from,
            to = to,
            byDistance = false,
            offersDistance = true,
            manual = false,
            startedAtEpochSeconds = 1_790_000_000,
            utcOffsetMinutes = -240,
            fromMeters = 0.0,
            toMeters = toMeters,
            totalMeters = 32_400.0,
            sport = "ride",
            before = TrimTotals(32_400.0, 4_000, 5_000, 600.0),
            after = TrimTotals(toMeters, 3_800, (to - from).toLong(), 590.0),
            profile = null,
            polyline = null,
            kept = null,
            efforts = persistentListOf(*efforts.toTypedArray()),
        )

    @Test
    fun nothingCut() = assertEquals(AppText.named("trim_cut_none"), TrimTexts.cutSummary(editor(0, 5_000, toMeters = 32_400.0), units))

    @Test
    fun aCutThatRemovesAnEffort() {
        val cut = editor(from = 360, to = 4_640, efforts = listOf(TrimEffort("Hollow Rd climb", 4_500, 4_800)))
        assertEquals(
            AppText.named(
                "trim_cut_summary_with",
                AppText.named("trim_cut_summary_distance", AppText.written("12:00"), StatText.distance(3_260.0, units)),
                AppText.named("trim_cut_summary_effort", AppText.written("Hollow Rd climb")),
            ),
            TrimTexts.cutSummary(cut, units),
        )
        assertEquals(
            AppText.named("trim_before_after", StatText.distance(32_400.0, units), StatText.distance(29_140.0, units)),
            TrimTexts.beforeAfter(cut, units),
        )
    }

    @Test
    fun aCutKeepingEveryEffortNamesNone() {
        val cut = editor(from = 0, to = 4_640, efforts = listOf(TrimEffort("Hollow Rd climb", 100, 400)))
        assertEquals(
            AppText.named("trim_cut_summary_distance", AppText.written("6:00"), StatText.distance(3_260.0, units)),
            TrimTexts.cutSummary(cut, units),
        )
    }
}
