package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentRecord
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The signs heading the Segment and Trail pages (segments/segment-page, segments/path-page, ui/card-pages). */
class PlaceSignsTest {
    private val units = UnitSystem.Metric

    @Test
    fun anActiveSegmentSignsItsKindNameAndFiguresWithNoBadge() {
        val sign = assertNotNull(SegmentSamples.loaded.sign(units))
        val segment = assertNotNull(SegmentSamples.loaded.segment)
        assertEquals(segment.currentName, sign.name)
        assertNull(sign.status)
        assertEquals(SegmentSamples.loaded.figures(units).map { it.label }, sign.figures.map { it.label })
        assertTrue(sign.figures.size <= PlaceSign.MAX_FIGURES)
    }

    @Test
    fun aSegmentOfAWhitewaterSectionTakesTheSectionsClassSign() {
        val rapid = RiverSamples.segments[2]
        val sign = assertNotNull(SegmentState(content = ContentStates.loaded(rapid)).sign(units))
        assertEquals(PlaceSignLook.River, sign.look)
        assertTrue(sign.showsRiverTile)
        assertEquals(RiverTexts.signClass(rapid.trail), sign.riverClass)
        assertNotNull(sign.riverClass)
        assertTrue(sign.ratings.isEmpty())
    }

    @Test
    fun anUnratedSegmentReadsItsKindAloneWithNoRatingTile() {
        val segment = fakeSegment()
        val sign = assertNotNull(SegmentState(content = ContentStates.loaded(segment)).sign(units))
        assertEquals(SegmentTexts.type(segment.record.sport, segment.record.kind), sign.kicker)
        assertTrue(sign.ratings.isEmpty())
    }

    @Test
    fun aSkiLiftReadsSkiLift() {
        val lift = fakeSegment(record = fakeSegmentRecord(sport = SegmentSportGroup.ALPINE, kind = SegmentKind.LIFT))
        val sign = assertNotNull(SegmentState(content = ContentStates.loaded(lift)).sign(units))
        assertEquals(SegmentTexts.type(SegmentSportGroup.ALPINE, SegmentKind.LIFT), sign.kicker)
    }

    @Test
    fun annsSignsTrailWithItsLengthAndSegments() {
        val sign = assertNotNull(PathSamples.loaded.sign(units))
        assertEquals(PlaceSignLook.Trail, sign.look)
        assertEquals("Ann's", sign.name)
        assertEquals(
            listOf(AppText.named("path_figure_length"), AppText.named("path_figure_segments")),
            sign.figures.map { it.label },
        )
    }

    @Test
    fun aRoadOfUnknownSurfaceTakesThePavedSign() {
        val sign = assertNotNull(PathSamples.pavedRoad.sign(units))
        assertEquals(PlaceSignLook.Paved, sign.look)
        assertTrue(sign.showsCentreLine)
        assertEquals(AppText.named("path_kind_road"), (sign.kicker as? AppText.Named)?.args?.firstOrNull() ?: sign.kicker)
    }

    @Test
    fun aClosedSegmentAddsTheClosedFigure() {
        val sign = assertNotNull(PathSamples.conditions.sign(units))
        assertEquals(AppText.named("path_figure_closed"), sign.figures.last().label)
        assertTrue(assertNotNull(PathSamples.loaded.sign(units)).figures.none { it.label == AppText.named("path_figure_closed") })
    }

    @Test
    fun everySignTextHasAString() {
        val texts =
            listOfNotNull(SegmentSamples.loaded.sign(units), PathSamples.loaded.sign(units), PathSamples.conditions.sign(units)).flatMap {
                sign ->
                listOfNotNull(sign.kicker, sign.status?.text) + sign.figures.flatMap { listOf(it.label, it.value) }
            }
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names) + listOfNotNull(text.fallback).flatMap(::names)
            else -> emptyList()
        }
}
