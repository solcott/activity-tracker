package io.github.solcott.activitytracker.app.activitylist

import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CardPreview
import io.github.solcott.activitytracker.lexicon.app.SkiRun
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant

/** feed/feed-cards: what a card shows under its map and photos, by the athlete's choice and what the activity has. */
class CardPreviewsTest {
    private val start = Instant.parse("2026-05-31T07:00:00Z")

    private val base = ActivityRecord(sport = Sport.RUN, startedAt = start, elapsedTime = 3_000, createdAt = start)

    private fun record(sport: String = Sport.RUN, polyline: String? = null, cardPreview: String? = null) =
        base.copy(sport = sport, polyline = polyline, cardPreview = cardPreview)

    @Test
    fun aRouteKeepsItsPreviewUnderTheMap() =
        // The map shows whenever there is one; the splits come under it.
        assertEquals(CardPreview.SPLITS, CardPreviews.shown(record(polyline = "abc").copy(lapSpeeds = listOf(3_000, 3_100))))

    @Test
    fun theFirstPreviewItHasShows() {
        assertEquals(CardPreview.DEPTH, CardPreviews.shown(record(sport = Sport.DIVE).copy(depthProfile = listOf(0, 900, 0))))
        assertEquals(CardPreview.NONE, CardPreviews.shown(record()))
    }

    @Test
    fun theAthletesChoiceWinsWhenTheActivityHasSomethingForIt() {
        val ski =
            record(sport = Sport.SKI, cardPreview = CardPreview.SPLITS)
                .copy(skiRuns = listOf(SkiRun(240, descent = 336)), lapSpeeds = listOf(10_000, 9_000))
        assertEquals(CardPreview.SPLITS, CardPreviews.shown(ski))
        assertEquals(CardPreview.NONE, CardPreviews.shown(ski.copy(cardPreview = CardPreview.NONE)))
    }

    @Test
    fun aSkiDaysRunsComeBeforeTheirLapSpeeds() =
        assertEquals(
            CardPreview.RUNS,
            CardPreviews.shown(
                record(sport = Sport.SKI).copy(skiRuns = listOf(SkiRun(240, descent = 336)), lapSpeeds = listOf(10_000, 10_000)),
            ),
        )

    @Test
    fun aChoiceTheActivityHasNothingForFallsBack() =
        assertEquals(CardPreview.SPLITS, CardPreviews.shown(record(cardPreview = CardPreview.DEPTH).copy(lapSpeeds = listOf(3_000, 3_100))))

    @Test fun aSingleLapIsNoSplits() = assertEquals(emptyList(), CardPreviews.available(record().copy(lapSpeeds = listOf(3_000))))

    @Test
    fun theFormOffersAutomaticThenWhatTheActivityHasThenNone() {
        val options = CardPreviews.options(record().copy(lapSpeeds = listOf(3_000, 3_100)))
        assertEquals(listOf(null, CardPreview.SPLITS, CardPreview.NONE), options.map { it.choice })
    }

    @Test fun withNoPreviewThereIsNothingToChoose() = assertEquals(emptyList(), CardPreviews.options(record()))

    @Test
    fun splitsPlotPaceFastestHighestWithAPointPerLap() {
        val chart = assertNotNull(CardPreviewCharts.splitsChart(record().copy(lapSpeeds = listOf(3_000, 3_500, 3_200)), UnitSystem.Metric))
        // A point per lap, and one more where the last lap ends.
        assertEquals(4, chart.points.size)
        // Pace is plotted negated, so the fastest lap (3.5 m/s) is highest.
        assertEquals(chart.points.maxBy { it.y }, chart.points[1])
        assertEquals(true, chart.steps)
    }

    @Test
    fun depthSpansTheDiveAndFillsAboveTheLine() {
        val chart =
            assertNotNull(
                CardPreviewCharts.depthChart(record(sport = Sport.DIVE).copy(depthProfile = listOf(0, 1_000, 3_000, 0)), UnitSystem.Metric),
            )
        assertEquals(3_000.0, chart.points.last().x)
        assertEquals(-30.0, chart.points.minOf { it.y })
        assertEquals(true, chart.fillAbove)
    }

    @Test
    fun aSkiDayListsItsFirstRunsAndHowManyMore() {
        val ski = record(sport = Sport.SKI).copy(skiRuns = List(5) { SkiRun(100L + it, descent = 400) })
        assertEquals(CardPreviewCharts.SHOWN_RUNS, CardPreviewCharts.runRows(ski, UnitSystem.Metric).size)
        assertNotNull(CardPreviewCharts.moreRuns(ski))
        assertNull(CardPreviewCharts.moreRuns(ski.copy(skiRuns = ski.skiRuns!!.take(3))))
    }
}
