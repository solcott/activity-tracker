@file:Suppress("TooManyFunctions", "MatchingDeclarationName") // The page, its pane, three cards and their parts, one composable each.

package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.detail.CombineLaneBar
import io.github.solcott.activitytracker.app.detail.ITEM_GAP
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSegmentedControl
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import kotlinx.collections.immutable.toImmutableList

/** Test tags on Compare (feed/duplicate-compare). */
object DuplicateCompareTags {
    const val PAGE = "compare_page"
    const val PANE = "compare_pane"
    const val BAR = "compare_bar"
    const val MAP = "compare_map"
    const val LINK = "compare_link"
    const val STRIP = "compare_strip"
}

/**
 * Compare as a page over the import (feed/duplicate-compare; DESIGN.md "Two routes on one map"): back and Compare in the bar, the reason,
 * the three cards whose headings answer Same ground?, Which is longer? and What does each add?, what Combine keeps when it's chosen, and
 * the choice bar pinned at the bottom (none when adding a recording). Choosing sets the duplicate's choice and closes the page.
 */
@Composable
internal fun DuplicateComparePage(compare: DuplicateCompare, eventSink: (ImportActivityEvent) -> Unit, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.testTag(DuplicateCompareTags.PAGE),
        topBar = {
            AppTopBar(
                title = DuplicateCompareTexts.title.string(),
                onBack = { eventSink(ImportActivityEvent.CloseCompare) },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = { ChoiceBar(compare, eventSink, Modifier.navigationBarsPadding()) },
    ) { padding ->
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(ITEM_GAP)) { CompareContent(compare, eventSink) }
    }
}

/**
 * Compare in the batch's side pane on a wide window (D9), in place of its month grid: Compare with a close button, the cards scrolling, the
 * choice bar under them.
 */
@Composable
internal fun DuplicateComparePane(
    compare: DuplicateCompare,
    eventSink: (ImportActivityEvent) -> Unit,
    padding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxHeight().padding(padding).testTag(DuplicateCompareTags.PANE)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                DuplicateCompareTexts.title.string(),
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            AppIconButton(AppIcon.Close, DuplicateCompareTexts.close.string(), onClick = { eventSink(ImportActivityEvent.CloseCompare) })
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(ITEM_GAP),
        ) {
            CompareContent(compare, eventSink)
        }
        ChoiceBar(compare, eventSink)
    }
}

