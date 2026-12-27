package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.detail.ActivityDetailSamples
import io.github.solcott.activitytracker.app.detail.SegmentEffortsCard
import io.github.solcott.activitytracker.app.detail.TrackSessionsCard
import io.github.solcott.activitytracker.app.segment.LapTrackSamples
import kotlinx.collections.immutable.toImmutableList

/** A whole trail over its two stretches. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun SegmentEffortsCardStretches() {
    ComponentPreview { SegmentEffortsCard(ActivityDetailSamples.nestedSegments.take(1).toImmutableList(), onOpen = {}) }
}

/** A lone effort, then parent trails nested two deep. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun SegmentEffortsCardParentTrails() {
    ComponentPreview { SegmentEffortsCard(ActivityDetailSamples.nestedSegments.drop(1).toImmutableList(), onOpen = {}) }
}

/** A ride somewhere new: every segment a first time, one in the top 3. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun SegmentEffortsCardFirstTimes() {
    ComponentPreview { SegmentEffortsCard(ActivityDetailSamples.firstTimeSegments, onOpen = {}) }
}

/** Marks at a large text size, wrapping under long names. */
@PreviewTest
@Preview(name = "large-text", widthDp = 400, heightDp = 1_100, fontScale = 2f, device = SCREENSHOT_DEVICE)
@Composable
private fun SegmentEffortsCardLargeText() {
    ComponentPreview { SegmentEffortsCard(ActivityDetailSamples.nestedSegments.take(1).toImmutableList(), onOpen = {}) }
}

/**
 * The activity page's Tracks card (segments/lap-tracks): a running track's best lap with PR and rank, a kart circuit's best lap, and a pump
 * track's time on the track, each with its sign's swatch.
 */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun TrackSessionsCardDay() {
    ComponentPreview { TrackSessionsCard(LapTrackSamples.trackSessions, onOpen = {}) }
}
