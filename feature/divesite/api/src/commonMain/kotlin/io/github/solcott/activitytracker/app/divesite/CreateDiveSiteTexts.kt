package io.github.solcott.activitytracker.app.divesite

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem

/** What the dive site form says (dive-sites/site-creation, dev/shared-display-text), chosen here for the shared and the native form. */
object CreateDiveSiteTexts {
    /** "Radius: 100 m", in meters or feet. */
    fun radius(meters: Int, units: UnitSystem): AppText =
        AppText.named("create_dive_site_radius", StatText.elevation(meters.toDouble(), units))

    /** The Radius strip's title. */
    val radiusTitle: AppText = AppText.named("dive_site_figure_radius")

    /** The Radius strip's trailing value: "100 m", in meters or feet. */
    fun radiusValue(meters: Int, units: UnitSystem): AppText = StatText.elevation(meters.toDouble(), units)

    /** Under the slider, opened: what the radius decides. */
    val radiusHelp: AppText = AppText.named("create_dive_site_radius_help")

    /** The Name strip's title. */
    val nameTitle: AppText = AppText.named("segment_create_name")

    /** The Name strip's summary: the name as typed, trimmed, or "Not named yet". */
    fun nameSummary(name: String): AppText = name.trim().takeIf { it.isNotEmpty() }?.let(AppText::written) ?: unnamed

    /** A form's name strip with nothing typed. */
    val unnamed: AppText = AppText.named("create_place_unnamed")

    /** The Who sees it strip's title. */
    val visibilityTitle: AppText = AppText.named("activity_form_visibility")

    /** The Who sees it strip's summary: "Public: the ring, its centre and the name". */
    val visibilitySummary: AppText = AppText.named("create_dive_site_who")

    /** The publish bar's first line: "Publishes the site". */
    val barTitle: AppText = AppText.named("create_dive_site_bar_title")

    /**
     * The publish bar's second line: what it makes public ("Ring, centre, name · for anyone to reuse"), or why Publish is unavailable
     * ("Name the site to publish", or that today's allowance is used).
     */
    fun barLine(state: CreateDiveSiteState): AppText =
        when {
            state.limitReached -> AppText.named("create_place_bar_limit")
            !state.named -> AppText.named("create_dive_site_bar_unnamed")
            else -> AppText.named("create_dive_site_bar_line")
        }

    /** Publish, or "Publishing…" while it runs. */
    fun publish(publishing: Boolean): AppText = AppText.named(if (publishing) "action_publishing" else "segment_create_publish")

    /** Why no site can be made from the dive. */
    fun unavailable(reason: CreateDiveSiteUnavailable): AppText =
        AppText.named(
            when (reason) {
                CreateDiveSiteUnavailable.NoPosition -> "create_dive_site_no_position"
                CreateDiveSiteUnavailable.InsideZone -> "create_dive_site_inside_zone"
                CreateDiveSiteUnavailable.HiddenStart -> "create_dive_site_hidden_start"
                CreateDiveSiteUnavailable.AtSite -> "create_dive_site_at_site"
            },
        )

    /** What publishing makes public, then, when the site [namesDive], that it names the dive as its source: one paragraph. */
    fun publicNote(namesDive: Boolean): AppText {
        val public = AppText.named("create_dive_site_public")
        return AppText.sentences(listOfNotNull(public, AppText.named("create_dive_site_names_dive").takeIf { namesDive })) ?: public
    }
}
