package io.github.solcott.activitytracker.app.record

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.SearchableMenuField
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
        TimeZoneField(clock, onPick, enabled)
    }
}

/** A zone chosen by typing part of its city ("cancun", "new york") or offset ("utc+8"). */
@Composable
private fun TimeZoneField(clock: ImportClock, onPick: (String) -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    SearchableMenuField(
        selected = zoneLabel(clock.zone),
        label = ImportActivityTexts.timeZone.string(),
        options = { typed -> if (typed == null) clock.zones else ImportActivityTexts.zones(clock, typed) },
        optionLabel = { zoneLabel(it) },
        onPick = { onPick(it.id) },
        modifier = modifier,
        enabled = enabled,
    )
}

/** "America/New York (UTC-04:00)". */
@Composable private fun zoneLabel(zone: TimeZoneOption) = ImportActivityTexts.zone(zone).string()
