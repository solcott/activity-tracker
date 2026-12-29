package io.github.solcott.activitytracker.app.ui.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.activitylist.EffortPicture
import io.github.solcott.activitytracker.app.activitylist.ExerciseRow
import io.github.solcott.activitytracker.app.activitylist.SetsPicture
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppChartPanel
import io.github.solcott.activitytracker.app.ui.adaptive.AppTileDefaults
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.isLargeText
import io.github.solcott.activitytracker.app.ui.string

/**
 * [picture], drawn from the activity's own data (feed/effort-pictures): its title with its caption beside it, then a workout's exercises as
 * rows of blocks, a swim's lengths or a day's runs as tinted bars, a climb's routes as lines up to their grades, or a chart [chartHeight]
 * tall. It is one image to a screen reader, named by its kind and caption. On a page ([panel]) a drawing other than a workout's rows stands
 * on a grey panel ([AppChartPanel]); on the activity page's violet header it takes none.
 */
@Composable
fun EffortPictureUi(picture: EffortPicture, chartHeight: Dp, modifier: Modifier = Modifier, panel: Boolean = true) {
    Column(modifier.fillMaxWidth().readAs(picture), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(picture.title.string(), style = MaterialTheme.typography.titleSmall)
            picture.caption?.let {
                Text(
                    it.string(),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }
        val canvas = Modifier.fillMaxWidth().height(chartHeight)
        picture.sets?.let { ExerciseRows(it) }
        picture.bars?.let { OnPanel(panel) { BarsUi(it, solid = false, canvas) } }
        picture.routes?.let { OnPanel(panel) { RoutesUi(it, labelled = true, canvas) } }
        picture.chart?.let { OnPanel(panel) { LineChartUi(it, height = chartHeight, interactive = false) } }
    }
}

@Composable
private fun OnPanel(panel: Boolean, drawing: @Composable () -> Unit) {
    if (panel) AppChartPanel(content = drawing) else drawing()
}

/**
 * [picture] heading an activity, in its page's header or in a list, on the ground it is given and [chartHeight] tall under its title.
 * [onClick], on a page that has the section it is drawn from, opens it.
 */
@Composable
fun EffortPictureHead(
    picture: EffortPicture,
    chartHeight: Dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    panel: Boolean = true,
) {
    val opens =
        if (onClick == null) Modifier
        else {
            Modifier.highlight(placement = HighlightPlacement.Bleed).clickable(role = Role.Image, onClick = onClick).highlightInset()
        }
    EffortPictureUi(picture, chartHeight, modifier.testTag(TestTags.EFFORT_PICTURE).then(opens), panel)
}

/** [picture] as a mosaic's small tile beside photos: its title and the drawing alone, a workout's sets as bars since names don't fit. */
@Composable
fun EffortPictureTile(picture: EffortPicture, modifier: Modifier = Modifier, shape: Shape? = null, onClick: (() -> Unit)? = null) {
    Column(
        modifier.effortTile(shape, onClick).readAs(picture).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(picture.title.string(), style = MaterialTheme.typography.titleSmall)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val canvas = Modifier.fillMaxWidth().fillMaxHeight()
            picture.tileBars?.let { BarsUi(it, solid = picture.sets != null, canvas) }
            picture.routes?.let { RoutesUi(it, labelled = false, canvas) }
            picture.chart?.let { LineChartUi(it, Modifier.fillMaxWidth(), height = maxHeight, interactive = false) }
        }
    }
}

@Composable
@ReadOnlyComposable
private fun Modifier.effortTile(shape: Shape?, onClick: (() -> Unit)?): Modifier =
    testTag(TestTags.EFFORT_PICTURE)
        .then(if (shape != null) Modifier.clip(shape) else Modifier)
        .background(AppTileDefaults.color)
        .then(if (onClick != null) Modifier.clickable(role = Role.Image, onClick = onClick).handCursor() else Modifier)

