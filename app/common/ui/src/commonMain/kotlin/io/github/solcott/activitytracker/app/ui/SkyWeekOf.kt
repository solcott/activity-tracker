package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.ui.adaptive.SkyDay
import io.github.solcott.activitytracker.app.ui.adaptive.SkyWeek
import io.github.solcott.activitytracker.app.week.SkyDayText
import io.github.solcott.activitytracker.app.week.SkyWeekTexts
import io.github.solcott.activitytracker.data.activity.WeekSummary
import kotlinx.collections.immutable.toImmutableList

/**
 * The athlete's [summary] as the web sky's ranges (ui/web-shell), its texts resolved: the feed's and their own profile's `AppTopBar` takes
 * it. Null with no week yet or no activity in either week, so the sky keeps its default ranges.
 */
@Composable
fun skyWeekOf(summary: WeekSummary?): SkyWeek? {
    if (summary == null || !SkyWeekTexts.shows(summary)) return null
    return SkyWeek(
        thisWeek = SkyWeekTexts.thisWeek(summary).map { it.resolved() }.toImmutableList(),
        lastWeek = SkyWeekTexts.lastWeek(summary).map { it.resolved() }.toImmutableList(),
        description = SkyWeekTexts.description(summary).string(),
    )
}

@Composable private fun SkyDayText.resolved() = SkyDay(label.string(), minutes, text.string(), toCome)
