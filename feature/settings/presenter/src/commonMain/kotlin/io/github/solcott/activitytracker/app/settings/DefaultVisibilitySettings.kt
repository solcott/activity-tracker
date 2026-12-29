package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.optimisticSettingOf
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.app.visibility.fieldsOf
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.VisibilityChoice

/**
 * The default visibilities in Settings: read again on opening (another device may have changed them), and saved as soon as one changes,
 * showing at once. A save is queued (data/outbox), so it returns at once, also offline; one that can't be queued (a session that can't
 * reach the athlete's spaces) reverts and says why. One save at a time: a change sent while one is queuing is dropped rather than shown
 * unsaved.
 */
@Stable
class DefaultVisibilitySettings
internal constructor(private val defaults: ActivityDefaults, flights: SingleFlight, private val onError: (UiError?) -> Unit) {
    /** What was read or last saved; null until read. */
    internal var stored by mutableStateOf<VisibilityChoice?>(null)

    private val setting = optimisticSettingOf<VisibilityChoice>(flights, KEY)

    private val shown: VisibilityChoice?
        get() = setting.shown(stored)

    val fields: VisibilityFields?
        get() = shown?.let { fieldsOf(it, defaults.canChoose, ::onEvent, spacesUnsupported = defaults.spacesUnsupported) }

    val saving: Boolean
        get() = setting.saving

    /** Reads the defaults again; false when they aren't known after it. A session that can't choose any starts activities as Public. */
    internal suspend fun read(): Boolean {
        stored = if (defaults.canChoose) defaults.refresh() else VisibilityChoice.PUBLIC
        return stored != null
    }

    fun onEvent(event: VisibilityEvent) {
        val shown = shown ?: return
        save(
            when (event) {
                is VisibilityEvent.ActivityChanged -> shown.withActivity(event.visibility)
                is VisibilityEvent.CategoryChanged -> shown.withCategory(event.category, event.visibility)
                // The defaults are what those apply, so the defaults page offers neither.
                VisibilityEvent.MatchActivity,
                VisibilityEvent.UseDefaults -> shown
                // The defaults page offers no club feed switch; Settings → Clubs holds that default.
                is VisibilityEvent.ClubsShownChanged -> shown
            },
        )
    }

    private fun save(choice: VisibilityChoice) {
        val before = shown ?: return
        if (choice == before || !defaults.canChoose || saving) return
        onError(null)
        // Saved capped, but shown as chosen, so narrowing the activity and widening it again gives the categories back.
        setting.save(choice, UiError.Kind.SaveSettings, onError) {
            defaults.save(choice)
            stored = choice
        }
    }

    private companion object {
        /** Every default saves as one. */
        val KEY = VisibilityEvent::class
    }
}

@Composable
internal fun rememberDefaultVisibilitySettings(
    defaults: ActivityDefaults,
    flights: SingleFlight,
    onError: (UiError?) -> Unit,
): DefaultVisibilitySettings = remember { DefaultVisibilitySettings(defaults, flights, onError) }
