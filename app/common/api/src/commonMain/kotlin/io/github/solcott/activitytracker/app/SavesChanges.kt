package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Stable
import io.github.solcott.activitytracker.app.text.AppText

/**
 * A form's state whose save bar names what's unsaved (edit activity, edit gear, edit a gear collection): what the bar says and whether its
 * Save can be pressed, so one bar draws any of them.
 */
@Stable
interface SavesChanges {
    /** The bar's first line: how many changes, or that there are none. */
    val changesTitle: AppText

    /** The bar's second line: the changes by name. */
    val changesLine: AppText

    /** A save is running. */
    val saving: Boolean

    /** Save can be pressed. */
    val canSave: Boolean
}
