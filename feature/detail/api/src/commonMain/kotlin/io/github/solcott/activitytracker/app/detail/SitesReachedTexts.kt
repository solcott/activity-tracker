package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.segment.CragTexts
import io.github.solcott.activitytracker.app.segment.SignElevation
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteReach

/**
 * One summit or pass the activity reached, as its row in the Summits and passes card (sites/summits): the site's [uri], which opens its
 * page, its [name], the [line] saying what it is and how far in it was reached ("Summit · 1 h 52 min in"), its [elevation] trailing as
 * value over unit when known, and whether its mark is a pass's saddle rather than a summit's peak ([pass]).
 */
@Immutable data class SiteReachedRow(val uri: AtUri, val name: AppText, val line: AppText, val elevation: ValueParts?, val pass: Boolean)

/** The activity page's Summits and passes card (sites/summits), which both UIs draw. */
object SitesReachedTexts {
    /** The card's title. */
    val title: AppText = AppText.named("activity_sites_reached")

    /**
     * The summits and passes [activity] reached, in the order it reached them, in [units]; empty when it reached none the viewer may see.
     */
    fun rows(activity: ActivityView, units: UnitSystem): List<SiteReachedRow> = activity.sitesReached.orEmpty().map { row(it, units) }

    /** [reach] as its row in [units]. */
    fun row(reach: SiteReach, units: UnitSystem): SiteReachedRow {
        val pass = reach.site.kind == SiteKind.PASS
        val after = reachedAfter(reach.reachedAfter.toLong())
        val line = AppText.named(if (pass) "activity_site_reached_pass" else "activity_site_reached_summit", after)
        val elevation = reach.elevation?.let { SignElevation.of(it, units) }?.let { ValueParts(it.value, it.unit) }
        return SiteReachedRow(reach.site.uri, AppText.written(reach.site.name), line, elevation, pass)
    }

    /** The Crag card's title (sites/crags). */
    val cragTitle: AppText = AppText.named("activity_crag")

    /**
     * The crag [activity] was climbed at, as the Crag card's row (sites/crags): its name, its kicker and area ("Sport · Trad · Crag · Red
     * River Gorge"), its grade range over its routes trailing, and whether its mark is a boulder field's; null when the viewer may not see
     * a crag visit.
     */
    fun crag(activity: ActivityView): SiteReachedRow? =
        activity.site
            ?.takeIf { it.kind == SiteKind.CRAG }
            ?.let {
                SiteReachedRow(it.uri, AppText.written(it.name), CragTexts.rowLine(it.climbing), CragTexts.value(it.climbing), pass = false)
            }

    /** Whether the Crag card's row is a boulder field's. */
    fun isBoulderField(activity: ActivityView): Boolean = CragTexts.isBoulderField(activity.site?.climbing)

    /** How far into the activity: "52 min" within the first hour, "1 h 52 min" after it. */
    fun reachedAfter(seconds: Long): AppText {
        val minutes = (seconds.coerceAtLeast(0) / SECONDS_PER_MINUTE).toInt()
        return if (minutes < MINUTES_PER_HOUR) AppText.count("duration_minutes", minutes) else DurationText.hoursMinutes(minutes)
    }

    private const val SECONDS_PER_MINUTE = 60L
    private const val MINUTES_PER_HOUR = 60
}
