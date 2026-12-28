package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.edit.EditActivitySamples
import io.github.solcott.activitytracker.app.record.ManualActivitySamples
import io.github.solcott.activitytracker.app.ui.ActivityFormCragStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard

/**
 * The Crag strip opened in the About card's strip card (sites/crags): the crags near the track, nearest first with the track's pick marked,
 * then None, the athlete's pick chosen, and the search under them.
 */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityFormCragStripOpen() {
    ComponentPreview { AppStripCard { ActivityFormCragStrip(EditActivitySamples.cragField, isOpen = true, enabled = true, onToggle = {}) } }
}

/** With no track (record/manual-entry): the athlete's own crags under Your crags. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityFormCragStripYours() {
    ComponentPreview {
        AppStripCard { ActivityFormCragStrip(ManualActivitySamples.yourCrags, isOpen = true, enabled = true, onToggle = {}) }
    }
}

/** An athlete who has never been to a crag: None and the search. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityFormCragStripNone() {
    ComponentPreview { AppStripCard { ActivityFormCragStrip(ManualActivitySamples.noCrags, isOpen = true, enabled = true, onToggle = {}) } }
}
