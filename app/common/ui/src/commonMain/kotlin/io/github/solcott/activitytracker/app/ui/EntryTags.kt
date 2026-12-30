package io.github.solcott.activitytracker.app.ui

import io.github.solcott.activitytracker.app.record.EntryFigure

/** Test tags of a manual entry's fields (record/manual-entry). */
object EntryTags {
    const val WHEN = "entry_when"
    const val FIGURES = "entry_figures"
    const val DATE = "entry_date"
    const val START = "entry_start"
    const val HOURS = "entry_hours"
    const val MINUTES = "entry_minutes"
    const val SECONDS = "entry_seconds"
    const val MORE = "entry_more"
    const val LINE = "entry_line"
    const val RESTORE = "entry_restore"
    const val RESTORE_START = "entry_restore_start"
    const val ZONE = "entry_zone"
    const val ZONE_QUESTION = "entry_zone_question"
    const val BY_AMOUNT = "entry_by_amount"
    const val DIRECTION = "entry_direction"
    const val MOVE_HOURS = "entry_move_hours"
    const val MOVE_MINUTES = "entry_move_minutes"

    fun figure(figure: EntryFigure): String = "entry_figure_${figure.name}"
}
