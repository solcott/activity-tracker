package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry

/**
 * A whitewater grade as OSM writes it (segments/trail-attributes): its [whitewaterClass], the value or a range's lower bound, and the
 * hardest it names above that ([harder]): a range's upper bound or a parenthesised harder value; null when it names none above the class.
 */
internal data class WhitewaterGrade(val whitewaterClass: Int, val harder: Int? = null)

/**
 * Reads `whitewater:section_grade` and `whitewater:rapid_grade` (segments/trail-attributes, places/amenities): Roman (`I` to `VI`) or
 * Arabic (`1` to `6`) numerals, each with an optional `+` or `-` that is dropped; a range of two such values (`II-III`, `2-3`, `2/3`);
 * either followed by a harder value in parentheses (`2 (3)`, `4(5)`). Anything else gives no grade: `0`, `X`, letters such as `B`, words.
 */
internal object WhitewaterGrades {
    private const val ONE = """(VI|IV|V|III|II|I|[1-6])[+-]?"""
    private val GRADE = Regex("""^\s*$ONE\s*(?:[-–/]\s*$ONE\s*)?(?:\(\s*$ONE\s*\)\s*)?$""", RegexOption.IGNORE_CASE)
    private val ROMAN = mapOf("I" to 1, "II" to 2, "III" to 3, "IV" to 4, "V" to 5, "VI" to 6)

    /** The OSM key of a section's grade. */
    const val SECTION_GRADE = "whitewater:section_grade"

    /** The OSM key of a rapid's grade, and on a section of its hardest rapid. */
    const val RAPID_GRADE = "whitewater:rapid_grade"

    /** [value] as a grade; null when it isn't one. */
    fun parse(value: String?): WhitewaterGrade? =
        value?.let(GRADE::matchEntire)?.let { match ->
            // The first value always matches, so the class is never missing.
            val (first, second, paren) = match.groupValues.drop(1).map(::numberOf)
            listOfNotNull(first, second).minOrNull()?.let { low ->
                WhitewaterGrade(low, listOfNotNull(first, second, paren).max().takeIf { it > low })
            }
        }

    private fun numberOf(text: String): Int? = text.toIntOrNull() ?: ROMAN[text.uppercase()]

    /** A rapid's class from its `whitewater:rapid_grade`, read as a section grade is: its value or lower bound. */
    fun rapidClassOf(tags: Map<String, String>): Int? = parse(tags[RAPID_GRADE])?.whitewaterClass

    /**
     * What a way's tags say of its section's class (segments/trail-attributes): the class of its `whitewater:section_grade`, and the
     * hardest of that grade's upper or parenthesised value and its own `whitewater:rapid_grade` ([WhitewaterGrade.harder]) when above the
     * class. Null without a section grade.
     */
    fun sectionOf(tags: Map<String, String>): WhitewaterGrade? =
        parse(tags[SECTION_GRADE])?.let { grade ->
            val hardest = listOfNotNull(grade.harder, parse(tags[RAPID_GRADE])?.let { it.harder ?: it.whitewaterClass }).maxOrNull()
            grade.copy(harder = hardest?.takeIf { it > grade.whitewaterClass })
        }

    /** How near a line a rapid must lie to count along it, in meters: as near as the AppView lists a rapid along a path or segment. */
    const val RAPID_ALONG_M = 150.0

    /**
     * [trail] with its hardest raised by the classes of [rapids] lying within [RAPID_ALONG_M] of [line] (segments/trail-attributes), given
     * only when above its class; the same [trail] when it has no class or none is harder.
     */
    fun withRapids(trail: TrailAttributes?, line: List<GeoPoint>, rapids: List<RapidPoint>): TrailAttributes? {
        val whitewaterClass = trail?.whitewaterClass
        if (whitewaterClass == null || rapids.isEmpty() || line.size < 2) return trail
        val box = PathBox.of(line)
        val along =
            rapids
                .filter { rapid ->
                    box.near(PathBox(rapid.at.lat, rapid.at.lng, rapid.at.lat, rapid.at.lng), RAPID_ALONG_M) &&
                        SegmentGeometry.distanceToLineMeters(rapid.at, line) <= RAPID_ALONG_M
                }
                .maxOfOrNull { it.whitewaterClass }
        val hardest = listOfNotNull(trail.whitewaterHardest, along).maxOrNull()?.takeIf { it > whitewaterClass }
        return if (hardest == trail.whitewaterHardest) trail else trail.copy(whitewaterHardest = hardest)
    }
}

/** A graded rapid's position and class, for the hardest of the sections along it ([WhitewaterGrades.withRapids]). */
internal data class RapidPoint(val at: GeoPoint, val whitewaterClass: Int)
