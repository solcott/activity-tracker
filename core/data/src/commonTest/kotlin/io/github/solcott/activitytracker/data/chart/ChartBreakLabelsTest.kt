package io.github.solcott.activitytracker.data.chart

import kotlin.test.Test
import kotlin.test.assertEquals

class ChartBreakLabelsTest {
    private val gap = 8f

    private fun place(vararg bands: Pair<Float, Float>, width: Float = 60f) =
        ChartBreakLabels.place(List(bands.size) { width }, bands.map { PixelSpan(it.first, it.second) }, gap).map { it.first..it.last }

    @Test
    fun separateBandsKeepTheirOwnLabels() {
        assertEquals(listOf(0..0, 1..1), place(0f to 100f, 300f to 400f))
    }

    @Test
    fun ownLabelsSitOverTheirBands() {
        val label = ChartBreakLabels.place(listOf(60f), listOf(PixelSpan(100f, 200f)), gap).single()
        assertEquals(150f, label.centre)
        assertEquals(120f, label.left)
    }

    @Test
    fun touchingBandsWhoseLabelsFitKeepThemApart() {
        assertEquals(listOf(0..0, 1..1), place(0f to 100f, 100f to 200f))
    }

    @Test
    fun touchingBandsTooNarrowForTheirLabelsShareOne() {
        val labels = ChartBreakLabels.place(listOf(60f, 60f), listOf(PixelSpan(0f, 20f), PixelSpan(20f, 40f)), gap)
        assertEquals(listOf(0..1), labels.map { it.first..it.last })
        assertEquals(20f, labels.single().centre)
        assertEquals(2, labels.single().count)
    }

    @Test
    fun aChainOfThreeClustersUnderOneLabel() {
        assertEquals(listOf(0..2), place(0f to 10f, 40f to 50f, 80f to 90f))
    }

    @Test
    fun aClusterJoinsTheOneBeforeWhenItGrowsTooClose() {
        // The first two stand apart until the cluster of the next two, wider, reaches the first's label.
        val labels =
            ChartBreakLabels.place(
                listOf(40f, 40f, 40f),
                listOf(PixelSpan(0f, 50f), PixelSpan(80f, 82f), PixelSpan(84f, 86f)),
                gap,
                clusterWidth = { _, _ -> 120f },
            )
        assertEquals(listOf(0..2), labels.map { it.first..it.last })
    }

    @Test
    fun aNarrowBandBesideWideOnesJoinsTheOneItReaches() {
        // A wide band, a narrow one just after it whose label would spill over it, then another wide band well clear.
        assertEquals(listOf(0..1, 2..2), place(0f to 200f, 204f to 210f, 400f to 600f))
    }

    @Test
    fun anIsolatedNarrowBandKeepsItsLabel() {
        assertEquals(listOf(0..0, 1..1), place(0f to 200f, 400f to 404f))
    }
}
