package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar

/** The save bar with two changes, with nothing to save, and as the side pane's card (DESIGN.md "Save bar"). */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun SaveBars() {
    ComponentPreview {
        AppSaveBar("2 changes", "Title, Who sees it", "Save", onSave = {})
        AppSaveBar("No changes", "Nothing to save yet", "Save", onSave = {}, enabled = false)
        AppSaveBar("1 change", "Sport", "Save", onSave = {}, inPane = true)
    }
}

/** The save bar's publish form on a create form: ready, unavailable with its reason, and publishing (DESIGN.md "Save bar"). */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun PublishBars() {
    ComponentPreview {
        AppSaveBar("Publishes the site", "Ring, centre, name · for anyone to reuse", "Publish", onSave = {})
        AppSaveBar("Publishes the site", "Name the site to publish", "Publish", onSave = {}, enabled = false)
        AppSaveBar(
            "Publishes the segment",
            "Line and name · public whatever this activity's visibility",
            "Publishing…",
            onSave = {},
            enabled = false,
            busy = true,
        )
    }
}
