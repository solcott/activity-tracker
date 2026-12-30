package io.github.solcott.activitytracker.app.ui

/** Test tags of the Lengths strip and its sheet (feed/length-editor). */
object ActivityFormLengthsTags {
    const val STRIP = "activity_form_lengths"
    const val CHECK = "activity_form_lengths_check"
    const val ALL = "activity_form_lengths_all"
    const val RESTORE = "activity_form_lengths_restore"
    const val SHEET = "activity_form_lengths_sheet"
    const val LIST = "activity_form_lengths_list"
    const val CHANGE_STROKE = "activity_form_lengths_change_stroke"
    const val SELECT_SEVERAL = "activity_form_lengths_select_several"

    fun row(index: Int): String = "activity_form_lengths_row_$index"
}
