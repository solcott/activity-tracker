package io.github.solcott.activitytracker.app.site

import io.github.solcott.activitytracker.app.boards.BoardChoice
import io.github.solcott.activitytracker.app.boards.RankBoardTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.lexicon.app.RegularsPeriod
import io.github.solcott.activitytracker.lexicon.app.SiteRegularEntry

/** What a dive site's Regulars board offers and says (dive-sites/site-regulars, dev/shared-display-text). */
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
}
