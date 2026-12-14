package io.github.solcott.activitytracker.data.feedstate

import io.github.solcott.activitytracker.lexicon.app.TickSummary
import io.github.solcott.activitytracker.lexicon.app.TickView

/**
 * The ticks an athlete's edit gave an activity (climbing/route-ticks), as their own views show them until the AppView serves them: each
 * tick with its route, and the summary the feed card reads.
 */
data class ShownTicks(val views: List<TickView>, val summary: TickSummary)
