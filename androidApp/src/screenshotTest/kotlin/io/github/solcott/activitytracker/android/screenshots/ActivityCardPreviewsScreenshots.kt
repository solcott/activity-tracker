package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.activitylist.ActivityCardSamples
import io.github.solcott.activitytracker.app.ui.ActivityCard
import io.github.solcott.activitytracker.lexicon.app.ActivityView

/** The feed card's previews (feed/feed-cards), one card each, so none is cut off by the preview's frame. */
@Composable
private fun PreviewCard(activity: ActivityView) {
    ComponentPreview { ActivityCard(activity, onClick = {}, onAuthorClick = null, onLike = null, onOpenMedia = {}) }
}

/** A card with a map and a preview under it, taller than a component's frame: light and dark, each at 1x and 1.5x font scale. */
@Preview(name = "light", widthDp = 400, heightDp = 800, device = SCREENSHOT_DEVICE)
@Preview(name = "light-large-text", widthDp = 400, heightDp = 960, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 800, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "dark-large-text", widthDp = 400, heightDp = 960, uiMode = UI_MODE_NIGHT_YES, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
private annotation class PreviewTallCardVariants

/** A ski day's map with its runs under a hairline and their title. */
@PreviewTest
@PreviewTallCardVariants
@Composable
private fun ActivityCardRunsUnderTheMap() {
    PreviewCard(ActivityCardSamples.runs)
}

/** A treadmill run's splits with no map above them: their title and summary, then the steps. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityCardSplits() {
    PreviewCard(ActivityCardSamples.splits)
}

/** A dive's depth line with no map above it, its deepest point beside the title. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ActivityCardDepth() {
    PreviewCard(ActivityCardSamples.depth)
}