@Composable
private fun ColumnScope.CompareContent(compare: DuplicateCompare, eventSink: (ImportActivityEvent) -> Unit) {
    ReasonLine(DuplicateCompareTexts.reason(compare))
    SameGroundCard(compare, eventSink)
    LongerCard(compare, eventSink)
    AddsCard(compare, eventSink)
    DuplicateCompareTexts.combineLine(compare)?.let {
        Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A status, not a failure (The Status Is Ink Rule): muted ink after an info icon, as the batch's duplicate warning reads. */
@Composable
private fun ReasonLine(text: AppText) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        PlatformIcon(AppIcon.Info, null, size = 16.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A card whose heading carries its answer as a trailing muted line, then, while a side can't be read, why with Retry, else [content]. */
@Composable
private fun CompareCard(
    title: AppText,
    answer: AppText?,
    compare: DuplicateCompare,
    eventSink: (ImportActivityEvent) -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.Bottom) {
                Text(title.string(), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                answer?.let {
                    Text(
                        it.string(),
                        Modifier.padding(start = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                    )
                }
            }
            val failed = DuplicateCompareTexts.loadFailed(compare)
            when {
                failed != null ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(failed.string(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        AppTextButton(onClick = { eventSink(ImportActivityEvent.RetryCompare) }) {
                            Text(DuplicateCompareTexts.retry.string())
                        }
                    }
                else -> content()
            }
        }
    }
}

/** Same ground?: both routes on one map with its legend, or with no route on either side the two recordings' time lanes. */
@Composable
private fun SameGroundCard(compare: DuplicateCompare, eventSink: (ImportActivityEvent) -> Unit) {
    CompareCard(DuplicateCompareTexts.sameGround, DuplicateCompareTexts.sameGroundAnswer(compare), compare, eventSink) {
        val file = compare.file
        val other = compare.other
        when {
            compare.noRoute -> {
                DuplicateCompareTexts.lanes(compare)?.let { lanes ->
                    val spoken =
                        listOfNotNull(other, file).map { DuplicateCompareTexts.lanesLabel(compare, it).string() }.joinToString(". ")
                    CombineLaneBar(lanes, Modifier.clearAndSetSemantics { contentDescription = spoken })
                    Legend(compare, lanes = true)
                }
                DuplicateCompareTexts.lanesOverlap(compare)?.let {
                    Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            DuplicateCompareTexts.routeMap(compare) != null -> {
                // Decorative: the heading's answer says what the map shows. Static, so a drag scrolls the page.
                Box(Modifier.clearAndSetSemantics {}.testTag(DuplicateCompareTags.MAP)) {
                    ActivityMap(
                        polyline = other?.polyline.orEmpty(),
                        gaps = other?.polylineGaps,
                        height = MAP_HEIGHT,
                        second = file?.polyline,
                        secondGaps = file?.polylineGaps,
                    )
                }
                Legend(compare)
            }
            compare.loading -> Placeholder()
        }
    }
}

/**
 * One line per side under the map, a swatch of its line before where it is and what recorded it; under the time [lanes], a swatch of its
 * lane, for the eye only (the lanes are read aloud with the same names).
 */
@Composable
private fun Legend(compare: DuplicateCompare, lanes: Boolean = false) {
    Column(Modifier.then(if (lanes) Modifier.clearAndSetSemantics {} else Modifier), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DuplicateCompareTexts.legend(compare).forEach { entry ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (lanes) LaneSwatch(entry.dashed) else LineSwatch(entry.dashed)
                Text(entry.text.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The legend's swatch: the file's dashed ink line, or the athlete's violet line with its white casing. */
@Composable
private fun LineSwatch(dashed: Boolean) {
    val ink = MaterialTheme.colorScheme.onSurface
    val violet = MaterialTheme.colorScheme.primary
    val casing = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.size(width = 24.dp, height = 8.dp)) {
        val y = size.height / 2
        if (dashed) {
            val dashes = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.5.dp.toPx()))
            drawLine(ink, Offset(0f, y), Offset(size.width, y), 3.dp.toPx(), pathEffect = dashes)
        } else {
            drawLine(casing, Offset(0f, y), Offset(size.width, y), 7.dp.toPx(), cap = StrokeCap.Round)
            drawLine(Color.White, Offset(0f, y), Offset(size.width, y), 6.dp.toPx(), cap = StrokeCap.Round)
            drawLine(violet, Offset(0f, y), Offset(size.width, y), 4.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

/** A lane's swatch, as `CombineLaneBar` draws it: the file's in muted ink, the other's in violet. */
@Composable
private fun LaneSwatch(file: Boolean) {
    val color = if (file) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(width = 24.dp, height = 8.dp)) {
        val lane = 5.dp.toPx()
        drawRoundRect(color, Offset(0f, (size.height - lane) / 2), Size(size.width, lane), CornerRadius(lane / 2))
    }
}

/** Which is longer?: a label column, then the other side's and the file's, each difference under the file's value. */
@Composable
private fun LongerCard(compare: DuplicateCompare, eventSink: (ImportActivityEvent) -> Unit) {
    val units = LocalUnitSystem.current
    CompareCard(DuplicateCompareTexts.whichLonger, DuplicateCompareTexts.longerAnswer(compare, units), compare, eventSink) {
        ColumnsHeading(compare)
        DuplicateCompareTexts.figures(compare, units).forEach { FigureRow(it) }
    }
}

@Composable
private fun ColumnsHeading(compare: DuplicateCompare) {
    Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
        Box(Modifier.weight(LABEL_WEIGHT))
        ColumnHeading(DuplicateCompareTexts.otherHeading(compare))
        ColumnHeading(DuplicateCompareTexts.fileHeading(compare))
    }
}

@Composable
private fun RowScope.ColumnHeading(text: AppText) {
    Text(
        text.string(),
        Modifier.weight(1f),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A figure read as one element ("Distance: Apple Watch 42.3 km, Edge 840 43.1 km, 0.8 km more"): values semibold, the label muted. */
@Composable
private fun FigureRow(row: CompareFigureRow) {
    val description = row.spoken.string()
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description }, verticalAlignment = Alignment.Top) {
        Text(
            row.label.string(),
            Modifier.weight(LABEL_WEIGHT),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Value(row.other, Modifier.weight(1f))
        Column(Modifier.weight(1f)) {
            Value(row.file)
            row.difference?.let {
                Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Value(value: AppText?, modifier: Modifier = Modifier) {
    Text(
        (value ?: AppText.named("value_missing")).string(),
        modifier,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
    )
}

/** What does each add?: a row per channel either side has, a filled ink check where a recording has it, a hollow grey ring where not. */
@Composable
private fun AddsCard(compare: DuplicateCompare, eventSink: (ImportActivityEvent) -> Unit) {
    CompareCard(DuplicateCompareTexts.whatAdds, DuplicateCompareTexts.addsAnswer(compare), compare, eventSink) {
        if (compare.loading) {
            Placeholder()
            return@CompareCard
        }
        ColumnsHeading(compare)
        DuplicateCompareTexts.streams(compare).forEach { row ->
            val description = row.spoken.string()
            Row(
                Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    row.label.string(),
                    Modifier.weight(LABEL_WEIGHT),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(Modifier.weight(1f)) { Mark(row.other) }
                Box(Modifier.weight(1f)) { Mark(row.file) }
            }
        }
    }
}

/** A filled ink check, or a hollow grey ring: never violet, which would read as selected. */
@Composable
private fun Mark(has: Boolean) {
    if (has) {
        Box(Modifier.size(MARK).background(MaterialTheme.colorScheme.onSurface, CircleShape), contentAlignment = Alignment.Center) {
            PlatformIcon(AppIcon.Check, null, size = 14.dp, tint = MaterialTheme.colorScheme.surface)
        }
    } else {
        Box(Modifier.size(MARK).border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape))
    }
}

@Composable
private fun Placeholder() {
    Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) { AppProgressIndicator() }
}

/**
 * The choice bar (D7), pinned on Surface Variant: "Sep 8 · what should the import do?" over the duplicate's choices, the current one
 * selected. Choosing sends the duplicate's choice, which closes Compare. None when adding a recording.
 */
@Composable
private fun ChoiceBar(compare: DuplicateCompare, eventSink: (ImportActivityEvent) -> Unit, modifier: Modifier = Modifier) {
    val line = DuplicateCompareTexts.barLine(compare) ?: return
    val duplicate = compare.duplicate ?: return
    val choices = DuplicateCompareTexts.choices(compare)
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).testTag(DuplicateCompareTags.BAR)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(
            Modifier.fillMaxWidth().readableWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(line.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val labels = choices.map { actionLabel(it.action) }.toImmutableList()
            val chosen = choices.indexOfFirst { it.action == duplicate.action }.coerceAtLeast(0)
            val pick: (Int) -> Unit = { eventSink(ImportActivityEvent.DuplicateActionChanged(compare.index, choices[it].action)) }
            // Large text: three labels don't fit one row, so the choice is a menu, as on the batch's duplicate cards.
            if (LocalDensity.current.fontScale >= LARGE_TEXT) {
                AppMenuChip(
                    labels[chosen],
                    selected = true,
                    items = labels.mapIndexed { i, label -> AppMenuItem(label, checked = i == chosen) { pick(i) } }.toImmutableList(),
                )
            } else {
                AppSegmentedControl(labels, chosen, pick, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** "Compare", trailing a duplicate's reason (D8): opens Compare. */
@Composable
internal fun CompareLink(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    AppTextButton(onClick = onClick, modifier.testTag(DuplicateCompareTags.LINK), enabled = enabled) {
        Text(DuplicateCompareTexts.compare.string())
    }
}

/** "Compare with Morning Ride" (D8): a row under Add a recording's From card, and in a batch row's sheet, that opens Compare. */
@Composable
internal fun CompareStrip(text: AppText, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    AppListRow(text.string(), modifier.testTag(DuplicateCompareTags.STRIP), onClick = onClick, enabled = enabled)
}

private val MAP_HEIGHT = 200.dp
private val MARK = 18.dp
private const val LABEL_WEIGHT = 0.8f
