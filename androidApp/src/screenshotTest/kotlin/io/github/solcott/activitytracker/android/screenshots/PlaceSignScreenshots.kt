package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.segment.LapTrackSamples
import io.github.solcott.activitytracker.app.segment.PathSamples
import io.github.solcott.activitytracker.app.segment.SegmentSamples
import io.github.solcott.activitytracker.app.site.SiteSamples
import io.github.solcott.activitytracker.app.ui.PlaceSignView
import io.github.solcott.activitytracker.data.units.UnitSystem

/**
 * The three place signs (ui/card-pages): a trail's, a paved trail's whose name wraps, and a dive site's, light and dark, each at 1x and
 * 1.5x font scale, in a frame tall enough for all three at the larger.
 */
@PreviewTest
@Preview(name = "light", widthDp = 400, heightDp = 900, device = SCREENSHOT_DEVICE)
@Preview(name = "light-large-text", widthDp = 400, heightDp = 900, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 900, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "dark-large-text", widthDp = 400, heightDp = 900, uiMode = UI_MODE_NIGHT_YES, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Composable
private fun PlaceSigns() {
    ComponentPreview {
        SegmentSamples.loaded.sign(UnitSystem.Metric)?.let { PlaceSignView(it) }
        PathSamples.pavedLongName.sign(UnitSystem.Metric)?.let { PlaceSignView(it) }
        SiteSamples.loaded.sign(UnitSystem.Metric)?.let { PlaceSignView(it) }
    }
}

/**
 * The summit and pass signs (sites/summits): a summit's granite with its elevation tile and figures, and a pass with no elevation known,
 * its saddle alone and no figures, light and dark, at 1x and 1.5x font scale.
 */
@PreviewTest
@Preview(name = "light", widthDp = 400, heightDp = 560, device = SCREENSHOT_DEVICE)
@Preview(name = "light-large-text", widthDp = 400, heightDp = 560, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 560, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "dark-large-text", widthDp = 400, heightDp = 560, uiMode = UI_MODE_NIGHT_YES, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Composable
private fun SummitSigns() {
    ComponentPreview {
        SiteSamples.summit.sign(UnitSystem.Metric)?.let { PlaceSignView(it) }
        SiteSamples.pass.sign(UnitSystem.Imperial)?.let { PlaceSignView(it) }
    }
}

/**
 * The lap tracks' signs (segments/lap-tracks): a running track's tartan with lane lines, a velodrome's and a kart circuit's asphalt with
 * the kerb band, and a dirt pump track's park brown, each with the lap tile, light and dark, at 1x and 1.5x font scale.
 */
@PreviewTest
@Preview(name = "light", widthDp = 400, heightDp = 1100, device = SCREENSHOT_DEVICE)
@Preview(name = "light-large-text", widthDp = 400, heightDp = 1100, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Preview(name = "dark", widthDp = 400, heightDp = 1100, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Preview(name = "dark-large-text", widthDp = 400, heightDp = 1100, uiMode = UI_MODE_NIGHT_YES, fontScale = 1.5f, device = SCREENSHOT_DEVICE)
@Composable
private fun TrackSigns() {
    ComponentPreview {
        LapTrackSamples.runningTrack.sign(UnitSystem.Metric)?.let { PlaceSignView(it) }
        LapTrackSamples.velodrome.sign(UnitSystem.Metric)?.let { PlaceSignView(it) }
        LapTrackSamples.kartCircuit.sign(UnitSystem.Imperial)?.let { PlaceSignView(it) }
        LapTrackSamples.pumpTrack.sign(UnitSystem.Metric)?.let { PlaceSignView(it) }
    }
}
