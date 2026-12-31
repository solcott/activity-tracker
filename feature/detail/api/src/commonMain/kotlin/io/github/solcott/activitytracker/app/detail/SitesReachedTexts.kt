package io.github.solcott.activitytracker.app.detail

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.browse.ValueParts
import io.github.solcott.activitytracker.app.segment.CragTexts
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.segment.SignElevation
import io.github.solcott.activitytracker.app.segment.SignFigure
import io.github.solcott.activitytracker.app.segment.SpotGlyph
import io.github.solcott.activitytracker.app.segment.SpotTexts
import io.github.solcott.activitytracker.app.segment.VenueGlyph
import io.github.solcott.activitytracker.app.segment.VenueTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DurationText
import io.github.solcott.activitytracker.app.text.HighlightTexts
import io.github.solcott.activitytracker.data.units.UnitFactors.MINUTES_PER_HOUR
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteReach
import io.github.solcott.activitytracker.lexicon.app.TickView
import io.github.solcott.activitytracker.lexicon.app.isWater

/**
 * One summit or pass the activity reached, as its row in the Summits and passes card (sites/summits): the site's [uri], which opens its
 * page, its [name], the [line] saying what it is and how far in it was reached ("Summit · 1 h 52 min in"), its [elevation] trailing as
 * value over unit when known, whether its mark is a pass's saddle rather than a summit's peak ([pass]), and [note], "First time" on the
 * athlete's first visit (feed/activity-highlights).
 */
@Immutable
data class SiteReachedRow(
    val uri: AtUri,
    val name: AppText,
    val line: AppText,
    val elevation: ValueParts?,
    val pass: Boolean,
    val note: AppText? = null,
)

/** The activity page's Summits and passes card (sites/summits), which both UIs draw. */
@Suppress("TooManyFunctions") // One row per kind of place an activity reaches, and their lines.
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
        val note = HighlightTexts.firstTime.takeIf { reach.firstVisit == true }
        return SiteReachedRow(reach.site.uri, AppText.written(reach.site.name), line, elevation, pass, note)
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
                SiteReachedRow(
                    it.uri,
                    AppText.written(it.name),
                    CragTexts.rowLine(it.climbing),
                    CragTexts.value(it.climbing, it.activeRoutes),
                    pass = false,
                )
            }

    /** The Routes card's title (climbing/route-ticks). */
    val routesTitle: AppText = AppText.named("activity_routes_card")

    /**
     * The ticks [activity]'s Routes card lists (climbing/route-ticks), hardest first ([RouteTexts.cardOrder]); empty when it has none or
     * the viewer isn't admitted to its Ticks tier, which the AppView decides by serving them or not.
     */
    fun routes(activity: ActivityView): List<TickView> = RouteTexts.cardOrder(activity.ticks.orEmpty())

    /** The Routes card's Stat Blocks: Routes, Hardest send (with a send) and New (above zero). */
    fun routeFigures(activity: ActivityView): List<SignFigure> = RouteTexts.cardFigures(activity.ticks.orEmpty())

    /** Whether the Crag card's row is a boulder field's. */
    fun isBoulderField(activity: ActivityView): Boolean = CragTexts.isBoulderField(activity.site?.climbing)

    /** The Venue card's title (sites/venues). */
    val venueTitle: AppText = AppText.named("activity_venue")

    /**
     * The indoor venue [activity] was at, as the Venue card's row (sites/venues): its name, its facilities ("Pool · Ice rink"), and for its
     * owner which of their sessions there it is trailing ("14th" over "your session"); null when the viewer may not see a venue visit.
     */
    fun venue(activity: ActivityView): SiteReachedRow? =
        activity.site
            ?.takeIf { it.kind == SiteKind.VENUE }
            ?.let {
                val session = activity.siteSession?.let { n -> ValueParts(sessionOrdinal(n), AppText.named("venue_your_session")) }
                SiteReachedRow(it.uri, AppText.written(it.name), VenueTexts.rowLine(it.venue), session, pass = false)
            }

    /** The Venue card row's glyph: the venue's lead facility's. */
    fun venueGlyph(activity: ActivityView): VenueGlyph = VenueTexts.leadGlyph(activity.site?.venue)

    /** [n] as an English ordinal: "1st", "2nd", "3rd", "11th", "14th", "22nd". */
    fun sessionOrdinal(n: Int): AppText {
        val suffix =
            when {
                n % HUNDRED in TEEN_FIRST..TEEN_LAST -> "th"
                n % TEN == 1 -> "st"
                n % TEN == 2 -> "nd"
                n % TEN == 3 -> "rd"
                else -> "th"
            }
        return AppText.named("venue_session_ordinal_$suffix", AppText.whole(n))
    }

    /** The Spot card's title (sites/water-spots). */
    val spotTitle: AppText = AppText.named("activity_spot")

    /**
     * The surf or swim spot [activity] visited, as the Spot card's row (sites/water-spots): its name, its kicker and break or water ("Surf
     * · Kite · Spot · Reef"), and the time it spent inside trailing ("1 h 48 min in"), shown only with the visit; null when the viewer may
     * not see a spot visit.
     */
    fun spot(activity: ActivityView): SiteReachedRow? =
        activity.site
            ?.takeIf { SiteKind.isWater(it.kind) }
            ?.let {
                val inside = activity.siteInside?.let { s -> ValueParts(SpotTexts.inside(s.toLong()), AppText.written("")) }
                SiteReachedRow(it.uri, AppText.written(it.name), SpotTexts.rowLine(it.kind, it.water), inside, pass = false)
            }

    /** The Spot card row's glyph. */
    fun spotGlyph(activity: ActivityView): SpotGlyph = activity.site.let { SpotTexts.glyph(it?.kind.orEmpty(), it?.water) }

    /** How far into the activity: "52 min" within the first hour, "1 h 52 min" after it. */
    fun reachedAfter(seconds: Long): AppText {
        val minutes = (seconds.coerceAtLeast(0) / SECONDS_PER_MINUTE).toInt()
        return if (minutes < MINUTES_PER_HOUR) AppText.count("duration_minutes", minutes) else DurationText.hoursMinutes(minutes)
    }

    private const val SECONDS_PER_MINUTE = 60L
    private const val TEN = 10
    private const val HUNDRED = 100
    private const val TEEN_FIRST = 11
    private const val TEEN_LAST = 13
}
