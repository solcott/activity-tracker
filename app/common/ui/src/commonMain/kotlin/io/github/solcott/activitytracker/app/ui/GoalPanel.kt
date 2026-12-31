package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.FocusRing
import io.github.solcott.activitytracker.app.ui.adaptive.LocalPageBleed
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.flushEnd
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.isLargeText
import io.github.solcott.activitytracker.app.ui.adaptive.pageBleed
import io.github.solcott.activitytracker.app.ui.adaptive.tabular
import io.github.solcott.activitytracker.app.ui.theme.GoalPanelColors
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme

/**
 * A goal as a panel (goals/goals-page, DESIGN.md "Goal panel"): [title] at the top, the [figure] as the largest text at the foot with
 * [trailing] after it (under it where one line can't hold both), and a violet fill as wide as the [share] done, closed by a solid line
 * along the fill's foot, with a notch at the panel's top and foot where even [pace] stands (null: none). [met], it is solid violet with a
 * check; [setAside], its figure is muted. On a phone it runs across the page, and keeps to the column, rounded, in a wider window. The
 * whole panel is one button opening [onClick] and read as [spoken]; [onUndo] is a control of its own in its top trailing corner. [mark]
 * sits at the top's end (who sees it), and [tall] is the one on a goal's own page.
 */
@Composable
fun GoalPanel(
    figure: String,
    trailing: String?,
    share: Double,
    pace: Double?,
    spoken: String,
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    met: Boolean = false,
    setAside: Boolean = false,
    tall: Boolean = false,
    onClick: (() -> Unit)? = null,
    undoLabel: String? = null,
    onUndo: (() -> Unit)? = null,
    mark: (@Composable () -> Unit)? = null,
) {
    // The list's text stops short of the page's edge only on a phone, where the panel crosses it ([LocalPageBleed]).
    val wide = (LocalPageBleed.current ?: 0.dp) == 0.dp
    val shape = if (wide) RoundedCornerShape(CORNER) else RectangleShape
    val focus = FocusRing.indication(shape)
    Box(modifier.pageBleed().fillMaxWidth()) {
        GoalPanelColorScheme(met) {
            val colors = MaterialTheme.colorScheme
            val ground = if (met) GoalPanelColors.Met else colors.surfaceContainer
            val progress =
                ProgressColors(ground, fill = GoalPanelColors.fill(LocalDarkTheme.current), line = colors.primary, ink = colors.onSurface)
            Column(
                Modifier.fillMaxWidth()
                    .testTag(GoalPanelTag)
                    .clip(shape)
                    .drawBehind {
                        drawRect(ground)
                        if (!met) drawProgress(share, pace, progress)
                    }
                    .then(
                        if (onClick == null) Modifier
                        else
                            Modifier.clickable(interactionSource = null, indication = focus, role = Role.Button, onClick = onClick)
                                .handCursor(),
                    )
                    .semantics(mergeDescendants = true) { contentDescription = spoken }
                    .heightIn(min = if (tall) TALL else HEIGHT)
                    .padding(PADDING),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Said by the panel as one.
                Row(
                    Modifier.fillMaxWidth().clearAndSetSemantics {},
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.weight(1f)) { title() }
                    if (met) PlatformIcon(AppIcon.Check, contentDescription = null, Modifier.size(24.dp))
                    mark?.invoke()
                    // Holds Undo's place; the button lies over it.
                    undoLabel?.let { Text(it, Modifier.alpha(0f), style = MaterialTheme.typography.labelLarge) }
                }
                Figures(figure, trailing, setAside, Modifier.padding(top = 8.dp).clearAndSetSemantics {})
            }
            if (undoLabel != null && onUndo != null) {
                AppTextButton(onClick = onUndo, Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = PADDING).flushEnd()) {
                    Text(undoLabel)
                }
            }
        }
    }
}

/** The page's colours and ink for the panel's words, white on a met panel's violet. */
@Composable
private fun GoalPanelColorScheme(met: Boolean, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scheme =
        if (!met) colors
        else
            colors.copy(
                onSurface = GoalPanelColors.OnMet,
                onSurfaceVariant = GoalPanelColors.OnMet,
                primary = GoalPanelColors.OnMet,
            )
    MaterialTheme(colorScheme = scheme) { CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content) }
}

/** The figure with what's left trailing it, under it at large text sizes and where one line can't hold both. */
@Composable
private fun Figures(figure: String, trailing: String?, setAside: Boolean, modifier: Modifier = Modifier) {
    val color = if (setAside) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    val figureStyle = MaterialTheme.typography.displaySmall.copy(fontSize = FIGURE, lineHeight = FIGURE_LINE).tabular()
    // A figure too long for the panel shrinks to stay on one line.
    val figureSize = TextAutoSize.StepBased(minFontSize = FIGURE_MIN, maxFontSize = FIGURE)
    val words: @Composable (Modifier) -> Unit = { wordsModifier ->
        trailing?.let {
            Text(it, wordsModifier, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = color)
        }
    }
    if (isLargeText()) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                figure,
                style = figureStyle,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                softWrap = false,
                autoSize = figureSize,
            )
            words(Modifier)
        }
    } else {
        FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                figure,
                Modifier.alignByBaseline().padding(end = 12.dp),
                style = figureStyle,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                softWrap = false,
                autoSize = figureSize,
            )
            words(Modifier.alignByBaseline())
        }
    }
}

/** What a panel's progress is drawn in: the panel's own ground, the fill, the line along its foot and the notches. */
private data class ProgressColors(val ground: Color, val fill: Color, val line: Color, val ink: Color)

/** The fill with its line along the foot, then even pace's notches, mirrored right to left. */
private fun DrawScope.drawProgress(share: Double, pace: Double?, colors: ProgressColors) {
    val (ground, fill, line, ink) = colors
    val rtl = layoutDirection == LayoutDirection.Rtl
    // A rect [width] wide, [start] from the leading edge.
    fun bar(color: Color, start: Float, width: Float, top: Float, height: Float) =
        drawRect(color, Offset(if (rtl) size.width - start - width else start, top), Size(width, height))

    val done = size.width * share.coerceIn(0.0, 1.0).toFloat()
    val lineHeight = LINE.toPx()
    bar(fill, 0f, done, 0f, size.height)
    bar(line, 0f, done, size.height - lineHeight, lineHeight)
    if (pace == null) return
    val width = NOTCH_WIDTH.toPx()
    val height = NOTCH_HEIGHT.toPx()
    val gap = NOTCH_GAP.toPx()
    val start = (size.width * pace.toFloat() - width / 2).coerceIn(0f, size.width - width)
    bar(ink, start, width, 0f, height)
    // The foot's notch stands on the line, a gap of the panel's ground round it.
    bar(ground, start - gap, width + gap * 2, size.height - height - gap, height + gap)
    bar(ink, start, width, size.height - height, height)
}

private val HEIGHT = 132.dp
private val TALL = 220.dp
private val PADDING = 16.dp
private val CORNER = 12.dp
private val LINE = 6.dp
private val NOTCH_WIDTH = 3.dp
private val NOTCH_HEIGHT = 12.dp
private val NOTCH_GAP = 2.dp
private val FIGURE = 44.sp
private val FIGURE_MIN = 20.sp
private val FIGURE_LINE = 1.15.em

/** The test tag of a [GoalPanel]'s own surface. */
const val GoalPanelTag = "goal-panel"
