package io.github.solcott.activitytracker.app.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Grid
import androidx.compose.foundation.layout.GridTrackSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.lerp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.VisibilityBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripChevron
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.StripMotion
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.stripToggle
import io.github.solcott.activitytracker.app.ui.chart.LineChartUi
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.detail_avg
import io.github.solcott.activitytracker.composeApp.resources.detail_max
import io.github.solcott.activitytracker.composeApp.resources.detail_min
import io.github.solcott.activitytracker.composeApp.resources.page_avg_max_heading
import io.github.solcott.activitytracker.composeApp.resources.page_training_load
import io.github.solcott.activitytracker.lexicon.app.MemberView
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * One metric's group, open: its title, its headline figures, its chart with the average dashed and the elevation behind it, its other
 * figures as rows, then its zones, power curve, gears or table. [onSetThresholds] offers the owner the zones screen when they have none.
 */
@Composable
fun MetricCardUi(
    card: MetricCard,
    charts: ActivityCharts,
    modifier: Modifier = Modifier,
    missingZones: Boolean = false,
    onSetThresholds: (() -> Unit)? = null,
    /** On a combined activity, the members the card's data came from, named in its caption. */
    sources: ImmutableList<MemberView>? = null,
) {
    AppGroup(
        modifier,
        title = FigureTexts.cardTitle(card).string(),
        trailing = card.mark?.let { { VisibilityBadge(it) } },
        inset = 0.dp,
        verticalArrangement = Arrangement.spacedBy(ITEM_GAP),
    ) {
        CardBody(card, charts, missingZones, onSetThresholds, sources, shownHeadline = 0)
    }
}

/**
 * A card on the activity page (feed/activity-page-layout), open or closed to its strip, on the page itself with no space of its own above
 * it. Its first row stays as it opens and closes: its title, which grows to a group's heading while open, its first headline figure with
 * the second muted after it, and a chevron that turns, with its sparkline and zones as a thin bar while closed, which fade. Opening grows
 * the rest of it out from under that row (any more headline figures, its charts, zones, rows and table), and closing folds it back up. With
 * [onToggle] the row opens or closes it; a table, always open, has none, and shows its first [maxRows], then [showAll] when it has more.
 */
@Composable
@Suppress("LongParameterList") // The card, and how the page it's on opens it and continues its table.
fun PageCardUi(
    card: MetricCard,
    charts: ActivityCharts,
    open: Boolean,
    onToggle: (() -> Unit)?,
    modifier: Modifier = Modifier,
    missingZones: Boolean = false,
    onSetThresholds: (() -> Unit)? = null,
    sources: ImmutableList<MemberView>? = null,
    maxRows: Int = Int.MAX_VALUE,
    showAll: AppText? = null,
    onShowAll: () -> Unit = {},
) {
    AppGroup(modifier, top = 0.dp, inset = 0.dp) {
        CardHeader(card, charts, open, onToggle)
        AnimatedVisibility(
            visible = open,
            enter = StripMotion.enter,
            exit = StripMotion.exit,
        ) {
            Column(Modifier.padding(bottom = CARD_PADDING), verticalArrangement = Arrangement.spacedBy(ITEM_GAP)) {
                CardBody(card, charts, missingZones, onSetThresholds, sources, shownHeadline = 2, maxRows = maxRows)
                showAll?.let { AppTextButton(onClick = onShowAll, Modifier.flushStart()) { Text(it.string()) } }
            }
        }
    }
}

/** A card's content under its title: the headline figures past the first [shownHeadline], charts, zones, rows and table. */
@Composable
@Suppress("LongParameterList") // The card, and what its page adds around its charts.
private fun CardBody(
    card: MetricCard,
    charts: ActivityCharts,
    missingZones: Boolean,
    onSetThresholds: (() -> Unit)?,
    sources: ImmutableList<MemberView>?,
    shownHeadline: Int,
    maxRows: Int = Int.MAX_VALUE,
) {
    sources?.let { ChartSourceCaption(it) }
    val headline = card.headline.drop(shownHeadline)
    if (headline.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(ROW_GAP)) {
            headline.forEach { FigureBlock(it, MaterialTheme.typography.titleLarge, Modifier.weight(1f)) }
        }
    }
    CardCharts(card, charts, missingZones, onSetThresholds, maxRows = maxRows)
    if (card.rows.isNotEmpty()) Rows(card.rows)
}

