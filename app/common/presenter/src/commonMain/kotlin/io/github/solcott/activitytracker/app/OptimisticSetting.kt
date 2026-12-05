package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained

/**
 * A setting saved as soon as it changes: the new value shows at once ([pending], over what is stored) and drops back if the save fails. One
 * save at a time, under [key] in [flights]: a change made while one runs is dropped rather than shown unsaved, so the UI disables the
 * control while [saving]. Settings sharing a key save one at a time between them. With [keepSaved], a saved value keeps showing over what
 * is stored ([saved]), for a store that doesn't catch up until it's read again.
 */
@Stable
class OptimisticSetting<T : Any>
internal constructor(
    private val flights: SingleFlight,
    private val key: Any,
    private val keepSaved: Boolean = false,
    savedState: MutableState<T?> = mutableStateOf(null),
) {
    /** The value being saved, or null while none is. */
    var pending: T? by mutableStateOf(null)
        private set

    /** The last value saved, with [keepSaved]; null without it or before a save. */
    var saved: T? by savedState
        private set

    val saving: Boolean
        get() = flights.isRunning(key)

    /** What shows: the value being saved, else the last one saved, else [stored]. */
    fun shown(stored: T?): T? = pending ?: saved ?: stored

    /** Records [value] as saved by another setting's write that changed this one too; only kept with [keepSaved]. */
    fun savedElsewhere(value: T) {
        if (keepSaved) saved = value
    }

    /**
     * Shows [value] and runs [write], whose failure goes to [onError] as [uiErrorOf] of [kind]; what follows a success goes at the end of
     * [write]. Returns false, saving nothing, while another save runs.
     */
    fun save(value: T, kind: UiError.Kind, onError: (UiError) -> Unit, write: suspend () -> Unit): Boolean {
        if (saving) return false
        pending = value
        flights.launchAction(key, kind, onError) {
            try {
                write()
                if (keepSaved) saved = value
            } finally {
                pending = null
            }
        }
        return true
    }
}

/**
 * An [OptimisticSetting] saving under [key] in [flights]. With [keepSaved] it shows what it saved over what is stored, kept while the
 * screen is on its stack.
 */
@Composable
fun <T : Any> rememberOptimisticSetting(flights: SingleFlight, key: Any, keepSaved: Boolean = false): OptimisticSetting<T> {
    val saved = rememberRetained { mutableStateOf<T?>(null) }
    return remember(flights, key, keepSaved) { OptimisticSetting(flights, key, keepSaved, saved) }
}

/** An [OptimisticSetting] for a class that holds one outside composition, saving under [key] in [flights]. */
fun <T : Any> optimisticSettingOf(flights: SingleFlight, key: Any): OptimisticSetting<T> = OptimisticSetting(flights, key)
