package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.gear.GearSamples
import io.github.solcott.activitytracker.app.gear.GearState
import io.github.solcott.activitytracker.app.gear.GearUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun GearLoaded() {
    ScreenPreview { GearUi(GearSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun GearStates(@PreviewParameter(GearStates::class) state: GearState) {
    ScreenPreview { GearUi(state) }
}

class GearStates : OtherSamples<GearState>(GearSamples.all + GearSamples.variants.filterKeys { it in SHOWN_VARIANTS })

/** The variants with a layout of their own: the components card, a component's Mounted on, skis led by vertical, and a thin ledger. */
private val SHOWN_VARIANTS = setOf("components", "chain", "mountedChain", "skis", "shoes")
