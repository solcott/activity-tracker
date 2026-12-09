package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Stable

/**
 * An edit form's state whose Back asks before dropping unsaved changes (zones, a sport's zones, edit profile, edit gear, edit a gear
 * collection, edit activity): whether "Discard changes?" is showing, and the three answers, each sending the form's own event, so one
 * dialog (and the iOS app's `unsavedEditor`) serves every form.
 */
@Stable
interface DiscardsChanges {
    /** The "Discard changes?" question is showing. */
    val confirmDiscard: Boolean

    /** Leaves, or asks first ([confirmDiscard]) when there are unsaved changes. */
    fun back()

    /** Leaves without saving, from the question. */
    fun discard()

    /** Back to the form, from the question. */
    fun keepEditing()
}
