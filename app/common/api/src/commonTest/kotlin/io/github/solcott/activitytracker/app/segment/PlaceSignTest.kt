package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.StatusKind
import io.github.solcott.activitytracker.app.ui.StatusMark
import io.github.solcott.activitytracker.lexicon.app.SegmentStatus
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailSurface
import io.github.solcott.activitytracker.lexicon.app.TrailSurfaces
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf

/** Which sign a place takes (ui/card-pages): by browse's surface classes, with an unknown road paved. */
class PlaceSignTest {
    private fun surface(paved: Int): TrailAttributes =
        TrailAttributes(
            surfaces =
                listOfNotNull(
                    TrailSurface(TrailSurfaces.PAVED, percent = paved).takeIf { paved > 0 },
                    TrailSurface(TrailSurfaces.GRAVEL, percent = 100 - paved).takeIf { paved < 100 },
                ),
        )

    @Test
    fun aDirtTrailTakesTheTrailSign() {
        assertEquals(PlaceSignLook.Trail, PlaceSignLook.of(surface(paved = 0), road = false))
    }

    @Test
    fun aMixedTrailTakesTheTrailSign() {
        assertEquals(PlaceSignLook.Trail, PlaceSignLook.of(surface(paved = 70), road = false))
    }

    @Test
    fun aTrailOfUnknownSurfaceTakesTheTrailSign() {
        assertEquals(PlaceSignLook.Trail, PlaceSignLook.of(null, road = false))
    }

    @Test
    fun aPavedTrailTakesThePavedSign() {
        assertEquals(PlaceSignLook.Paved, PlaceSignLook.of(surface(paved = 95), road = false))
    }

    @Test
    fun aRoadOfUnknownSurfaceTakesThePavedSign() {
        assertEquals(PlaceSignLook.Paved, PlaceSignLook.of(null, road = true))
    }

    @Test
    fun aDirtRoadTakesTheTrailSign() {
        assertEquals(PlaceSignLook.Trail, PlaceSignLook.of(surface(paved = 0), road = true))
    }

    @Test
    fun aDiveSignShowsTheFlagAndNoRatingOrCentreLine() {
        val sign =
            PlaceSign(
                PlaceSignLook.Dive,
                AppText.named("dive_site_kind"),
                "Blue Hole",
                ratings = persistentListOf(SignRating(TrailRating.EASY)),
            )
        assertTrue(sign.showsFlag)
        assertFalse(sign.showsRatings)
        assertFalse(sign.showsCentreLine)
    }

    @Test
    fun onlyThePavedSignDrawsTheCentreLine() {
        val name = AppText.written("x")
        assertTrue(PlaceSign(PlaceSignLook.Paved, name, "Wasatch Boulevard").showsCentreLine)
        assertFalse(PlaceSign(PlaceSignLook.Trail, name, "Ann's").showsCentreLine)
    }

    @Test
    fun anActivePlaceHasNoBadge() {
        assertNull(PlaceSign.statusMark(null))
        assertNull(PlaceSign.statusMark(SegmentStatus.ACTIVE))
        assertEquals(StatusKind.Proposed, PlaceSign.statusMark(SegmentStatus.PROPOSED)?.kind)
        assertEquals(StatusKind.Duplicate, PlaceSign.statusMark(SegmentStatus.DUPLICATE)?.kind)
        assertEquals(StatusKind.Archived, PlaceSign.statusMark(SegmentStatus.ARCHIVED)?.kind)
        assertEquals(StatusKind.Closed, StatusMark.trail(closed = true).kind)
    }
}
