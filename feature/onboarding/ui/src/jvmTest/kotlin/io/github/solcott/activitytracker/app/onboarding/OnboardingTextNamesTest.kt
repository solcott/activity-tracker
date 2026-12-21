package io.github.solcott.activitytracker.app.onboarding

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every string onboarding's texts choose exists (dev/shared-display-text): `SharedTextNamesTest` can't see a feature's contracts. */
class OnboardingTextNamesTest {
    @Test
    fun everyNameTheOnboardingTextsChooseHasItsString() {
        val missing = listOf(OnboardingTexts.step(1, 2)).flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
