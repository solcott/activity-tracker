package io.github.solcott.activitytracker.app.onboarding

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.visibility.VisibilityFields
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertTrue

/** Every string onboarding's texts choose exists (dev/shared-display-text): `SharedTextNamesTest` can't see a feature's contracts. */
class OnboardingTextNamesTest {
    private val chosen: List<AppText>
        get() {
            val followers = VisibilityFields(activity = Visibility.FOLLOWERS)
            val explanations = listOf(VisibilityFields(), followers).map(OnboardingTexts::audienceExplanation)
            val locked = listOf(true, false).map { VisibilityFields(canChoose = false, spacesUnsupported = it) }
            return listOf(OnboardingTexts.step(1, 2)) +
                OnboardingTexts.audienceOptions(followers).flatMap { listOfNotNull(it.title, it.line) } +
                explanations.flatMap { listOfNotNull(it.line, it.more) } +
                locked.mapNotNull(OnboardingTexts::audienceLocked)
        }

    @Test
    fun everyNameTheOnboardingTextsChooseHasItsString() {
        val missing = chosen.flatMap(::names).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
