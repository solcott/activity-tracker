package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.app.boards.BoardChoice
import io.github.solcott.activitytracker.app.segment.VenueGlyph
import io.github.solcott.activitytracker.app.segment.VenueTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewerVisits
import io.github.solcott.activitytracker.lexicon.app.VenueSport

/**
 * One row of a venue's Sports here card (sites/venues): the [sport]'s icon and [title], the facility it is done on as its [line] ("Pool 50
 * m"), and its visits trailing ("3,880 visits").
 */
@Immutable
data class VenueSportRow(val sport: String, val title: AppText, val line: AppText?, val glyph: VenueGlyph, val visits: AppText) {
    /** The sport as the icon both UIs draw. */
    val icon: ActivityType
        get() = ActivityType(sport)
}

/** What a venue's page says (sites/venues, dev/shared-display-text): Your sessions here, Sports here, the sport choice and Regulars. */
object VenuePageTexts {
    /** The most sports the sport choice shows as segments; more take a menu. */
    const val MAX_SEGMENTS = 4

    /** The lead card's title. */
    val yourSessionsTitle: AppText = AppText.named("venue_your_sessions")

    /** The Sports here card's title. */
    val sportsTitle: AppText = AppText.named("venue_sports_here")

    /** The sport choice's label, for a screen reader and the menu's chip. */
    val sportChoiceLabel: AppText = AppText.named("venue_sport_choice")

    /** The venue's sign figures: Visits, This year and Athletes, each left out when zero or unknown, as a summit's. */
    fun figures(site: SiteView) = SitePageTexts.summitFigures(site.visitCounts)

    /** Your sessions here as Stat Blocks: how many sessions, the first and the latest, as a summit's log reads them. */
    fun yourSessionFigures(visits: SiteViewerVisits) =
        SitePageTexts.yourVisitFigures(visits).let { figures ->
            listOf(figures[0].copy(label = AppText.named("venue_your_sessions_count"))) + figures.drop(1)
        }

    /** Sports here's rows: each served sport with visits, most first, with the facility of [site] it is done on. */
    fun sportRows(site: SiteView): List<VenueSportRow> =
        site.venueSports.orEmpty().filter { it.visits > 0 }.sortedByDescending(VenueSport::visits).map { row(it, site) }

    private fun row(sport: VenueSport, site: SiteView): VenueSportRow {
        val facility = VenueTexts.facilityFor(sport.sport, site.record.venue)
        return VenueSportRow(
            sport = sport.sport,
            title = LabelText.sport(sport.sport),
            line = facility?.let { VenueTexts.chipWord(it, site.record.venue) },
            glyph = VenueTexts.glyph(facility),
            visits = AppText.count("site_visits", sport.visits),
        )
    }

    /**
     * The sport choice over [sports]: All, then each sport, [chosen] marked; null with fewer than two sports, when there is nothing to
     * narrow.
     */
    fun sportChoice(sports: List<String>, chosen: String?): BoardChoice? =
        sports.takeIf { it.size > 1 }?.let { BoardChoice.orAll(AppText.named("venue_sport_all"), it, chosen, LabelText::sport) }

    /**
     * The sport a venue's page narrows to after choosing [chosen]: it, or All for null, when [site]'s Sports here lists it; else [current],
     * so a stale choice can't narrow the page to nothing.
     */
    fun chosenSport(site: SiteView?, chosen: String?, current: String?): String? =
        if (chosen == null || site?.venueSports.orEmpty().any { it.sport == chosen }) chosen else current

    /** Whether a choice over [sports] is a segmented control (two to [MAX_SEGMENTS] sports) rather than a menu. */
    fun segmented(sports: Int): Boolean = sports in 2..MAX_SEGMENTS

    /** The Regulars card's title: "Regulars", or "Regulars · Swim" while a sport narrows it. */
    fun regularsTitle(sport: String?): AppText =
        sport?.let { AppText.named("venue_regulars_sport", LabelText.sport(it)) } ?: AppText.named("venue_regulars")

    /** The Regulars card's link to the whole board. */
    val allRegulars: AppText = AppText.named("venue_regulars_all")

    /** The Regulars card with no one on it. */
    val regularsNone: AppText = AppText.named("venue_regulars_none")
}
