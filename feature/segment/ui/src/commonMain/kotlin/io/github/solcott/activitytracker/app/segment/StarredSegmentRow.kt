package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solcott.activitytracker.app.RouteShape
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.isLargeText
import io.github.solcott.activitytracker.app.ui.adaptive.rowLink
import io.github.solcott.activitytracker.app.ui.adaptive.tabular
import io.github.solcott.activitytracker.app.ui.map.TrailRatingColors
import io.github.solcott.activitytracker.app.ui.ratedPath
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.currentName

/**
 * A starred segment (DESIGN.md "Place row", the starred row): its line on a tile, its name over what it is and its length, the athlete's
 * own best at the end, then its [star]. Where the name would be left too little room beside the time, the time goes under the length; at
 * large text sizes the words go under the tile too, across the row, so no word breaks apart.
 */
@Composable
internal fun StarredSegmentRow(
    segment: SegmentView,
    shapes: SegmentTileShapes,
    onOpen: () -> Unit,
    enabled: Boolean,
    star: @Composable () -> Unit,
) {
    val row = Modifier.fillMaxWidth().rowLink(enabled, onClick = onOpen)
    if (isLargeText()) StackedRow(segment, shapes, row, star) else BesideRow(segment, shapes, row, star)
}

@Composable
private fun BesideRow(segment: SegmentView, shapes: SegmentTileShapes, modifier: Modifier = Modifier, star: @Composable () -> Unit) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        SegmentTile(segment, shapes)
        WordsAndBest(segment, Modifier.weight(1f))
        star()
    }
}

@Composable
private fun StackedRow(segment: SegmentView, shapes: SegmentTileShapes, modifier: Modifier = Modifier, star: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SegmentTile(segment, shapes)
            star()
        }
        Column(verticalArrangement = Arrangement.spacedBy(STACK_GAP)) {
            Words(segment)
            Column {
                BestTime(segment)
                BestLabel(segment)
            }
        }
    }
}

/**
 * The words with the time at the end of them, or under them where that would leave the words less than [LEAST_NAME], break one, or run the
 * name past two lines.
 */
@Composable
private fun WordsAndBest(segment: SegmentView, modifier: Modifier = Modifier) {
    Layout(
        contents =
            listOf(
                {
                    Name(segment)
                    About(segment)
                },
                {
                    BestTime(segment)
                    BestLabel(segment)
                },
            ),
        modifier,
    ) { (words, best), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val width = constraints.maxWidth
        val endWidth = best.maxOfOrNull { it.maxIntrinsicWidth(constraints.maxHeight) + BESIDE_GAP.roundToPx() } ?: 0
        // The words' least width is their longest word's, so none breaks apart.
        val least = maxOf(LEAST_NAME.roundToPx(), words.maxOf { it.minIntrinsicWidth(constraints.maxHeight) })
        val room = width - endWidth
        val name = words.first()
        val beside = room >= least && name.minIntrinsicHeight(room) < NAME_LINES * name.minIntrinsicHeight(Constraints.Infinity)
        val texts = words.map { it.measure(if (beside) loose.copy(maxWidth = room) else loose) }
        val textHeight = texts.sumOf { it.height }
        val lines = best.map { it.measure(loose) }
        val bestHeight = lines.sumOf { it.height }
        val under = if (lines.isEmpty()) 0 else STACK_GAP.roundToPx() + bestHeight
        val height = if (beside) maxOf(textHeight, bestHeight) else textHeight + under
        layout(width, height) {
            var textY = if (beside) (height - textHeight) / 2 else 0
            for (text in texts) {
                text.placeRelative(0, textY)
                textY += text.height
            }
            var y = if (beside) (height - bestHeight) / 2 else height - bestHeight
            for (line in lines) {
                line.placeRelative(if (beside) width - line.width else 0, y)
                y += line.height
            }
        }
    }
}

@Composable
private fun Words(segment: SegmentView) {
    Column {
        Name(segment)
        About(segment)
    }
}

@Composable
private fun Name(segment: SegmentView) {
    Text(segment.currentName, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp), fontWeight = FontWeight.SemiBold)
}

/** What it is, over its length. */
@Composable
private fun About(segment: SegmentView) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.bodyMedium
    Column {
        Text(StarredSegmentsTexts.line(segment).string(), style = style, color = muted)
        Text(
            StarredSegmentsTexts.length(segment, LocalUnitSystem.current).string(),
            style = style.tabular(),
            color = muted,
        )
    }
}

/** The athlete's own best; nothing with none, and where nobody is ranked. */
@Composable
private fun BestTime(segment: SegmentView) {
    val time = StarredSegmentsTexts.best(segment) ?: return
    Text(
        time.string(),
        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 24.sp, lineHeight = 30.sp).tabular(),
        fontWeight = FontWeight.Bold,
        maxLines = 1,
    )
}

/** What [BestTime] is, or "No time yet" in its place; nothing where nobody is ranked. */
@Composable
private fun BestLabel(segment: SegmentView) {
    val label = StarredSegmentsTexts.bestLabel(segment) ?: return
    Text(label.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * A segment's whole line on a tile, north up, in its rating's colour on that colour's casing; an empty tile when the line can't be read.
 * Only the rating is read out: the drawing says nothing in words.
 */
@Composable
private fun SegmentTile(segment: SegmentView, shapes: SegmentTileShapes) {
    val rating = StarredSegmentsTexts.rating(segment)
    val label = rating?.label?.string()
    val colors = TrailRatingColors.current()
    val line = segment.record.line
    Box(
        Modifier.size(TILE)
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp))
            .testTag(TestTags.SEGMENT_TILE)
            .then(if (label == null) Modifier else Modifier.semantics { contentDescription = label }),
    ) {
        Spacer(
            Modifier.matchParentSize().drawWithCache {
                val path = shapes.path(line, side = size.width, pad = TILE_PAD.toPx())
                onDrawBehind { if (path != null) ratedPath(path, rating, colors, LINE_WIDTH, LINE_CASING) }
            },
        )
    }
}

/**
 * The lines the list has drawn, each worked out once for as long as the list is open: a line can hold thousands of points, and a row
 * scrolled away and back is a new one. [shape] is what works one out.
 */
@Stable
internal class SegmentTileShapes(
    private val shape: (line: String, side: Double, pad: Double) -> RouteShape? = { line, side, pad ->
        RouteShape.ofSegment(line, side, side, pad)
    },
) {
    private data class Key(val line: String, val side: Float, val pad: Float)

    private val paths = mutableMapOf<Key, Path?>()

    /** [line]'s path on a square tile [side] wide with [pad] kept clear round it; null when it can't be read. */
    fun path(line: String, side: Float, pad: Float): Path? {
        val key = Key(line, side, pad)
        if (key !in paths) paths[key] = shape(line, side.toDouble(), pad.toDouble())?.toPath()
        return paths[key]
    }

    private fun RouteShape.toPath() =
        Path().apply {
            for (piece in pieces) {
                piece.points.forEachIndexed { index, point ->
                    if (index == 0) moveTo(point.x.toFloat(), point.y.toFloat()) else lineTo(point.x.toFloat(), point.y.toFloat())
                }
            }
        }
}

private val TILE = 88.dp
private val TILE_PAD = 8.dp
private val LINE_WIDTH = 3.5.dp
private val LINE_CASING = 2.5.dp
private val STACK_GAP = 6.dp
private val BESIDE_GAP = 10.dp

/** The least width the name keeps beside the time. */
private val LEAST_NAME = 100.dp

/** Beside the time the name stays under this many times the height of one line: two lines, whose spacing makes them more than twice one. */
private const val NAME_LINES = 2.5f
