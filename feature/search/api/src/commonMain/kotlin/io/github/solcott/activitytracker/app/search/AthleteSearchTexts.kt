package io.github.solcott.activitytracker.app.search

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic

/** What the Search tab says that follows a rule, chosen here for the shared and the native UI (dev/shared-display-text). */
object AthleteSearchTexts {
    /** The tab's title: finding athletes, or the tab's own name while it browses segments or dive sites. */
    fun title(mode: SearchMode): AppText =
        AppText.named(
            when (mode) {
                SearchMode.Athletes -> "search_title"
                SearchMode.Segments,
                SearchMode.DiveSites -> "search_tab_title"
            },
        )

    /** A mode's name in the switch between them. */
    fun mode(mode: SearchMode): AppText =
        AppText.named(
            when (mode) {
                SearchMode.Athletes -> "search_mode_athletes"
                SearchMode.Segments -> "search_mode_segments"
                SearchMode.DiveSites -> "search_mode_dive_sites"
            },
        )

    /** What to type, while nothing is typed and there are no recent searches; null once there is a query, or while Recent shows. */
    fun prompt(state: AthleteSearchState): AppText? = if (state.beforeTyping && !state.showsRecent) AppText.named("search_prompt") else null

    /** The recent searches' heading. */
    val recent: AppText = AppText.named("search_recent")

    /** Clear, beside [recent]'s heading. */
    val clearRecent: AppText = AppText.named("search_recent_clear")

    /** A recent search's remove action, naming whom: "Remove Bob from recent searches". */
    fun removeRecent(account: ProfileViewBasic): AppText = AppText.named("search_recent_remove", LabelText.shownName(account))

    /** That nothing matched the query, as typed but trimmed, for when the results are empty; null before a query, which shows [prompt]. */
    fun empty(state: AthleteSearchState): AppText? {
        val query = state.query.text.trim().toString()
        return if (query.isEmpty()) null else AppText.named("search_no_results", AppText.written(query))
    }
}
