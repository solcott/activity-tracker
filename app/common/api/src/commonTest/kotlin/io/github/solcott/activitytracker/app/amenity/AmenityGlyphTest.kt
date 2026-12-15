package io.github.solcott.activitytracker.app.amenity

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Which glyphs the native UI draws from the shared drawables rather than an SF Symbol (places/amenities). */
class AmenityGlyphTest {
    private val drawnFromDrawables =
        setOf(AmenityGlyph.PutIn, AmenityGlyph.Egress, AmenityGlyph.PutInEgress, AmenityGlyph.Portage, AmenityGlyph.Rapid)

    @Test
    fun riverGlyphsDrawTheSharedDrawable() {
        for (glyph in drawnFromDrawables) {
            assertNull(glyph.sfSymbol, "$glyph has no SF Symbol")
            assertEquals(glyph.drawable, glyph.nativeDrawable)
        }
    }

    @Test
    fun everyOtherGlyphIsASymbolAndNoDrawable() {
        for (glyph in AmenityGlyph.entries - drawnFromDrawables) {
            assertEquals(true, glyph.sfSymbol?.isNotBlank(), "$glyph has an SF Symbol")
            assertNull(glyph.nativeDrawable)
        }
    }
}
