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
 * it. A page that [expects] the week gets [SkyWeek.Pending] until it loads, so the week rises from flat ground rather than replacing the
 * default ranges; null, which keeps the default ranges, when it doesn't expect one or the week has no activity in either half.
 */
@Composable
fun skyWeekOf(summary: WeekSummary?, expects: Boolean = true): SkyWeek? =
    when {
        summary == null -> SkyWeek.Pending.takeIf { expects }
        !SkyWeekTexts.shows(summary) -> null
        else ->
            SkyWeek(
                thisWeek = SkyWeekTexts.thisWeek(summary).map { it.resolved() }.toImmutableList(),
                lastWeek = SkyWeekTexts.lastWeek(summary).map { it.resolved() }.toImmutableList(),
                description = SkyWeekTexts.description(summary).string(),
                lastWeekLabel = SkyWeekTexts.lastWeekLabel.string(),
                lastWeekDay = SkyWeekTexts.lastWeekDay(summary),
            )
    }

@Composable private fun SkyDayText.resolved() = SkyDay(label.string(), minutes, text.string(), toCome, initial.string(), today)
