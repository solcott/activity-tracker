package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.AppText
import kotlin.math.roundToInt

/**
 * A goal's progress bar (DESIGN.md "Goal bar"): the share done in the chart colour on a grey track, lighter while [dimmed] (skipped or
 * paused), and an ink tick where even pace stands today ([pace], none outside the period). Decorative: its row reads the figure.
 */
@Composable
fun GoalBar(share: Double, pace: Double?, modifier: Modifier = Modifier, dimmed: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val fill = if (dimmed) colors.onSurfaceVariant.copy(alpha = DIM_ALPHA) else colors.primary
    Layout(
        content = {
            Box(Modifier.clip(BAR_SHAPE).background(colors.surfaceContainerHighest))
            Box(Modifier.clip(BAR_SHAPE).background(fill))
            Box(Modifier.background(colors.onSurface))
        },
        modifier = modifier.fillMaxWidth().height(TICK_HEIGHT).clearAndSetSemantics {},
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val barHeight = BAR_HEIGHT.roundToPx()
        val height = TICK_HEIGHT.roundToPx()
        val track = measurables[0].measure(Constraints.fixed(width, barHeight))
        val done = measurables[1].measure(Constraints.fixed((width * share.coerceIn(0.0, 1.0)).roundToInt(), barHeight))
        val tick = pace?.let { measurables[2].measure(Constraints.fixed(TICK_WIDTH.roundToPx(), height)) }
        layout(width, height) {
            val top = (height - barHeight) / 2
            track.place(0, top)
            done.place(0, top)
            tick?.place(((width * pace.coerceIn(0.0, 1.0)).roundToInt() - tick.width / 2).coerceIn(0, width - tick.width), 0)
        }
    }
}

/**
 * A goal card's kicker: small capitals in the muted colour ("THIS WEEK · DEC 7–13", "DECEMBER GOAL"), as on the Goals page, a goal's page
 * and the club page's goal cards. Static text, so never in the accent colour (DESIGN.md "Colors").
 */
@Composable
fun GoalKicker(text: AppText, modifier: Modifier = Modifier) {
    Text(
        text.string().uppercase(),
        modifier,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val BAR_HEIGHT = 8.dp
private val TICK_HEIGHT = 14.dp
private val TICK_WIDTH = 2.dp
private val BAR_SHAPE = RoundedCornerShape(4.dp)
private const val DIM_ALPHA = 0.4f