/** One image, its label the picture's kind and caption, in place of its texts and drawings. */
@Composable
private fun Modifier.readAs(picture: EffortPicture): Modifier {
    val label = picture.spoken.string()
    return clearAndSetSemantics {
        contentDescription = label
        role = Role.Image
    }
}

/**
 * A row per exercise: its name, wrapping when long, its blocks starting at the same place in every row, and what its sets came to. At large
 * text sizes the blocks go under the name, since the three don't fit side by side.
 */
@Composable
private fun ExerciseRows(sets: SetsPicture) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = isLargeText()
        val blocks = if (stacked) maxWidth else sets.blocksWidth(maxWidth.value.toDouble()).dp
        Column(verticalArrangement = Arrangement.spacedBy(if (stacked) 12.dp else 8.dp)) {
            if (stacked) sets.rows.forEach { StackedExercise(it, sets, blocks) } else ExerciseColumns(sets, blocks)
            sets.more?.let {
                Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StackedExercise(row: ExerciseRow, sets: SetsPicture, width: Dp) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ExerciseName(row)
        Blocks(row, sets, width)
        ExerciseSummary(row, TextAlign.Start)
    }
}

/**
 * The rows in three columns, a line between two rows: the names as wide as the widest, wrapping where the rest leaves less, the blocks
 * [blocks] wide right after them, and the summaries at the end.
 */
@Composable
private fun ExerciseColumns(sets: SetsPicture, blocks: Dp) {
    Layout(
        content = {
            sets.rows.forEach { row ->
                ExerciseName(row)
                Blocks(row, sets, blocks)
                ExerciseSummary(row, TextAlign.End)
            }
            repeat(sets.rows.size - 1) { Box(Modifier.background(MaterialTheme.colorScheme.outlineVariant)) }
        },
        Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val gap = sets.columnGap.dp.roundToPx()
        val (cells, lines) = measurables.take(sets.rows.size * ROW_PARTS) to measurables.drop(sets.rows.size * ROW_PARTS)
        val rows = cells.chunked(ROW_PARTS)
        val drawn = blocks.roundToPx()
        val widest = rows.maxOfOrNull { (_, _, summary) -> summary.maxIntrinsicWidth(Constraints.Infinity) } ?: 0
        val longest = rows.maxOfOrNull { (name) -> name.maxIntrinsicWidth(Constraints.Infinity) } ?: 0
        val widths = sets.columns(constraints.maxWidth.toDouble(), drawn.toDouble(), gap.toDouble(), longest.toDouble(), widest.toDouble())
        val (names, summaries) = widths.names.toInt() to widths.summaries.toInt()
        val placed = rows.map { (name, block, summary) ->
            listOf(
                name.measure(Constraints(maxWidth = names)),
                block.measure(Constraints()),
                summary.measure(Constraints(minWidth = summaries, maxWidth = summaries)),
            )
        }
        val heights = placed.map { row -> row.maxOf { it.height } }
        val ruled = lines.map { it.measure(Constraints.fixed(constraints.maxWidth, 1.dp.roundToPx())) }
        val space = 6.dp.roundToPx()
        val between = space * 2 + 1.dp.roundToPx()
        layout(constraints.maxWidth, heights.sum() + between * (heights.size - 1).coerceAtLeast(0)) {
            var y = 0
            placed.forEachIndexed { i, (name, block, summary) ->
                fun middle(height: Int) = y + (heights[i] - height) / 2
                name.placeRelative(0, middle(name.height))
                block.placeRelative(names + gap, middle(block.height))
                summary.placeRelative(constraints.maxWidth - summary.width, middle(summary.height))
                ruled.getOrNull(i)?.placeRelative(0, y + heights[i] + space)
                y += heights[i] + between
            }
        }
    }
}

@Composable
private fun ExerciseName(row: ExerciseRow) {
    Text(row.name.string(), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun ExerciseSummary(row: ExerciseRow, align: TextAlign) {
    Text(
        row.summary.string(),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align,
    )
}

private const val ROW_PARTS = 3
