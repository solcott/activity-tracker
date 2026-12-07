package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.TrailAttributesSanitizer
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailSurface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the AppView keeps of untrusted trail attributes (segments/trail-attributes). */
class TrailAttributesSanitizerTest {
    private fun clean(trail: TrailAttributes) = TrailAttributesSanitizer.clean(trail)

    @Test
    fun anUnsafeWebsiteIsDroppedAndTheRestKept() {
        val cleaned = clean(TrailAttributes(website = "javascript:alert(1)", lit = "yes"))
        assertEquals(TrailAttributes(lit = "yes"), cleaned)
        assertEquals("https://kingdomtrails.org/a?b=1", clean(TrailAttributes(website = "https://kingdomtrails.org/a?b=1"))?.website)
        assertNull(clean(TrailAttributes(website = "https:///nohost")), "no host")
        assertNull(clean(TrailAttributes(website = "ftp://example.org")))
        assertNull(clean(TrailAttributes(website = "https://example.org/" + "a".repeat(600))), "over 512 characters")
        assertNull(clean(TrailAttributes(website = "https://example.org/a|b")), "a character no URL holds")
        assertNull(clean(TrailAttributes(website = "http://my_trails.org")), "an underscore in the host")
    }

    @Test
    fun valuesOutsideTheirRangeOrVocabularyAreDropped() {
        assertNull(clean(TrailAttributes(mtbScale = 9, sacScale = "T3", trailClass = 0, widthCm = 0, dog = "maybe")))
        assertEquals(TrailAttributes(mtbScale = 6), clean(TrailAttributes(mtbScale = 6, lit = "sometimes")))
        assertEquals(TrailAttributes(difficulty = "very_difficult"), clean(TrailAttributes(difficulty = "very_difficult")))
        assertNull(clean(TrailAttributes(difficulty = "Very Difficult")), "the dataset's word, not the vocabulary's")
    }

    @Test
    fun openDatesComeOnlyInValidPairs() {
        assertNull(clean(TrailAttributes(openFrom = "06-15")), "a lone openFrom")
        assertNull(clean(TrailAttributes(openFrom = "13-01", openUntil = "10-15")))
        assertNull(clean(TrailAttributes(openFrom = "02-30", openUntil = "04-31")), "days their months lack")
        assertEquals("02-29", clean(TrailAttributes(openFrom = "02-29", openUntil = "03-31"))?.openFrom, "a leap day")
        assertEquals(
            TrailAttributes(openFrom = "06-15", openUntil = "10-15"),
            clean(TrailAttributes(openFrom = "06-15", openUntil = "10-15")),
        )
    }

    @Test
    fun surfacesAndSeasonsAreKeptOnlyWhenTheyFit() {
        val surfaces =
            listOf(
                TrailSurface("gravel", percent = 30),
                TrailSurface("paved", percent = 70),
                TrailSurface("lava", percent = 10),
                TrailSurface("dirt", percent = 20),
            )
        assertEquals(
            listOf(TrailSurface("paved", percent = 70), TrailSurface("gravel", percent = 30)),
            clean(TrailAttributes(surfaces = surfaces))?.surfaces,
            "largest first, unknown dropped, and none past 100%",
        )
        assertNull(clean(TrailAttributes(seasons = listOf("monsoon"))))
        assertEquals(listOf("winter"), clean(TrailAttributes(seasons = listOf("winter", "winter")))?.seasons)
        assertNull(clean(TrailAttributes(seasonal = false)))
        assertEquals(TrailAttributes(seasons = listOf("winter")), clean(TrailAttributes(seasons = listOf("winter"), seasonal = true)))
        assertEquals(
            TrailAttributes(openFrom = "06-15", openUntil = "10-15"),
            clean(TrailAttributes(openFrom = "06-15", openUntil = "10-15", seasonal = true)),
            "seasonal only when nothing else is known",
        )
        assertEquals(
            listOf(TrailSurface("paved", percent = 60), TrailSurface("gravel", percent = 35)),
            clean(
                    TrailAttributes(
                        surfaces =
                            listOf(
                                TrailSurface("gravel", percent = 5),
                                TrailSurface("paved", percent = 60),
                                TrailSurface("gravel", percent = 35),
                            ),
                    ),
                )
                ?.surfaces,
            "a repeated surface keeps its largest share",
        )
    }

    @Test
    fun anOverlongOperatorIsDropped() {
        assertNull(clean(TrailAttributes(operator = "x".repeat(101))))
        assertEquals("Green Mountain Club", clean(TrailAttributes(operator = " Green Mountain Club "))?.operator)
    }
}
