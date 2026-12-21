package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.onboarding.OnboardingSamples
import io.github.solcott.activitytracker.app.onboarding.OnboardingState
import io.github.solcott.activitytracker.app.onboarding.OnboardingUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun OnboardingWelcome() {
    ScreenPreview { OnboardingUi(OnboardingSamples.welcome) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun OnboardingStates(@PreviewParameter(OnboardingStates::class) state: OnboardingState) {
    ScreenPreview { OnboardingUi(state) }
}

class OnboardingStates :
    OtherSamples<OnboardingState>(
        OnboardingSamples.all + OnboardingSamples.variants.filterKeys { it in setOf("welcomeAlone", "bioTooLong", "reading") },
    )
