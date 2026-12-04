package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * A setting saved as soon as it changes: the new value shows at once ([pending], over what is stored) and drops back if the save fails. One
 * save at a time, under [key] in [flights]: a change made while one runs is dropped rather than shown unsaved, so the UI disables the
 * control while [saving].
 */
@Stable
class OptimisticSetting<T : Any> internal constructor(private val flights: SingleFlight, private val key: Any) {
    /** The value being saved, or null while none is. */
    var pending: T? by mutableStateOf(null)
        private set

    val saving: Boolean
        get() = flights.isRunning(key)

    /** What shows: the value being saved, else [stored]. */
    fun shown(stored: T?): T? = pending ?: stored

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
            } finally {
                pending = null
            }
        }
        return true
    }
}

/** An [OptimisticSetting] saving under [key] in [flights]. */
@Composable
fun <T : Any> rememberOptimisticSetting(flights: SingleFlight, key: Any): OptimisticSetting<T> =
    remember(flights, key) { OptimisticSetting(flights, key) }

/** An [OptimisticSetting] for a class that holds one outside composition, saving under [key] in [flights]. */
fun <T : Any> optimisticSettingOf(flights: SingleFlight, key: Any): OptimisticSetting<T> = OptimisticSetting(flights, key)
