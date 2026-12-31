package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.boards.BoardChoice
import io.github.solcott.activitytracker.app.boards.RankBoardTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.lexicon.app.RegularsPeriod
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRegularEntry

/** What a dive site's Regulars board offers and says (sites/site-regulars, dev/shared-display-text). */
object SiteRegularsTexts {
    /** All time, This year or Last year, a [RegularsPeriod] value [chosen]. */
    fun period(chosen: String): BoardChoice =
        BoardChoice.of(RegularsPeriod.all, chosen, narrows = true, label = RankBoardTexts::periodLabel)

    /** "Reached" the day an entry reached its count. */
    fun reached(entry: SiteRegularEntry): AppText = RankBoardTexts.reached(DateText.isoDate(entry.reachedOn))

    /** An entry's count: "31 dives". */
    fun visits(entry: SiteRegularEntry): AppText = visits(entry.visits)

    /** A count of dives: "31 dives", grouped from a thousand (ui/number-format). */
    fun visits(count: Int): AppText = AppText.count("dive_site_visits", count)

    /** A count of visits to a site of [kind]: dives at a dive site ("31 dives"), visits elsewhere ("31 visits"). */
    fun visits(count: Int, kind: String): AppText = if (kind == SiteKind.DIVE) visits(count) else AppText.count("site_visits", count)

    /** The word after a count of visits drawn on its own, as the winner's band draws it: "dives", or "visits" elsewhere. */
    fun visitsUnit(count: Int, kind: String): AppText =
        AppText.plural(if (kind == SiteKind.DIVE) "dive_site_visits_unit" else "site_visits_unit", count.toLong())

    /** The board with no one on it at a site of [kind]: no one has dived here, or at a summit or pass no one has been here, this period. */
    fun empty(kind: String): AppText = AppText.named(if (kind == SiteKind.DIVE) "dive_site_regulars_empty" else "summit_regulars_empty")
}
