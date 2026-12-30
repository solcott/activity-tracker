@file:Suppress("MatchingDeclarationName") // ActivityFormPoolStrip; the tags are only its.

package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import io.github.solcott.activitytracker.app.record.EntryTexts
import io.github.solcott.activitytracker.app.record.PoolEvent
import io.github.solcott.activitytracker.app.record.PoolField
import io.github.solcott.activitytracker.app.record.PoolTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** The Pool strip's test tags (record/manual-entry). */
object ActivityFormPoolTags {
    const val STRIP = "activity_form_pool"
    const val POOLS = "activity_form_pool_pools"
    const val OTHER = "activity_form_pool_other"
    const val LENGTHS = "activity_form_pool_lengths"
    const val CLEAR = "activity_form_pool_clear"
}

/**
 * A typed swim's pool and lengths as a strip of the activity form (record/manual-entry): closed, "64 × 25 yd"; open, the pools with where a
 * suggested one is from, another pool's length, the lengths, and what they come to.
 */
@Composable
fun ActivityFormPoolStrip(
    field: PoolField,
    isOpen: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val send = field.eventSink
    AppSummaryStrip(
        PoolTexts.title.string(),
        PoolTexts.summary(field).string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
        rowModifier = Modifier.testTag(ActivityFormPoolTags.STRIP),
    ) {
        PoolChoices(field, enabled)
        if (field.needsPool) ProblemText(PoolTexts.choosePool, Modifier)
        if (field.typesOther) OtherPool(field, enabled)
        EntryTextField(
            field.lengths.text,
            PoolTexts.lengths,
            PoolTexts.lengths,
            field.lengths.problem,
            ENTRY_DIGITS,
            EntryTexts.optional.string(),
            enabled,
            Modifier.fillMaxWidth().testTag(ActivityFormPoolTags.LENGTHS),
        )
        PoolTexts.sum(field)?.let { QuietLine(it) }
        if (field.canClear) {
            AppTextButton(
                onClick = { send(PoolEvent.ClearPool) },
                Modifier.flushStart().testTag(ActivityFormPoolTags.CLEAR),
                enabled = enabled,
            ) {
                Text(PoolTexts.clear.string())
            }
        }
    }
}

/** The named pools and Other, for a typed swim's Pool strip and a recorded one's Lengths, with where a suggested one is from. */
@Composable
internal fun PoolChoices(field: PoolField, enabled: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(ENTRY_GAP)) {
        val pools = field.pools
        AppChoiceRow(
            pools.map { it.name.string() }.toImmutableList(),
            selected = pools.indexOfFirst { it.selected },
            onSelect = { field.eventSink(pools[it].pick) },
            Modifier.fillMaxWidth().testTag(ActivityFormPoolTags.POOLS),
            enabled = enabled,
            pairs = true,
            spoken = pools.map { it.spokenName.string() }.toImmutableList(),
        )
        PoolTexts.source(field)?.let { QuietLine(it) }
    }
}

/** Another pool's length, in meters or yards. */
@Composable
internal fun OtherPool(field: PoolField, enabled: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(ENTRY_GAP)) {
        val unit = PoolTexts.unit.string()
        AppChoiceRow(
            persistentListOf(PoolTexts.meters.string(), PoolTexts.yards.string()),
            selected = if (field.otherInYards) 1 else 0,
            onSelect = { field.eventSink(PoolEvent.OtherInYards(it == 1)) },
            Modifier.fillMaxWidth().semantics { contentDescription = unit },
            enabled = enabled,
        )
        EntryTextField(
            field.other.text,
            PoolTexts.otherLabel(field),
            PoolTexts.otherSpoken(field),
            field.other.problem,
            ENTRY_DECIMAL,
            "",
            enabled,
            Modifier.fillMaxWidth().testTag(ActivityFormPoolTags.OTHER),
        )
    }
}
