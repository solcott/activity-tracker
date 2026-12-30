package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.record.TimeZoneOption
import io.github.solcott.activitytracker.app.record.TimeZoneTexts
import io.github.solcott.activitytracker.app.ui.adaptive.SearchableMenuField
import kotlinx.collections.immutable.ImmutableList

/** A zone chosen from [zones] by typing part of its city ("cancun", "new york") or offset ("utc+8"); [selected] is what it reads now. */
@Composable
fun TimeZoneField(
    selected: String,
    zones: ImmutableList<TimeZoneOption>,
    onPick: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    SearchableMenuField(
        selected = selected,
        label = TimeZoneTexts.label.string(),
        options = { typed -> if (typed == null) zones else TimeZoneTexts.find(zones, typed) },
        optionLabel = { TimeZoneTexts.option(it).string() },
        onPick = { onPick(it.id) },
        modifier = modifier,
        enabled = enabled,
    )
}
