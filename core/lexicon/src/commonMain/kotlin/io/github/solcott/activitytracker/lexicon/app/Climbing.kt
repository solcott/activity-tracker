package io.github.solcott.activitytracker.lexicon.app

// Helpers beside the generated route and tick types (feed.route, feed.activity#tick, feed.defs#tickResult, #gradeSystem): what both the
// apps and the AppView read of routes and ticks (climbing/route-records, climbing/route-ticks).

/** The results that count as sends: onsight, flash, redpoint, pinkpoint and repeat. */
val TickResult.sends: Set<String>
    get() = setOf(TickResult.ONSIGHT, TickResult.FLASH, TickResult.REDPOINT, TickResult.PINKPOINT, TickResult.REPEAT)

/** Whether [result] is a send. An unknown result is no send. */
fun TickResult.isSend(result: String?): Boolean = result in sends

/**
 * How good a result is, higher better, for the viewer's best result on a route: any send above any other result, an onsight above a flash
 * above a redpoint, pinkpoint and repeat; unknown results lowest.
 */
fun TickResult.rank(result: String?): Int =
    when (result) {
        TickResult.ONSIGHT -> 8
        TickResult.FLASH -> 7
        TickResult.REDPOINT -> 6
        TickResult.PINKPOINT -> 5
        TickResult.REPEAT -> 4
        TickResult.TOP_ROPE -> 3
        TickResult.FOLLOW -> 2
        TickResult.ATTEMPT -> 1
        else -> 0
    }

/** The results a boulder problem's tick sheet offers, Send being [TickResult.REDPOINT]. */
val TickResult.boulder: List<String>
    get() = listOf(TickResult.FLASH, TickResult.REDPOINT, TickResult.REPEAT, TickResult.ATTEMPT)

/** Whether an activity of [sport] and [subSport] takes ticks: an outdoor climb (Climb or Bouldering, never indoor). */
fun ActivityRecord.Companion.takesTicks(sport: String?, subSport: String?): Boolean = sport == Sport.CLIMB && subSport != SubSport.INDOOR

/** Whether [system] grades boulder problems (V-scale, Font), whose pyramids are kept apart from routes'. */
fun GradeSystem.isBoulder(system: String?): Boolean = system == GradeSystem.V_SCALE || system == GradeSystem.FONT

/**
 * [name] as the AppView compares route names at one crag for duplicates: lower case, with whitespace and punctuation stripped, so "Return
 * of Chris Snyder" and "return-of chris snyder." match.
 */
fun RouteRecord.Companion.normalizedName(name: String): String = name.lowercase().filter { it.isLetterOrDigit() }

/**
 * One ordered scale per known grade system (climbing/route-records), shared by the apps and the AppView: each grade's whole-number sort
 * index within its system, the usual written forms each maps to, a step for the Felt like stepper, and a grade's band for list headings.
 * Grades are compared only within one system.
 */
object GradeScale {
    private val roman = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII", "XIII")

    private val yds: List<String> = (0..9).map { "5.$it" } + (10..15).flatMap { n -> listOf("a", "b", "c", "d").map { "5.$n$it" } }

    private val vScale: List<String> = listOf("VB") + (0..17).map { "V$it" }

    private val font: List<String> =
        listOf("3", "3+", "4", "4+", "5", "5+") +
            (6..8).flatMap { n -> listOf("A", "A+", "B", "B+", "C", "C+").map { "$n$it" } } +
            listOf("9A")

    private val french: List<String> = listOf("3", "3+") + (4..9).flatMap { n -> listOf("a", "a+", "b", "b+", "c", "c+").map { "$n$it" } }

    private val uiaa: List<String> = roman.take(12).flatMap { listOf("$it-", it, "$it+") }

    private val british: List<String> = listOf("M", "D", "VD", "HVD", "S", "HS", "VS", "HVS") + (1..11).map { "E$it" }

    private val ewbank: List<String> = (1..39).map { "$it" }

    private val saxon: List<String> = roman.take(6) + roman.drop(6).flatMap { listOf("${it}a", "${it}b", "${it}c") }

    private val nordic: List<String> = (3..9).flatMap { listOf("$it-", "$it", "$it+") }