/** A page card's first row, the same open or closed but for its sparkline fading and its chevron turning ([PageCardUi]). */
@Composable
private fun CardHeader(card: MetricCard, charts: ActivityCharts, open: Boolean, onToggle: (() -> Unit)?) {
    val units = LocalUnitSystem.current
    val spark = remember(card, charts, units) { CardLines.spark(card, charts, units) }
    val opened = animateFloatAsState(if (open) 1f else 0f)
    // The toggle row's highlight reaches past the page's text, rounded (DESIGN.md "Card rows").
    val toggle =
        onToggle?.let {
            Modifier.highlight(placement = HighlightPlacement.Row)
                .stripToggle(open, it, onClickLabel = FigureTexts.cardToggle(open).string())
                .highlightInset(placement = HighlightPlacement.Row)
        } ?: Modifier.padding(vertical = AppHighlight.RowVertical)
    Row(
        Modifier.fillMaxWidth().then(toggle),
        horizontalArrangement = Arrangement.spacedBy(ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                CardTitle(FigureTexts.cardTitle(card).string(), opened = { opened.value })
                card.mark?.let { VisibilityBadge(it) }
            }
            StripFigures(card)
        }
        if (spark != null || card.zones != null) {
            // Kept in the row while it fades, so the title and figures never move.
            Column(
                Modifier.width(SPARK_WIDTH)
                    .graphicsLayer { alpha = 1f - opened.value }
                    .then(if (open) Modifier.clearAndSetSemantics {} else Modifier),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                spark?.let { LineChartUi(it, height = SPARK_HEIGHT, interactive = false) }
                card.zones?.let { ZoneStrip(card.section, it) }
            }
        }
        if (onToggle != null) {
            AppStripChevron(open)
        }
    }
}

/** A card's title, growing into a heading as it opens: apart, so only it recomposes on each frame [opened] moves. */
@Composable
private fun CardTitle(text: String, opened: () -> Float) {
    Text(text, style = lerp(MaterialTheme.typography.titleMedium, PageRhythm.heading, opened()))
}

/** The strip's figures: the first headline's value large with its label, the second's label and value muted after it. */
@Composable
private fun StripFigures(card: MetricCard) {
    val first = card.headline.firstOrNull() ?: return
    val second = card.headline.getOrNull(1)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // The second goes under the first where it doesn't fit beside it, rather than losing its value.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            FigureValueText(first, MaterialTheme.typography.titleLarge)
            Text(figureLabel(first), style = MaterialTheme.typography.labelMedium, color = muted)
        }
        second?.let {
            Text("${figureLabel(it)} ${figureText(it.value)}", style = MaterialTheme.typography.labelMedium, color = muted, maxLines = 1)
        }
    }
}

private val SPARK_WIDTH = 104.dp
private val SPARK_HEIGHT = 28.dp

/** [rows] split by hairlines, a gear item's opening its page with [onOpenGear] when given. */
@Composable
private fun Rows(rows: ImmutableList<Figure>, onOpenGear: ((String) -> Unit)? = null) {
    Column {
        AppStripRows(rows) { _, figure ->
            val gear = (figure.value as? FigureValue.GearItem)?.uri
            if (gear != null && onOpenGear != null) {
                FigureRow(
                    figure,
                    Modifier.highlight(placement = HighlightPlacement.Row)
                        .clickable { onOpenGear(gear) }
                        .highlightInset(compact = true, placement = HighlightPlacement.Row),
                )
            } else {
                FigureRow(figure, Modifier.padding(vertical = AppHighlight.CompactVertical))
            }
        }
    }
}

