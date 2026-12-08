package io.github.solcott.activitytracker.app.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.runtime.Navigator

/**
 * An edit form's Back (edit gear, edit collection, edit activity): it leaves at once with nothing unsaved or while a save runs, whose
 * result the form no longer waits for, and otherwise asks first ([confirming]), leaving on [discard] and staying on [keepEditing].
 */
@Stable
class DiscardGuard internal constructor(private val navigator: Navigator) {
    /** The "Discard changes?" question is showing. */
    var confirming: Boolean by mutableStateOf(false)
        private set

    /** Back: leaves, or asks while [hasChanges] and nothing is [saving]. */
    fun back(hasChanges: Boolean, saving: Boolean) {
        if (hasChanges && !saving) confirming = true else navigator.pop()
    }

    /** Leaves without saving, from the question. */
    fun discard() {
        confirming = false
        navigator.pop()
    }

    /** Back to the form, from the question. */
    fun keepEditing() {
        confirming = false
    }

    /** The question's answer: [discard] when [discarding], else [keepEditing]. */
    fun answer(discarding: Boolean) {
        if (discarding) discard() else keepEditing()
    }
}

/** The [DiscardGuard] for a form that leaves through [navigator]. */
@Composable fun rememberDiscardGuard(navigator: Navigator): DiscardGuard = remember(navigator) { DiscardGuard(navigator) }
