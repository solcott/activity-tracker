package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppCardColors
import io.github.solcott.activitytracker.app.ui.adaptive.quietLink
import io.github.solcott.activitytracker.app.ui.string

/**
 * A whitewater section's flow at the head of its Conditions card, after any official status (segments/path-page, DESIGN.md's Conditions):
 * the verdict word (ink, semibold), the figure (bold; muted once stale) and the trend muted at the trailing end, then the range bar (a
 * neutral track, the runnable range a deeper neutral, the reading an ink marker ringed in the card's surface) with Low, the range and High
 * under it, then the muted gauge line, which opens the gauge's USGS page. Low, Runnable and High are words: nothing in it is red, amber,
 * green or violet ([RiverFlowColors]).
 */
@Composable
internal fun RiverFlowBlock(block: RiverFlowBlock, modifier: Modifier = Modifier) {
    val colors = RiverFlowColors.current()
    Column(modifier.fillMaxWidth().testTag(TestTags.RIVER_FLOW), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (block.hasFigure) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                block.word?.let {
                    Text(it.string(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = colors.word)
                }
                block.figure?.let {
                    Text(
                        it.string(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (block.stale) colors.muted else colors.word,
                    )
                }
                Spacer(Modifier.weight(1f))
                block.trend?.let { Text(it.string(), style = MaterialTheme.typography.bodySmall, color = colors.muted) }
            }
        }
        block.bar?.let { RangeBar(it, colors) }
        GaugeLine(block.line, block.gaugeUrl, colors)
    }
}

/** The range bar and its labels: Low, the range and High, muted, under it. */
@Composable
private fun RangeBar(bar: FlowBar, colors: RiverFlowColors) {
    val spoken = AppText.dotted(bar.range).string()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Canvas(Modifier.fillMaxWidth().height(MARKER_HEIGHT).testTag(TestTags.RIVER_FLOW_BAR).semantics { contentDescription = spoken }) {
            val track = TRACK.toPx()
            val top = (size.height - track) / 2
            val corner = CornerRadius(track / 2)
            drawRoundRect(colors.track, Offset(0f, top), Size(size.width, track), corner)
            drawRoundRect(
                colors.range,
                Offset(size.width * bar.rangeStart, top),
                Size(size.width * (bar.rangeEnd - bar.rangeStart), track),
                CornerRadius(RANGE_CORNER.toPx()),
            )
            val ring = RING.toPx()
            val width = MARKER_WIDTH.toPx()
            val x = (size.width * bar.marker).coerceIn(width / 2 + ring, size.width - width / 2 - ring)
            drawRoundRect(
                colors.ring,
                Offset(x - width / 2 - ring, 0f),
                Size(width + ring * 2, size.height),
                CornerRadius(width / 2 + ring),
            )
            drawRoundRect(colors.marker, Offset(x - width / 2, ring), Size(width, size.height - ring * 2), CornerRadius(width / 2))
        }
        Row(Modifier.fillMaxWidth()) {
            listOf(bar.low, bar.range, bar.high).forEachIndexed { i, label ->
                if (i > 0) Spacer(Modifier.weight(1f))
                Text(label.string(), style = MaterialTheme.typography.labelSmall, color = colors.muted)
            }
        }
    }
}

/** The gauge's line, muted, opening its USGS page when there is one. */
@Composable
private fun GaugeLine(line: AppText, url: String?, colors: RiverFlowColors) {
    val uriHandler = LocalUriHandler.current
    Text(
        line.string(),
        Modifier.testTag(TestTags.RIVER_GAUGE_LINE).then(if (url != null) Modifier.quietLink { uriHandler.openUri(url) } else Modifier),
        style = MaterialTheme.typography.bodySmall,
        color = colors.muted,
    )
}

/**
 * The flow block's colours, all neutral from the theme (segments/path-page: "Words and marks SHALL take no red, amber, green or violet"):
 * the word and marker in ink, the rest muted, the track and range two neutrals, and the marker's ring the card's surface.
 */
@Immutable
internal class RiverFlowColors(
    val word: Color,
    val muted: Color,
    val track: Color,
    val range: Color,
    val marker: Color,
    val ring: Color,
) {
    /** Every colour the block draws with. */
    val all: List<Color>
        get() = listOf(word, muted, track, range, marker, ring)

    companion object {
        @Composable
        @ReadOnlyComposable
        fun current(): RiverFlowColors =
            RiverFlowColors(
                word = MaterialTheme.colorScheme.onSurface,
                muted = MaterialTheme.colorScheme.onSurfaceVariant,
                track = MaterialTheme.colorScheme.surfaceContainerHighest,
                range = MaterialTheme.colorScheme.outlineVariant,
                marker = MaterialTheme.colorScheme.onSurface,
                ring = AppCardColors.container,
            )
    }
}

private val TRACK: Dp = 10.dp
private val RANGE_CORNER: Dp = 2.dp
private val MARKER_WIDTH: Dp = 4.dp
private val MARKER_HEIGHT: Dp = 18.dp
private val RING: Dp = 2.dp
