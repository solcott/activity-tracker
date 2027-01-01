package io.github.solcott.activitytracker.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.github.solcott.activitytracker.app.record.EntryEvent
import io.github.solcott.activitytracker.app.record.EntryFields
import io.github.solcott.activitytracker.app.record.EntryFigure
import io.github.solcott.activitytracker.app.record.EntryTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.StripMotion
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import kotlinx.collections.immutable.toImmutableList

/** Add activity's figures card: when, how long and how far lie open, with the rest under More details (DESIGN.md "Activity form"). */
@Composable
fun EntryFigures(fields: EntryFields, enabled: Boolean, modifier: Modifier = Modifier) {
    val send = fields.eventSink
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ENTRY_GAP)) {
        UnitSystemPicker(fields.units, { send(EntryEvent.UnitsChanged(it)) }, Modifier.fillMaxWidth(), enabled)
        EntryGrid(
            (whenCells(fields, enabled) +
                    durationCell(fields, enabled) +
                    MAIN.filter(fields::offers).map { figureCell(it, fields, enabled) })
                .toImmutableList(),
        )
        EndsLine(fields)
        AppTextButton(
            onClick = { send(EntryEvent.MoreChanged(!fields.moreOpen)) },
            Modifier.flushStart().testTag(EntryTags.MORE),
            enabled = enabled,
        ) {
            Text((if (fields.moreOpen) EntryTexts.less else EntryTexts.more).string())
        }
        AnimatedVisibility(visible = fields.moreOpen, enter = StripMotion.enter, exit = StripMotion.exit) {
            EntryGrid(MORE.map { figureCell(it, fields, enabled) }.toImmutableList())
        }
    }
}

/**
 * Edit activity's strips of a manual entry, or of a recording, what of each can be corrected (feed/figure-corrections,
 * feed/time-correction), each under a divider, the one [open] names lying open; nothing when [fields] is null.
 */
@Composable
fun EntryStrips(fields: EntryFields?, open: String?, enabled: Boolean, toggle: (String) -> Unit, modifier: Modifier = Modifier) {
    if (fields == null) return
    Column(modifier) {
        if (fields.offersWhen) {
            AppStripDivider()
            EntryWhenStrip(fields, open == EntryTags.WHEN, enabled, onToggle = { toggle(EntryTags.WHEN) })
        }
        if (fields.offersFigures) {
            AppStripDivider()
            EntryFiguresStrip(fields, open == EntryTags.FIGURES, enabled, onToggle = { toggle(EntryTags.FIGURES) })
        }
    }
}

/** Edit activity's When strip: a manual entry's date and start, or how a recording's are corrected. */
@Composable
fun EntryWhenStrip(fields: EntryFields, isOpen: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    EntryStrip(EntryTexts.whenTitle, EntryTexts.whenSummary(fields), fields.whenUnreadable, isOpen, onToggle, EntryTags.WHEN, modifier) {
        val move = fields.move
        if (move != null) {
            MoveFields(fields, move, enabled)
        } else {
            EntryGrid(whenCells(fields, enabled).toImmutableList())
            EndsLine(fields)
        }
    }
}

/** Edit activity's Figures strip: every figure of a manual entry, or those a recording's athlete may type and why not the rest. */
@Composable
fun EntryFiguresStrip(fields: EntryFields, isOpen: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    EntryStrip(
        EntryTexts.figuresTitle,
        EntryTexts.figuresSummary(fields),
        fields.unreadable,
        isOpen,
        onToggle,
        EntryTags.FIGURES,
        modifier,
    ) {
        UnitSystemPicker(fields.units, { fields.eventSink(EntryEvent.UnitsChanged(it)) }, Modifier.fillMaxWidth(), enabled)
        val duration = if (fields.offersTimes) durationCell(fields, enabled) else emptyList()
        EntryGrid((duration + fields.figures.map { figureCell(it, fields, enabled) }).toImmutableList())
        EndsLine(fields)
        listOfNotNull(EntryTexts.keptLine(fields), EntryTexts.markedLine(fields)).forEach { QuietLine(it) }
    }
}

@Composable
private fun EntryStrip(
    title: AppText,
    summary: AppText,
    unreadable: Boolean,
    isOpen: Boolean,
    onToggle: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    AppSummaryStrip(
        title.string(),
        summary.string(),
        isOpen = isOpen,
        onToggle = onToggle,
        modifier = modifier,
        rowModifier = Modifier.testTag(tag),
        opens = !unreadable,
        summaryMaxLines = if (unreadable) Int.MAX_VALUE else 2,
    ) {
        content()
    }
}

/** When it ends, and its pace or speed. */
@Composable
private fun EndsLine(fields: EntryFields) {
    EntryTexts.endsLine(fields)?.let {
        Text(
            it.string(),
            Modifier.testTag(EntryTags.LINE),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val MAIN = listOf(EntryFigure.Distance, EntryFigure.ElevationGain, EntryFigure.Temperature)
private val MORE = listOf(EntryFigure.AvgHeartRate, EntryFigure.MaxHeartRate, EntryFigure.AvgPower, EntryFigure.Calories)