    private val scales: Map<String, List<String>> =
        mapOf(
            GradeSystem.YDS to yds,
            GradeSystem.V_SCALE to vScale,
            GradeSystem.FONT to font,
            GradeSystem.FRENCH to french,
            GradeSystem.UIAA to uiaa,
            GradeSystem.BRITISH to british,
            GradeSystem.EWBANK to ewbank,
            GradeSystem.SAXON to saxon,
            GradeSystem.NORDIC to nordic,
        )

    private val keys: Map<String, Map<String, Int>> = scales.mapValues { (_, scale) ->
        scale.withIndex().associate { (i, g) -> g.uppercase() to i }
    }

    /** [system]'s grades, easiest first, as the apps write them; empty for a system this build doesn't know. */
    fun grades(system: String?): List<String> = scales[system].orEmpty()

    /** Whether this build knows [system]'s scale. */
    fun isKnown(system: String?): Boolean = system in scales

    /** [grade]'s sort index in [system], or null when the system is unknown or the scale doesn't hold the grade in any usual form. */
    fun index(system: String?, grade: String?): Int? {
        val known = keys[system] ?: return null
        val written = grade?.trim()?.replace(" ", "")?.uppercase()?.takeIf { it.isNotEmpty() } ?: return null
        known[written]?.let {
            return it
        }
        return when (system) {
            GradeSystem.YDS -> yds(written, known)
            GradeSystem.V_SCALE -> known[written.removeSuffix("+").removeSuffix("-")]
            GradeSystem.FRENCH -> if (written.length == 1 && written[0] in '4'..'9') known["${written}A"] else null
            GradeSystem.UIAA -> known[arabicToRoman(written) ?: return null]
            GradeSystem.BRITISH -> british(grade, known)
            GradeSystem.SAXON -> known[arabicToRoman(written) ?: return null]
            else -> null
        }
    }

    /** [system]'s grade [delta] steps from [grade], held at the scale's ends; null when [grade] has no index. */
    fun step(system: String?, grade: String?, delta: Int): String? {
        val i = index(system, grade) ?: return null
        val scale = grades(system)
        return scale[(i + delta).coerceIn(0, scale.lastIndex)]
    }

    /** [grade] as [system]'s scale writes it, or [grade] as written when it has no index. */
    fun canonical(system: String?, grade: String): String = index(system, grade)?.let { grades(system)[it] } ?: grade

    /**
     * The heading [grade] is listed under in a crag's routes (climbing/route-records): a YDS grade's number (5.10 for 5.10a to 5.10d), a
     * French or Font grade's number and letter (6a for 6a and 6a+), a UIAA, Nordic or Saxon grade without its sign or letter, and any other
     * known grade itself; null when [grade] has no index.
     */
    fun band(system: String?, grade: String?): String? {
        val i = index(system, grade) ?: return null
        val g = grades(system)[i]
        return when (system) {
            GradeSystem.YDS -> if (g.length > 4) g.dropLast(1) else g
            GradeSystem.FRENCH,
            GradeSystem.FONT,
            GradeSystem.UIAA,
            GradeSystem.NORDIC -> g.trimEnd('+', '-')
            GradeSystem.SAXON -> g.trimEnd('a', 'b', 'c')
            else -> g
        }
    }

    private fun yds(written: String, known: Map<String, Int>): Int? {
        val full = if (written.startsWith("5.")) written else "5.$written"
        known[full]?.let {
            return it
        }
        val match = Regex("""5\.(\d{1,2})([A-D])?(?:/([A-D]))?([+-])?""").matchEntire(full) ?: return null
        val (number, letter, _, sign) = match.destructured
        val n = number.toInt()
        if (n < 10) return known["5.$n"]
        val picked =
            when {
                letter.isNotEmpty() -> letter
                sign == "-" -> "A"
                sign == "+" -> "C"
                else -> "B"
            }
        return known["5.$n$picked"]
    }

    private fun british(grade: String?, known: Map<String, Int>): Int? {
        val adjectival = grade?.trim()?.split(' ')?.firstOrNull()?.uppercase() ?: return null
        return known[adjectival]
    }

    private fun arabicToRoman(written: String): String? {
        val match = Regex("""(\d{1,2})([+-]|[ABC])?""").matchEntire(written) ?: return null
        val (number, suffix) = match.destructured
        val n = number.toInt()
        return roman.getOrNull(n - 1)?.let { it + suffix }
    }
}
