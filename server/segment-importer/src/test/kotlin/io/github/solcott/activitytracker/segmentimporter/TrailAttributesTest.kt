package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup.PADDLE
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.location.GeoPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A whitewater section's class and hardest rapid from OSM's grades (segments/trail-attributes). */
class TrailAttributesTest {
    private val lat = 39.1
    private val lng = -109.1

    /**
     * A 2 km section of `whitewater:section_grade` [grade] along a river drawn downstream, with a rapid 50 m off it of each of [rapids]'
     * grades, as `extract --paths` gives it.
     */
    private fun section(grade: String, vararg rapids: String, rapidGrade: String? = null): TrailAttributes? {
        val data = osm {
            for (i in 0..2L) node(i + 1, north(lat, i * 1_000.0), lng)
            val tags =
                mapOf("waterway" to "river", "name" to "Colorado River", "whitewater:section_name" to "Westwater Canyon") +
                    listOfNotNull("whitewater:section_grade" to grade, rapidGrade?.let { "whitewater:rapid_grade" to it })
            way(11, 1, 2, 3, tags = TrailTags.normalized(tags))
            rapids.forEachIndexed { i, rapid ->
                node(
                    100L + i,
                    north(lat, 300.0 + i * 500.0),
                    lng + 0.0006,
                    mapOf("whitewater" to "rapid", "whitewater:rapid_grade" to rapid),
                )
            }
        }
        val path = pathsOf(data).single()
        val candidates = candidatesOf(data, ClosureFilter(emptyList())).filter { it.group == PADDLE }
        for (candidate in candidates) assertEquals(path.trail, candidate.trail, "the whole section's candidate reads the same")
        return path.trail
    }

    private fun grade(value: String) = WhitewaterGrades.parse(value)

    @Test
    fun romanGrade() {
        assertEquals(WhitewaterGrade(3), grade("III+"))
        val trail = section("III+")
        assertEquals(3 to null, trail?.whitewaterClass to trail?.whitewaterHardest)
    }

    @Test
    fun range() {
        assertEquals(WhitewaterGrade(2, harder = 3), grade("II-III"))
        assertEquals(2, section("II-III")?.whitewaterClass)
    }

    @Test
    fun notAGrade() {
        for (value in listOf("easy", "0", "X", "B", "7", "")) assertNull(grade(value), value)
        assertNull(section("easy"), "no class, and nothing else known")
    }

    @Test
    fun formsSeenInOsm() {
        val forms =
            mapOf(
                "1" to WhitewaterGrade(1),
                "2+" to WhitewaterGrade(2),
                "2-" to WhitewaterGrade(2),
                "1-2" to WhitewaterGrade(1, 2),
                "2-3" to WhitewaterGrade(2, 3),
                "4-5" to WhitewaterGrade(4, 5),
                "6" to WhitewaterGrade(6),
                "3 (5)" to WhitewaterGrade(3, 5),
                "4(5)" to WhitewaterGrade(4, 5),
                "II+" to WhitewaterGrade(2),
                "V" to WhitewaterGrade(5),
                "VI" to WhitewaterGrade(6),
                "iv" to WhitewaterGrade(4),
                "II-III (IV)" to WhitewaterGrade(2, 4),
            )
        for ((value, expected) in forms) assertEquals(expected, grade(value), value)
    }

    @Test
    fun oneHarderRapid() {
        val trail = section("III", "II", "III", "IV")
        assertEquals(3 to 4, trail?.whitewaterClass to trail?.whitewaterHardest)
    }

    @Test
    fun rangeOnly() {
        val trail = section("II-III")
        assertEquals(2 to 3, trail?.whitewaterClass to trail?.whitewaterHardest)
    }

    @Test
    fun harderInParentheses() {
        val trail = section("2 (3)")
        assertEquals(2 to 3, trail?.whitewaterClass to trail?.whitewaterHardest)
    }

    @Test
    fun nothingHarder() {
        val trail = section("III", "II", "III")
        assertEquals(3 to null, trail?.whitewaterClass to trail?.whitewaterHardest)
    }

    @Test
    fun theSectionsOwnRapidGrade() {
        val trail = section("3", rapidGrade = "5")
        assertEquals(3 to 5, trail?.whitewaterClass to trail?.whitewaterHardest)
    }

    @Test
    fun aRapidFarFromTheSectionDoesntCount() {
        val far =
            WhitewaterGrades.withRapids(
                TrailAttributes(whitewaterClass = 3),
                listOf(GeoPoint(lat, lng), GeoPoint(north(lat, 1_000.0), lng)),
                listOf(RapidPoint(GeoPoint(north(lat, 500.0), lng + 0.01), 5)),
            )
        assertEquals(TrailAttributes(whitewaterClass = 3), far, "about 860 m off")
    }
}
