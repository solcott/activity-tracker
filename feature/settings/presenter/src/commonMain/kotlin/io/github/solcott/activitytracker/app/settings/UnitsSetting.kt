package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository

/**
 * The units choice, as Settings' list and its search both change it: saved as soon as it changes. The repository updates optimistically, so
 * the choice shows at once and reverts if the save fails. One save at a time.
 */
@Stable
class UnitsSetting
internal constructor(
    private val repository: UnitsRepository,
    private val current: State<UnitSystem>,
    private val flights: SingleFlight,
    private val onError: (UiError?) -> Unit,
) {
    val units: UnitSystem
        get() = current.value

    val saving: Boolean
        get() = flights.isRunning(KEY)

    fun set(units: UnitSystem) {
        if (units == this.units || saving) return
        onError(null)
        flights.launchAction(KEY, UiError.Kind.SaveSettings, onError = onError) { repository.set(units) }
    }

    private companion object {
        val KEY = SettingsEvent.UnitsChanged::class
    }
}

@Composable
internal fun rememberUnitsSetting(repository: UnitsRepository, flights: SingleFlight, onError: (UiError?) -> Unit): UnitsSetting {
    val current = remember(repository) { repository.units }.collectAsState()
    return remember(repository, current, flights) { UnitsSetting(repository, current, flights, onError) }
}
