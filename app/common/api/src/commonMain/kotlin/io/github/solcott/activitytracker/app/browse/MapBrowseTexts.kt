package io.github.solcott.activitytracker.app.browse

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabeledText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.formatDecimal

/**
 * What browsing a map says whatever it lists (places/explore, dev/shared-display-text), for the shared and the native UI. How a place reads
 * is its feature's own (`SegmentBrowseTexts`, `SiteBrowseTexts`), and Explore's messages are `ExploreTexts`.
 */
object MapBrowseTexts {
    /** Where a name search looks: "This area" or "Everywhere". */
    fun scope(scope: NameScope): AppText =
        AppText.named(
            when (scope) {
                NameScope.ThisArea -> "segment_browse_scope_area"
                NameScope.Everywhere -> "segment_browse_scope_everywhere"
            },
        )

    /** Offered when no name matches in this area. */
    val searchEverywhere: AppText = AppText.named("segment_browse_search_everywhere")

    /** While browsing finds where to open. */
    val locating: AppText = AppText.named("segment_browse_locating")

    /**
     * What tapping or clicking a row does, as a screen reader announces it: on a touch screen ([touch]) a row that isn't [selected] shows
     * its line on the map, and the selected one opens; with a pointer every row opens.
     */
    fun rowAction(selected: Boolean, touch: Boolean): AppText =
        AppText.named(if (touch && !selected) "segment_browse_show_on_map" else "segment_browse_open")

    /** The list's heading: "In this area · 12" over an area's [count] rows, "Results" while a name is searched, or none otherwise. */
    fun heading(list: BrowseList, count: Int?): AppText? =
        when (list) {
            BrowseList.Area ->
                if (count == null) AppText.named("map_browse_heading_area_unknown")
                else AppText.named("map_browse_heading_area", AppText.whole(count))
            BrowseList.Names -> AppText.named("map_browse_heading_results")
            BrowseList.Locating,
            BrowseList.Nowhere,
            BrowseList.TooWide -> null
        }

    /** The card's button that clears the selection, as a screen reader names it. */
    val clearSelection: AppText = AppText.named("map_browse_clear_selection")

    /** The map's Recenter button: back to where the athlete is now. */
    val recenter: AppText = AppText.named("map_browse_recenter")

    /** How far a place is, value and unit apart for a row's trailing stat: "0.12" over "km away". */
    fun awayParts(meters: Int, units: UnitSystem): ValueParts =
        ValueParts(
            AppText.written(formatDecimal(UnitConversions.toDistanceUnit(meters.toDouble(), units), DISTANCE_DECIMALS)),
            AppText.named(if (units == UnitSystem.Metric) "map_browse_km_away" else "map_browse_mi_away"),
        )

    /** A length, value and unit apart for a row's trailing stat: "2.10" over "km". */
    fun lengthParts(meters: Double, units: UnitSystem): ValueParts =
        ValueParts(
            AppText.written(formatDecimal(UnitConversions.toDistanceUnit(meters, units), DISTANCE_DECIMALS)),
            AppText.named(if (units == UnitSystem.Metric) "unit_symbol_km" else "unit_symbol_mi"),
        )

    /** The card's Length figure. */
    fun lengthFigure(meters: Double, units: UnitSystem): LabeledText =
        LabeledText(AppText.named("map_browse_figure_length"), StatText.distance(meters, units))

    /** The card's Away figure: how far the place comes to the map's centre. */
    fun awayFigure(meters: Int, units: UnitSystem): LabeledText =
        LabeledText(AppText.named("map_browse_figure_away"), StatText.distance(meters.toDouble(), units))

    private const val DISTANCE_DECIMALS = 2
}
