package io.github.solcott.activitytracker.app.detail

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** How the activity page lays out its cards (feed/activity-page-layout), which the Compose grid and the iOS list both follow. */
class ActivityPageCardsTest {
    private val sections =
        listOf(DetailSection.HeartRate, DetailSection.Power, DetailSection.Speed, DetailSection.Cadence, DetailSection.Elevation)
    private val content = ActivityPageContent(cards = sections.map { MetricCard(it, persistentListOf()) }.toImmutableList())

    private fun layout(columns: Int, vararg open: DetailSection): List<Triple<List<DetailSection>, Boolean, Boolean>> =
        ActivityPageCards.rows(content, columns) { it.section in open }
            .map { row -> Triple(row.cards.map { it.section }, row.open, row.heading) }

    @Test
    fun stripsFillRowsOfTheColumns() =
        assertEquals(
            listOf(
                Triple(listOf(DetailSection.HeartRate, DetailSection.Power), false, false),
                Triple(listOf(DetailSection.Speed, DetailSection.Cadence), false, false),
                Triple(listOf(DetailSection.Elevation), false, false),
            ),
            layout(columns = 2),
        )

    @Test
    fun anOpenCardTakesARowAloneAndMoreChartsHeadsTheFirstStripsAfterIt() =
        assertEquals(
            listOf(
                Triple(listOf(DetailSection.HeartRate), true, false),
                Triple(listOf(DetailSection.Power, DetailSection.Speed), false, true),
                Triple(listOf(DetailSection.Cadence), true, false),
                Triple(listOf(DetailSection.Elevation), false, false),
            ),
            layout(columns = 2, DetailSection.HeartRate, DetailSection.Cadence),
        )

    @Test
    fun stripsBeforeTheFirstOpenCardHaveNoHeading() =
        assertEquals(
            listOf(
                Triple(listOf(DetailSection.HeartRate), false, false),
                Triple(listOf(DetailSection.Power), true, false),
                Triple(listOf(DetailSection.Speed), false, true),
                Triple(listOf(DetailSection.Cadence), false, false),
                Triple(listOf(DetailSection.Elevation), false, false),
            ),
            layout(columns = 1, DetailSection.Power),
        )

    @Test
    fun eachRowIsKeyedByItsFirstCard() =
        assertEquals(
            listOf(PageJump.card(DetailSection.HeartRate), PageJump.card(DetailSection.Speed), PageJump.card(DetailSection.Elevation)),
            ActivityPageCards.rows(content, columns = 2) { false }.map { it.key },
        )
}
