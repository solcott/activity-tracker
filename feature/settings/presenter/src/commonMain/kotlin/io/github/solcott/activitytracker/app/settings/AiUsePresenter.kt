package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.rememberOptimisticSetting
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.AiPreferenceRepository
import io.github.solcott.activitytracker.data.profile.AiPreferences
import io.github.solcott.activitytracker.data.profile.AiUses
import io.github.solcott.uistate.circuit.produceRetainedContentState
import io.github.solcott.uistate.hasLoaded

private const val SAVE = "save"

/**
 * Settings → AI use (profile/ai-preference): read on opening, as another app or device may have changed it, and saved as soon as a choice
 * is made, the new value showing at once and dropping back if the save can't be queued. One save at a time.
 */
@CircuitInject(AiUseScreen::class, SessionScope::class)
@Composable
fun AiUsePresenter(navigator: Navigator, repository: AiPreferenceRepository): AiUseState {
    var error by remember { mutableStateOf<UiError?>(null) }
    val reload = rememberReload()
    val flights = rememberSingleFlight()
    val setting = rememberOptimisticSetting<AiPreferences>(flights, SAVE, keepSaved = true)
    val stored = produceRetainedContentState(AiPreferences(), reload.key) { repository.preferencesOutcome() }
    val shown = stored.mapContent { setting.shown(it) ?: it }

    fun save(uses: AiUses?) {
        val current = shown.data
        if (setting.saving || !shown.hasLoaded) return
        val next = current.copy(ours = uses?.takeUnless { it.isEmpty }, varies = false)
        if (next == current) return
        error = null
        setting.save(next, UiError.Kind.SaveSettings, { error = it }) { repository.set(uses) }
    }

    return AiUseState(preferences = shown, saving = setting.saving, error = error) { event ->
        when (event) {
            AiUseEvent.Back -> navigator.pop()
            AiUseEvent.Retry -> reload.retry()
            is AiUseEvent.Chosen -> save(AiUseTexts.usesFor(event.key))
            is AiUseEvent.UseChanged -> save((shown.data.ours ?: AiUses()).with(event.use, event.allow))
        }
    }
}
