package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.CragField
import io.github.solcott.activitytracker.app.record.CragStripTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import kotlinx.collections.immutable.toImmutableList

/**
 * A climb's crag as a strip of the activity form (sites/crags): the choice on its line ("Left Flank · from your track"), opening to the
 * crags near the track, nearest first, or the athlete's own under "Your crags", then None, then a search over every crag by name.
 */
@Composable
fun ActivityFormCragStrip(field: CragField, isOpen: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    AppSummaryStrip(
        CragStripTexts.title.string(),
        CragStripTexts.summary(field).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
        rowModifier = Modifier.testTag(ActivityFormTags.CRAG),
    ) {
        val units = LocalUnitSystem.current
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val pick = { key: String -> field.eventSink(CragStripTexts.pick(key)) }
            val selected = CragStripTexts.selected(field)
            CragStripTexts.listedTitle(field)?.let { StripHeading(it) }
            ChoiceOptions(CragStripTexts.listed(field, units).toImmutableList(), selected, pick, enabled = enabled)
            StripSearch(field.query, CragStripTexts.search, CragStripTexts.searchHint, enabled)
            if (field.noResults) QuietLine(CragStripTexts.noResults)
            if (field.results.isNotEmpty()) {
                ChoiceOptions(CragStripTexts.results(field, units).toImmutableList(), selected, pick, enabled = enabled)
            }
        }
    }
}
