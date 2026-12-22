package io.github.solcott.activitytracker.app.settings

import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.data.profile.AiPreferences
import io.github.solcott.activitytracker.data.profile.AiUses
import io.github.solcott.dataresult.DataError

/** Settings → AI use (profile/ai-preference): AI use not allowed, in each loading state, and the page's other cases. */
object AiUseSamples {
    private val notAllowed = AiPreferences(ours = AiUses.every(false))

    val all: Map<String, AiUseState>
        get() = contentSamples(AiPreferences(), notAllowed) { AiUseState(it) }

    /**
     * Beyond [all]: no preference yet, allowed, one use apart (Mixed, Advanced shows each), another app's account-wide preference, a save
     * running and a save that failed.
     */
    val variants: Map<String, AiUseState>
        get() =
            mapOf(
                "noPreference" to AiUseState(ContentStates.loaded(AiPreferences())),
                "allowed" to AiUseState(ContentStates.loaded(AiPreferences(ours = AiUses.every(true)))),
                "mixed" to AiUseState(ContentStates.loaded(AiPreferences(ours = AiUses(training = false, inference = true, false, false)))),
                "accountWide" to
                    AiUseState(
                        ContentStates.loaded(
                            AiPreferences(ours = AiUses.every(false), accountWide = AiUses(training = false, inference = true)),
                        ),
                    ),
                "saving" to AiUseState(ContentStates.loaded(notAllowed), saving = true),
                "saveFailed" to AiUseState(ContentStates.loaded(notAllowed), error = UiError(UiError.Kind.SaveSettings, DataError.Network)),
            )
}
