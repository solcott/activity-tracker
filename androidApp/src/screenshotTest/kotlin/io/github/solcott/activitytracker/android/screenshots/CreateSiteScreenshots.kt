package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.site.CreateSiteSamples
import io.github.solcott.activitytracker.app.site.CreateSiteState
import io.github.solcott.activitytracker.app.site.CreateSiteUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun CreateDiveSiteLoaded() {
    ScreenPreview { CreateSiteUi(CreateSiteSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun CreateDiveSiteStates(@PreviewParameter(CreateDiveSiteStates::class) state: CreateSiteState) {
    ScreenPreview { CreateSiteUi(state) }
}

class CreateDiveSiteStates : OtherSamples<CreateSiteState>(CreateSiteSamples.all)

/** The other strips open, the allowance reached, a failed check and publishing (DESIGN.md "Save bar"). */
@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun CreateDiveSiteVariants(@PreviewParameter(CreateDiveSiteVariantStates::class) state: CreateSiteState) {
    ScreenPreview { CreateSiteUi(state) }
}

class CreateDiveSiteVariantStates :
    OtherSamples<CreateSiteState>(
        CreateSiteSamples.variants.filterKeys {
            it in setOf("nameOpen", "visibilityOpen", "limitReached", "checkFailed", "publishing", "createSpot")
        },
    )
