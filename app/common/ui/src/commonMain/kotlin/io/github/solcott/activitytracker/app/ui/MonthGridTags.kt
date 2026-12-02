package io.github.solcott.activitytracker.app.ui

import kotlinx.datetime.LocalDate

/** The test tags of a month grid's parts. */
object MonthGridTags {
    const val GRID = "month_grid"

    fun day(day: LocalDate) = "month_grid_day_$day"
}