/** Training load (FTP, IF, TSS, training effect and HRV), for a viewer served it; nothing otherwise. */
@Composable
fun TrainingLoadCard(figures: ImmutableList<Figure>, modifier: Modifier = Modifier) {
    if (figures.isEmpty()) return
    AppGroup(modifier, title = stringResource(Res.string.page_training_load), inset = 0.dp) { Rows(figures) }
}

/**
 * Every figure, a group at a time under its name, [columns] groups side by side. A gear item's row opens its page with [onOpenGear]. [top]
 * is the space over the first of them, for a page whose list starts with it.
 */
@Composable
fun StatsList(
    groups: ImmutableList<StatsGroup>,
    modifier: Modifier = Modifier,
    columns: Int = 1,
    onOpenGear: ((String) -> Unit)? = null,
    top: Dp = PageRhythm.SectionGap,
) {
    if (groups.isEmpty()) return
    Grid(
        config = {
            repeat(columns) { column(1.fr) }
            columnGap(COLUMN_GAP)
        },
        modifier.fillMaxWidth(),
    ) {
        groups.forEachIndexed { i, group ->
            AppGroup(
                Modifier.fillMaxWidth(),
                title = groupTitle(group.kind),
                top = if (i < columns) top else PageRhythm.SectionGap,
                inset = 0.dp,
            ) {
                Rows(group.rows, onOpenGear)
            }
        }
    }
}

/**
 * A row per metric with an average or maximum, and columns for each. A Min column joins them when a row has a minimum (temperature); the
 * other rows leave it empty, as their minimum is a stop rather than missing.
 */
@Composable
fun AvgMaxTable(rows: ImmutableList<AvgMaxRow>, modifier: Modifier = Modifier, top: Dp = PageRhythm.SectionGap) {
    if (rows.isEmpty()) return
    val showsMin = FigureTexts.showsMin(rows)
    AppGroup(modifier, title = stringResource(Res.string.page_avg_max_heading), top = top, inset = 0.dp) {
        val valueColumns = if (showsMin) 3 else 2
        // The metric's name takes the free width and wraps; each value column is as wide as its widest value, so every row lines up.
        Grid(
            config = {
                column(1.fr)
                repeat(valueColumns) { column(GridTrackSize.Auto) }
                columnGap(12.dp)
                rowGap(6.dp)
            },
            Modifier.fillMaxWidth(),
        ) {
            // Three value columns share the width, so each narrows and the metric's name keeps room for "Temperature".
            val value = Modifier.widthIn(min = if (showsMin) NARROW_TABLE_COLUMN else TABLE_COLUMN).gridItem(alignment = Alignment.TopEnd)
            val heading = MaterialTheme.typography.labelMedium
            Text("", style = heading)
            Text(stringResource(Res.string.detail_avg), value, style = heading, textAlign = TextAlign.End)
            if (showsMin) Text(stringResource(Res.string.detail_min), value, style = heading, textAlign = TextAlign.End)
            Text(stringResource(Res.string.detail_max), value, style = heading, textAlign = TextAlign.End)
            val missing = StatText.missing.string()
            val body = MaterialTheme.typography.bodyMedium
            rows.forEach { row ->
                HorizontalDivider(Modifier.gridItem(columnSpan = valueColumns + 1), color = MaterialTheme.colorScheme.outlineVariant)
                Text(avgMaxLabel(row.metric), style = body)
                Text(row.avg?.let { figureText(it) } ?: missing, value, style = body, textAlign = TextAlign.End)
                if (showsMin) Text(row.min?.let { figureText(it) }.orEmpty(), value, style = body, textAlign = TextAlign.End)
                Text(row.max?.let { figureText(it) } ?: missing, value, style = body, textAlign = TextAlign.End)
            }
        }
    }
}

/** Between two groups or strips side by side: room for each one's highlight to reach past its text. */
val COLUMN_GAP = 32.dp

private val TABLE_COLUMN = 72.dp
private val NARROW_TABLE_COLUMN = 64.dp
