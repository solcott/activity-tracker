package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.record.ManualActivitySamples
import io.github.solcott.activitytracker.app.record.ManualActivityState
import io.github.solcott.activitytracker.app.record.ManualActivityUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ManualActivityLoaded() {
    ScreenPreview { ManualActivityUi(ManualActivitySamples.all.loaded()) }
}

/** A climb with its crag and routes (record/manual-entry): the sport's strips in a card of their own. */
@PreviewTest
@PreviewTallPhoneSize
@Preview(name = "dark", widthDp = 400, heightDp = 1600, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "large-text", widthDp = 400, heightDp = 2200, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Preview(name = "wide", widthDp = 900, heightDp = 1200, device = SCREENSHOT_DEVICE)
@Composable
private fun ManualActivityClimb() {
    ScreenPreview { ManualActivityUi(ManualActivitySamples.variants.getValue("climb")) }
}

/** The other sports' strips, tall enough to reach them: a pool swim's Venue, a dive's site, and names too long for a line. */
@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun ManualActivityPlaces(@PreviewParameter(ManualActivityPlaces::class) state: ManualActivityState) {
    ScreenPreview { ManualActivityUi(state) }
}

class ManualActivityPlaces :
    OtherSamples<ManualActivityState>(ManualActivitySamples.variants.filterKeys { it in setOf("poolSwim", "dive", "longPlaces") })

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ManualActivityStates(@PreviewParameter(ManualActivityStates::class) state: ManualActivityState) {
    ScreenPreview { ManualActivityUi(state) }
}

class ManualActivityStates :
    OtherSamples<ManualActivityState>(
        ManualActivitySamples.all + ManualActivitySamples.variants.filterKeys { it in SHOWN },
    )

private val SHOWN =
    setOf(
        "mustChoose",
        "permissionsSignInAgain",
        "strength",
        "moreFigures",
        "figuresWrong",
        "everyFigureWrong",
        "imperial",
    )
