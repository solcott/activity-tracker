package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.edit.EditActivitySamples
import io.github.solcott.activitytracker.app.ui.ActivityFormTicksStrip
import io.github.solcott.activitytracker.app.ui.TickSheetContent
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup

/** Add route and the tick sheet are taller than a component's frame: light and dark at a phone's width, tall enough to show them whole. */
@Preview(name = "light", widthDp = 400, heightDp = 1000, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 1000, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
private annotation class PreviewTallComponent

/** The Routes strip opened in the About card (climbing/route-ticks): Alice's three ticks, each with its grade chip, then Add route. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityFormTicksStripOpen() {
    ComponentPreview {
        AppGroup(top = 0.dp, inset = 0.dp) {
            ActivityFormTicksStrip(EditActivitySamples.ticksField, isOpen = true, enabled = true, onToggle = {})
        }
    }
}

/** Add route open: Left Flank's routes under their grade bands, below the search, Add a missing route at the foot. */
@PreviewTest
@PreviewTallComponent
@Composable
private fun ActivityFormTicksAddRoute() {
    ComponentPreview {
        AppGroup(top = 0.dp, inset = 0.dp) {
            ActivityFormTicksStrip(EditActivitySamples.ticksAdding, isOpen = true, enabled = true, onToggle = {})
        }
    }
}

/** The tick sheet for a new tick: Redpoint chosen, Felt like a grade under the given 5.11c, a note. */
@PreviewTest
@PreviewTallComponent
@Composable
private fun TickSheetNew() {
    ComponentPreview { TickSheetContent(EditActivitySamples.tickSheetNew, {}) }
}

/** The tick sheet over an existing pinkpoint: More… open, Done, Remove. */
@PreviewTest
@PreviewTallComponent
@Composable
private fun TickSheetExisting() {
    ComponentPreview { TickSheetContent(EditActivitySamples.tickSheetExisting, {}) }
}
