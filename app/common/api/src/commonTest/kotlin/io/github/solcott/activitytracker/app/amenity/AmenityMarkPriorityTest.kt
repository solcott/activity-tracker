package io.github.solcott.activitytracker.app.amenity

import io.github.solcott.activitytracker.location.GeoPoint
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which disc stays where two would overlap (places/amenities): the selected one, then the harder rapid, then the rest in order. */
class AmenityMarkPriorityTest {
    private fun mark(id: String, glyph: AmenityGlyph = AmenityGlyph.Rapid, grade: Int? = null, selected: Boolean = false) =
        AmenityMark(id, glyph, GeoPoint(40.0, -111.0), selected, numeral = null, whitewaterClass = grade)

    @Test
    fun selectedThenClassThenOrder() {
        val marks =
            listOf(
                mark("put-in", AmenityGlyph.PutIn),
                mark("ii", grade = 2),
                mark("ungraded"),
                mark("iv", grade = 4),
                mark("chosen", AmenityGlyph.Portage, selected = true),
                mark("take-out", AmenityGlyph.Egress),
            )
        assertEquals(
            listOf("chosen", "iv", "ii", "put-in", "ungraded", "take-out"),
            AmenityMark.byPriority(marks).map { it.id },
        )
    }

    @Test
    fun aClassOutsideOneToSixCountsForNothing() {
        assertEquals(0, mark("x", grade = 9).priority)
        assertEquals(AmenityMark.SELECTED_PRIORITY, mark("x", grade = 6, selected = true).priority)
    }
}
