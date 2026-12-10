package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Stable
import io.github.solcott.activitytracker.app.text.AppText

/**
 * A form's state whose bar publishes something new (DESIGN.md "Save bar", its create form): what the bar says, its one filled action and
 * whether it can be pressed, so one bar draws any of them on both platforms. [SavesChanges] is its twin for an edit of something saved.
 */
@Stable
interface PublishesNew {
    /** The bar's first line: what it makes ("Saves your ride", "Publishes the site"). */
    val publishTitle: AppText

    /** The bar's second line: the parts it makes it from, or why it can't yet; null for a bar with one line. */
    val publishLine: AppText?

    /** The filled action's label (Save, Publish, Join, Submit), its running form while [publishing]. */
    val publishLabel: AppText

    /** The bar's action is running. */
    val publishing: Boolean

    /** The bar's action can be pressed. */
    val canPublish: Boolean
}
