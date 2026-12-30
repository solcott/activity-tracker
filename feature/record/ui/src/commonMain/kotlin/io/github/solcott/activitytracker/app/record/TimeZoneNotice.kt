package io.github.solcott.activitytracker.app.record

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.ui.TimeZoneField
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.string

/**
 * Warns that the file's clock has no zone, and lets the athlete pick the one it was recorded in. In a batch, [fileName] says which file.
 */
@Composable
fun TimeZoneNotice(
    clock: ImportClock,
    onPick: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    fileName: String? = null,
) {
    AppBanner(AppBannerTone.Info, modifier) {
        Text(ImportActivityTexts.zoneNotice(clock, fileName).string())
        TimeZoneField(TimeZoneTexts.option(clock.zone).string(), clock.zones, onPick, enabled)
    }
}
