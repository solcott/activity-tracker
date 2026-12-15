package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing

/**
 * A crag's or boulder field's grade tile on its sign (sites/crags): the carabiner, or the boulder glyph for a boulder field, over the grade
 * range as OSM writes it ([low] and [high], as written, the same when it has one grade); with no grade, the glyph alone. [spoken] reads the
 * range for a screen reader ("Grades 5.10a to 5.13d").
 */
@Immutable
data class SignGrades(val boulder: Boolean, val low: String?, val high: String?) {
    /** Whether the tile holds a range under the glyph. */
    val hasRange: Boolean
        get() = low != null

    /** The tile's first line: the low grade with its dash when there's a higher one ("5.10a–"). */
    val firstLine: String?
        get() = low?.let { if (high != null && high != it) "$it–" else it }

    /** The tile's second line: the high grade, when it differs from the low. */
    val secondLine: String?
        get() = high?.takeIf { it != low }

    val spoken: AppText?
        get() =
            when {
                low == null -> null
                secondLine == null -> AppText.named("crag_grade_spoken", AppText.written(low))
                else -> AppText.named("crag_grades_spoken", AppText.written(low), AppText.written(high.orEmpty()))
            }
}

/**
 * The glyph a crag shows on its sign's tile and its row's swatch (sites/crags): the [Carabiner], or a boulder field's [Boulder]. [drawable]
 * names its image in both UIs' resources.
 */
enum class CragGlyph(val drawable: String) {
    Carabiner("ic_carabiner"),
    Boulder("ic_boulder"),
}

/** What the apps say about a crag's climbing (sites/crags, DESIGN.md "Place sign"): its kicker, styles, grades and counts. */
@Suppress("TooManyFunctions") // One per line of the crag sign, row and About, which both UIs ask by name.
object CragTexts {
    /** The most styles the kicker names before the kind. */
    const val KICKER_STYLES = 2

    /** Whether [climbing] is a boulder field's: bouldering alone. */
    fun isBoulderField(climbing: SiteClimbing?): Boolean =
        climbing?.styles?.let { it.isNotEmpty() && it.all { s -> s == ClimbingStyle.BOULDER } } == true

    /** A crag's glyph: a boulder field's boulder, else the carabiner. */
    fun glyph(boulder: Boolean): CragGlyph = if (boulder) CragGlyph.Boulder else CragGlyph.Carabiner

    /** A style's name ("Sport", "Top rope"); null for a style this app doesn't know. */
    fun style(style: String): AppText? = style.takeIf { it in ClimbingStyle.all }?.let { AppText.named("climbing_style_$it") }

    /**
     * The sign's kicker: "Bouldering" for a boulder field, else up to [KICKER_STYLES] known styles in the record's order then the kind
     * ("Sport · Trad · Crag"), or "Crag" alone.
     */
    fun kicker(climbing: SiteClimbing?): AppText {
        if (isBoulderField(climbing)) return AppText.named("crag_kind_bouldering")
        val styles = climbing?.styles.orEmpty().filter { it != ClimbingStyle.BOULDER }.mapNotNull(::style).take(KICKER_STYLES)
        return AppText.dotted(styles + AppText.named("crag_site_kind")) ?: AppText.named("crag_site_kind")
    }

    /** The area line under the name ("Red River Gorge"); null without one. */
    fun area(climbing: SiteClimbing?): AppText? = climbing?.area?.trim()?.takeIf { it.isNotEmpty() }?.let(AppText::written)

    /** A place row's line: the kicker, then the area ("Sport · Crag · Red River Gorge"). */
    fun rowLine(climbing: SiteClimbing?): AppText =
        listOfNotNull(kicker(climbing), area(climbing)).let { AppText.dotted(it) ?: kicker(climbing) }

    /** The grade tile's contents; the glyph alone with no grades. */
    fun grades(climbing: SiteClimbing?): SignGrades {
        val low = climbing?.gradeMin?.trim()?.takeIf { it.isNotEmpty() }
        val high = climbing?.gradeMax?.trim()?.takeIf { it.isNotEmpty() }
        return SignGrades(isBoulderField(climbing), low ?: high, high ?: low)
    }

    /** The range as one line ("5.10a–5.13d", "V4"); null with no grades. */
    fun range(climbing: SiteClimbing?): AppText? {
        val grades = grades(climbing)
        val low = grades.low ?: return null
        return AppText.written(grades.secondLine?.let { "$low–$it" } ?: low)
    }

    /**
     * A crag row's trailing value: its grade range over its route or problem count ("5.10a–5.13d" over "64 routes"); null without grades.
     */
    fun value(climbing: SiteClimbing?, activeRoutes: Int? = null): ValueParts? {
        val range = range(climbing) ?: return null
        return ValueParts(range, routeCount(climbing, activeRoutes) ?: AppText.written(""))
    }

    /**
     * How many routes a crag shows everywhere, its sign included: its [activeRoutes] once it has any, else OSM's count; null when unknown
     * or none.
     */
    fun routes(climbing: SiteClimbing?, activeRoutes: Int?): Int? = (activeRoutes?.takeIf { it > 0 } ?: climbing?.routes)?.takeIf { it > 0 }

    /**
     * Where [routes]'s count is from, under the routes figure: recorded routes lead, and OpenStreetMap's larger count is named beside them
     * ("142 in OpenStreetMap"); with no recorded route the count is OpenStreetMap's alone ("From OpenStreetMap"). Null when they agree or
     * nothing is known.
     */
    fun routesSource(climbing: SiteClimbing?, activeRoutes: Int?): AppText? {
        val osm = climbing?.routes?.takeIf { it > 0 }
        val recorded = activeRoutes?.takeIf { it > 0 }
        return when {
            osm == null -> null
            recorded == null -> AppText.named("crag_routes_from_osm")
            osm > recorded -> AppText.named("crag_routes_in_osm", AppText.whole(osm))
            else -> null
        }
    }

    /** "64 routes", or "214 problems" at a boulder field, counted as [routes] does; null when unknown or none. */
    fun routeCount(climbing: SiteClimbing?, activeRoutes: Int? = null): AppText? {
        val routes = routes(climbing, activeRoutes) ?: return null
        return AppText.count(if (isBoulderField(climbing)) "crag_problem_count" else "crag_route_count", routes)
    }

    /** The routes figure's label: Problems at a boulder field, else Routes. */
    fun routesLabel(climbing: SiteClimbing?): AppText =
        AppText.named(if (isBoulderField(climbing)) "crag_figure_problems" else "crag_figure_routes")

    /** About's Rock line ("Rock: sandstone"); null without one. */
    fun rock(climbing: SiteClimbing?): AppText? =
        climbing?.rock?.trim()?.takeIf { it.isNotEmpty() }?.let { AppText.named("crag_about_rock", AppText.written(it)) }

    /** About's Styles line ("Styles: Sport, Trad"); null with no known style. */
    fun styles(climbing: SiteClimbing?): AppText? =
        AppText.joined(climbing?.styles.orEmpty().mapNotNull(::style))?.let { AppText.named("crag_about_styles", it) }
}
