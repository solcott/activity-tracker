package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.segment.RouteBand
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.GradeScale
import io.github.solcott.activitytracker.lexicon.app.RouteStyleCount
import io.github.solcott.activitytracker.lexicon.app.RouteView
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteClimbing
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** What the AppView says of all of a crag's routes, a page list's metadata: the count per style and in all. */
@Immutable
data class CragRoutesSummary(val styleCounts: ImmutableList<RouteStyleCount> = persistentListOf(), val total: Int = 0) {
    /** Every route of the crag: the styles' counts summed, else [total]. */
    val all: Int
        get() = styleCounts.sumOf { it.count }.takeIf { it > 0 } ?: total

    /** Whether the crag's routes show style chips: only with routes of two or more styles. */
    val showsStyleChips: Boolean
        get() = RouteTexts.showsStyleChips(styleCounts.associate { it.style to it.count })

    /** The chips: All, then each style with routes ("Sport 58"), most first; empty without [showsStyleChips]. */
    val chips: ImmutableList<StyleChip>
        get() =
            if (!showsStyleChips) persistentListOf()
            else
                (listOf(StyleChip(null, AppText.named("route_crag_style_all"))) +
                        styleCounts
                            .filter { it.count > 0 }
                            .sortedByDescending { it.count }
                            .map {
                                StyleChip(it.style, RouteTexts.styleChip(it.style, it.count))
                            })
                    .toImmutableList()
}

/** A style chip over a crag's routes: its [style], null for All, and its [label]. */
@Immutable data class StyleChip(val style: String?, val label: AppText)

/** A crag's routes, as its Routes card and its Crag routes page lay them out (climbing/route-records). */
object CragRouteTexts {
    /** [routes] in grade bands of the crag's [climbing] system (each route's own when the crag's isn't one we know), easiest first. */
    fun bands(routes: List<RouteView>, climbing: SiteClimbing?): ImmutableList<RouteBand> =
        RouteTexts.bands(routes.map(RouteTexts::basic), climbing?.gradeSystem?.takeIf(GradeScale::isKnown)).toImmutableList()

    /** Whether the crag is a boulder field: its first style is bouldering. */
    fun boulderField(climbing: SiteClimbing?): Boolean = climbing?.styles?.firstOrNull() == ClimbingStyle.BOULDER

    /** "All 64 routes" ("All 214 problems"). */
    fun all(summary: CragRoutesSummary, climbing: SiteClimbing?): AppText = RouteTexts.all(summary.all, boulderField(climbing))

    /** The served route of [routes] a band's [route] came from, for its best result and ascents. */
    fun viewOf(routes: List<RouteView>, route: RouteViewBasic): RouteView? = routes.firstOrNull { it.uri == route.uri }

    /** "Routes at Left Flank". */
    fun title(cragName: String): AppText = AppText.named("route_crag_routes_title", AppText.written(cragName))
}

/**
 * The crag page's Routes card (sites/crags, climbing/route-records): its first [RouteTexts.CARD_ROUTES] [routes] of the chosen [style]
 * (null for all), easiest first, and what the AppView says of all of them.
 */
@Immutable
data class CragRoutesCard(
    val crag: AtUri,
    val routes: ImmutableList<RouteView>,
    val summary: CragRoutesSummary,
    val climbing: SiteClimbing?,
    val style: String? = null,
) {
    /** The routes under their grade bands' headings. */
    val bands: ImmutableList<RouteBand>
        get() = CragRouteTexts.bands(routes, climbing)

    /** "All 64 routes". */
    val allText: AppText
        get() = CragRouteTexts.all(summary, climbing)

    fun viewOf(route: RouteViewBasic): RouteView? = CragRouteTexts.viewOf(routes, route)

    fun isChosen(chip: StyleChip): Boolean = chip.style == style
}
