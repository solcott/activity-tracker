package io.github.solcott.activitytracker.app.search

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic

/** What Find athletes says that follows a rule, chosen here for the shared and the native UI (dev/shared-display-text). */
object AthleteSearchTexts {
    /** The page's title, and what every way to it is called: "Find athletes". */
    val title: AppText = AppText.named("search_title")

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
