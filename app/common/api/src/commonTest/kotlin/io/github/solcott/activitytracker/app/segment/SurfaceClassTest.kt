package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailSurface
import io.github.solcott.activitytracker.lexicon.app.TrailSurfaces
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SurfaceClassTest {
    private fun paved(percent: Int, rest: String = TrailSurfaces.DIRT) =
        SurfaceClass.of(
            TrailAttributes(
                surfaces =
                    listOfNotNull(
                        TrailSurface(TrailSurfaces.PAVED, percent = percent),
                        TrailSurface(rest, percent = 100 - percent).takeIf { percent < 100 },
                    ),
            ),
        )

    @Test
    fun aTrailIsPavedFromEightyPercentAndUnpavedToTwenty() {
        assertEquals(SurfaceClass.PAVED, paved(100))
        assertEquals(SurfaceClass.PAVED, paved(80))
        assertEquals(SurfaceClass.MIXED, paved(79))
        assertEquals(SurfaceClass.MIXED, paved(21))
        assertEquals(SurfaceClass.UNPAVED, paved(20))
        assertEquals(
            SurfaceClass.UNPAVED,
            SurfaceClass.of(TrailAttributes(surfaces = listOf(TrailSurface(TrailSurfaces.GRAVEL, percent = 100)))),
        )
    }

    @Test
    fun sharesAreJudgedByTheirOwnTotal() {
        // 72 paved of 90 known, small shares dropped: 80% paved.
        val trail =
            TrailAttributes(
                surfaces = listOf(TrailSurface(TrailSurfaces.PAVED, percent = 72), TrailSurface(TrailSurfaces.DIRT, percent = 18)),
            )
        assertEquals(SurfaceClass.PAVED, SurfaceClass.of(trail))
    }

    @Test
    fun anUnknownSurfaceHasNoClass() {
        assertNull(SurfaceClass.of(null))
        assertNull(SurfaceClass.of(TrailAttributes()))
        assertNull(SurfaceClass.of(TrailAttributes(surfaces = emptyList())))
    }
}
