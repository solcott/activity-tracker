package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.segment.CreatePlaceTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.isWater

/**
 * What the dive site form says (sites/site-creation, dev/shared-display-text), chosen here for the shared and the native form; what it
 * shares with the segment form is [CreatePlaceTexts].
 */
object CreateSiteTexts {
    /** "Radius: 100 m", in meters or feet. */
    fun radius(meters: Int, units: UnitSystem): AppText =
        AppText.named("create_dive_site_radius", StatText.elevation(meters.toDouble(), units))

    /** The Radius strip's title. */
    val radiusTitle: AppText = AppText.named("dive_site_figure_radius")

    /** The Radius strip's trailing value: "100 m", in meters or feet. */
    fun radiusValue(meters: Int, units: UnitSystem): AppText = StatText.elevation(meters.toDouble(), units)

    /** Under the slider, opened: what the radius decides. */
    val radiusHelp: AppText = AppText.named("create_dive_site_radius_help")

    /** The form's title for a site of [kind]: "New dive site", "New surf spot" or "New swim spot" (sites/water-spots). */
    fun title(kind: String): AppText =
        AppText.named(
            when (kind) {
                SiteKind.SURF -> "create_spot_title_surf"
                SiteKind.SWIM -> "create_spot_title_swim"
                else -> "create_dive_site_title"
            },
        )

    /** Under the slider for a site of [kind]: what its radius decides. */
    fun radiusHelp(kind: String): AppText =
        when (kind) {
            SiteKind.SURF -> AppText.named("create_spot_radius_help_surf")
            SiteKind.SWIM -> AppText.named("create_spot_radius_help_swim")
            else -> radiusHelp
        }

    /** The Who sees it strip's summary: "Public: the ring, its centre and the name". */
    val visibilitySummary: AppText = AppText.named("create_dive_site_who")

    /** The publish bar's first line: "Publishes the site". */
    val barTitle: AppText = AppText.named("create_dive_site_bar_title")

    /**
     * The publish bar's second line: what it makes public ("Ring, centre, name · for anyone to reuse"), or why Publish is unavailable
     * ("Name the site to publish", or that today's allowance is used).
     */
    fun barLine(state: CreateSiteState): AppText =
        when {
            state.limitReached -> CreatePlaceTexts.limitLine
            !state.named -> AppText.named("create_dive_site_bar_unnamed")
            else -> AppText.named("create_dive_site_bar_line")
        }

    /** Why no site of [kind] can be made from the activity: a spot's reasons speak of its centre, a dive site's of the dive's entry. */
    fun unavailable(reason: CreateSiteUnavailable, kind: String = SiteKind.DIVE): AppText =
        AppText.named(
            if (SiteKind.isWater(kind)) {
                when (reason) {
                    CreateSiteUnavailable.NoPosition -> "create_spot_no_position"
                    CreateSiteUnavailable.InsideZone -> "create_spot_inside_zone"
                    CreateSiteUnavailable.HiddenStart -> "create_spot_hidden_start"
                    CreateSiteUnavailable.AtSite -> "create_spot_at_site"
                }
            } else
                when (reason) {
                    CreateSiteUnavailable.NoPosition -> "create_dive_site_no_position"
                    CreateSiteUnavailable.InsideZone -> "create_dive_site_inside_zone"
                    CreateSiteUnavailable.HiddenStart -> "create_dive_site_hidden_start"
                    CreateSiteUnavailable.AtSite -> "create_dive_site_at_site"
                },
        )

    /**
     * What publishing makes public, then, when the site [namesDive], that it names the activity as its source: one paragraph. A spot names
     * "this activity", a dive site "this dive".
     */
    fun publicNote(namesDive: Boolean, kind: String = SiteKind.DIVE): AppText {
        val public = AppText.named("create_dive_site_public")
        val names = AppText.named(if (SiteKind.isWater(kind)) "create_spot_names_activity" else "create_dive_site_names_dive")
        return AppText.sentences(listOfNotNull(public, names.takeIf { namesDive })) ?: public
    }
}
