package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.record.CragEvent
import io.github.solcott.activitytracker.app.record.CragField
import io.github.solcott.activitytracker.app.record.CragOption
import io.github.solcott.activitytracker.app.record.CragStripTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoice
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceList
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlinx.collections.immutable.toImmutableList

/**
 * A climb's crag as a strip of the activity form (sites/crags): the choice on its line ("Left Flank · from your track"), opening to the
 * crags near the track, nearest first, then None, then a search over every crag by name.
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
            val pick = { key: String -> field.eventSink(CragEvent.Pick(key.takeIf { it != NONE_KEY })) }
            val selected = field.chosen?.uri ?: NONE_KEY
            AppChoiceList(
                (field.nearby.map { it.choice(units) } + AppChoice(NONE_KEY, CragStripTexts.none.string())).toImmutableList(),
                selected,
                pick,
                enabled = enabled,
            )
            AppTextField(
                state = field.query,
                label = CragStripTexts.search.string(),
                placeholder = CragStripTexts.searchHint.string(),
                enabled = enabled,
                lineLimits = TextFieldLineLimits.SingleLine,
            )
            if (field.noResults) {
                Text(
                    CragStripTexts.noResults.string(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (field.results.isNotEmpty()) {
                AppChoiceList(field.results.map { it.choice(units) }.toImmutableList(), selected, pick, enabled = enabled)
            }
        }
    }
}

@Composable private fun CragOption.choice(units: UnitSystem): AppChoice = AppChoice(uri, name, CragStripTexts.line(this, units)?.string())

private const val NONE_KEY = "none"
