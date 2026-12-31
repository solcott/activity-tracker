package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.boards.RankBoardTexts
import io.github.solcott.activitytracker.app.fixtures.fakeEffort
import io.github.solcott.activitytracker.app.fixtures.fakeLeaderboardEntry
import io.github.solcott.activitytracker.app.fixtures.fakeMayorEntry
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.BoardPeriod
import io.github.solcott.activitytracker.lexicon.app.SegmentBoard
import io.github.solcott.activitytracker.lexicon.app.SegmentViewerState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Every string the segment boards' and starred list's texts choose exists, and an entry reads as the boards show it
 * (dev/shared-display-text): `SharedTextNamesTest` can't see a feature's contracts.
 */
class SegmentBoardTextNamesTest {
    @Test
    fun everyNameTheSegmentBoardsChooseHasItsString() {
        val choices =
            BoardPeriod.all.map { SegmentBoardTexts.period(it, BoardPeriod.ALL_TIME) } +
                listOfNotNull(SegmentBoardTexts.type("ride", listOf("ride", SegmentBoard.E_BIKE))) +
                LeaderboardBracketTexts.ageGroup(null) +
                UnitSystem.entries.map { LeaderboardBracketTexts.weightClass(null, it) } +
                LeaderboardBracketTexts.gender(null) +
                listOf(false, true).map(RankBoardTexts::raceEfforts)
        val texts =
            choices.flatMap { choice -> choice.options.map { it.label } } +
                SegmentBoardTexts.mayorsExplained +
                SegmentBoardTexts.reached(fakeMayorEntry(rank = 1)) +
                SegmentBoardTexts.reached(fakeMayorEntry(rank = 2)) +
                SegmentBoardTexts.efforts(fakeMayorEntry()) +
                SegmentBoardTexts.effortDay(fakeLeaderboardEntry()) +
                listOfNotNull(SegmentBoardTexts.raceMark(fakeLeaderboardEntry().copy(race = true))) +
                UnitSystem.entries.map { StarredSegmentsTexts.summary(SegmentSamples.segment, it) } +
                StarredSegmentsSamples.variants.getValue("bests").segments.items.mapNotNull {
                    StarredSegmentsTexts.bestLabel(it.segment!!)
                } +
                StarredSegmentsTexts.bestLabel(SegmentSamples.segment)!! +
                AppText.named("starred_segment_best") +
                StarredSegmentsTexts.unstar(SegmentSamples.segment) +
                StarredSegmentsTexts.unstar(null) +
                StarredSegmentsTexts.summary(SegmentSamples.lift.content.data!!, UnitSystem.Metric)
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    @Test
    fun anEntryReadsItsDayAndTime() {
        val entry = fakeLeaderboardEntry(rank = 4, elapsed = 230)
        assertEquals(DateText.isoDate(entry.effort.startedOn), SegmentBoardTexts.effortDay(entry))
        assertEquals(AppText.written("3:50"), SegmentBoardTexts.time(entry))
        val state = SegmentLeaderboardState("Ridge")
        assertTrue(state.accents(fakeLeaderboardEntry(rank = 3)))
        assertFalse(state.accents(entry))
        val mayors = SegmentMayorsState("Ridge")
        assertTrue(mayors.accents(fakeMayorEntry(rank = 1)))
        assertFalse(mayors.accents(fakeMayorEntry(rank = 2)))
        assertTrue(mayors.crowned(fakeMayorEntry(rank = 1)))
        assertFalse(mayors.crowned(fakeMayorEntry(rank = 2)))
    }

    @Test
    fun theMayorsLineSaysMayorAndTheRestSayReached() {
        val mayor = fakeMayorEntry(rank = 1).copy(reachedOn = "2026-11-03")
        assertEquals(AppText.named("mayors_reached_mayor", DateText.isoDate("2026-11-03")), SegmentBoardTexts.reached(mayor))
        val second = fakeMayorEntry(rank = 2).copy(reachedOn = "2026-11-09")
        assertEquals(AppText.named("mayors_reached", DateText.isoDate("2026-11-09")), SegmentBoardTexts.reached(second))
    }

    @Test
    fun aStarredSegmentReadsItsLengthAndType() {
        assertEquals(
            AppText.dotted(
                StatText.distance(SegmentSamples.segment.distanceMeters.toDouble(), UnitSystem.Metric),
                SegmentTexts.type(SegmentSamples.segment.record.sport, null),
            ),
            StarredSegmentsTexts.summary(SegmentSamples.segment, UnitSystem.Metric),
        )
    }

    @Test
    fun aStarredRowReadsWhatItIsOverItsLength() {
        val segment = SegmentSamples.segment
        assertEquals(SegmentPageTexts.heading(segment), StarredSegmentsTexts.line(segment))
        assertEquals(
            StatText.distance(segment.distanceMeters.toDouble(), UnitSystem.Metric),
            StarredSegmentsTexts.length(segment, UnitSystem.Metric),
        )
    }

    @Test
    fun aStarredRowReadsTheAthletesOwnBest() {
        fun read(sample: String) =
            StarredSegmentsSamples.variants
                .getValue(sample)
                .segments
                .items
                .mapNotNull { it.segment }
                .associate { segment ->
                    segment.record.name to (StarredSegmentsTexts.best(segment) to StarredSegmentsTexts.bestLabel(segment))
                }
        val best = AppText.named("starred_segment_best")
        val none = null to AppText.named("starred_segment_no_time")
        val ratings = read("ratings")
        assertEquals(AppText.written("4:05") to best, ratings["Ridge Trail"])
        assertEquals(AppText.written("1:02:45") to best, ratings["Mount Sanitas to Lion's Lair Full Traverse"])
        assertEquals(none, ratings["Clark's Loop"])
        val bests = read("bests")
        assertEquals(AppText.written("56.2") to AppText.named("starred_segment_best_lap"), bests["Boulder Cycle Circuit"])
        assertEquals(null to null, bests["Valley Velodrome"], "nobody is ranked on a short track")
        assertEquals(null to null, read("unavailable")["Summit Express"], "a lift")
        // The fastest session on a track may have no counted lap, so the AppView doesn't mark it.
        val unmarked = SegmentSamples.segment.copy(viewer = SegmentViewerState(best = fakeEffort(best = null)))
        assertEquals(none, StarredSegmentsTexts.best(unmarked) to StarredSegmentsTexts.bestLabel(unmarked))
        assertEquals(StatText.distance(1_000.0, UnitSystem.Metric), StarredSegmentsTexts.length(SegmentSamples.segment, UnitSystem.Metric))
    }

    @Test
    fun theEnlargedMapShowsTheFirstThreeFiguresAndOnlyLengthWithoutElevation() {
        val flat = SegmentSamples.segment.copy(elevationGain = null, elevationLoss = null)
        val content = SegmentMapContent(null, "Flat", null, segment = flat)
        assertEquals(listOf(AppText.named("segment_figure_distance")), content.figures(UnitSystem.Metric).map { it.label })
        val climbing = SegmentMapContent(null, "Hill", null, segment = SegmentSamples.segment.copy(elevationGain = 120, elevationLoss = 5))
        assertEquals(
            listOf("segment_figure_distance", "segment_figure_gain", "segment_figure_avg_grade").map(AppText::named),
            climbing.figures(UnitSystem.Metric).map { it.label },
        )
        assertEquals(emptyList(), SegmentMapContent(null, "Line only", null).figures(UnitSystem.Metric))
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
