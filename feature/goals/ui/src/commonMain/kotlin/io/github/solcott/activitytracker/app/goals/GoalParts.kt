package io.github.solcott.activitytracker.app.goals

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.AudienceMark
import io.github.solcott.activitytracker.app.ui.GoalKicker
import io.github.solcott.activitytracker.app.ui.GoalPanel
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppTileDefaults
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.goal_undo
import org.jetbrains.compose.resources.stringResource

/** Who may see the goal, as the athlete's own pages mark it ("Only me"). */
@Composable
fun GoalAudience(visibility: String?, modifier: Modifier = Modifier) {
    val shown = visibility ?: "self"
    AudienceMark(
        VisibilityTexts.mark(shown).string(),
        VisibilityTexts.markDescription(shown).string(),
        VisibilityTexts.markIcon(shown),
        modifier,
    )
}

/** [content] as a [GoalPanel] under [title] (its goal's name unless the page says more), with who sees it and Undo where it has them. */
@Composable
fun GoalContentPanel(
    content: GoalPanelContent,
    modifier: Modifier = Modifier,
    tall: Boolean = false,
    onClick: (() -> Unit)? = null,
    onUndo: (() -> Unit)? = null,
    title: @Composable () -> Unit = { Text(content.name.string(), style = MaterialTheme.typography.bodyLarge) },
) {
    val audience = content.audience
    GoalPanel(
        figure = content.figure.string(),
        trailing = content.trailing?.string(),
        share = content.share,
        pace = content.pace,
        spoken = content.spoken.string(),
        title = title,
        modifier = modifier,
        met = content.met,
        setAside = content.setAside,
        tall = tall,
        onClick = onClick,
        undoLabel = stringResource(Res.string.goal_undo).takeIf { content.offersUndo },
        onUndo = onUndo,
        mark = audience?.let { { GoalAudience(it) } },
    )
}

/** An event's date block: the month over the day, on a tile. */
@Composable
fun GoalDateBlock(month: AppText?, day: AppText?, modifier: Modifier = Modifier) {
    Column(
        modifier
            .widthIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(AppTileDefaults.color)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            month?.string().orEmpty().uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(day?.string().orEmpty(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** The list key of a goal page's [GoalHead], whose leaving the screen puts the name in the bar. */
internal const val HEAD_KEY = "head"

/**
 * A goal page's head, a goal's or a club goal's: the [kicker] over the [name], then [below] (the athlete's own goal adds who sees it). The
 * page's bar shows the name once this has scrolled away.
 */
@Composable
fun GoalHead(kicker: AppText, name: String, modifier: Modifier = Modifier, below: @Composable ColumnScope.() -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        GoalKicker(kicker)
        Text(name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        below()
    }
}

/**
 * A goal page's figure, under its [title] when it has one: the [figure] large ("3,920 of 10,000 km"), how it stands ([line]) and then
 * [content], the period's bar or the span's running total.
 */
@Composable
fun GoalFigureGroup(
    figure: String,
    line: String?,
    modifier: Modifier = Modifier,
    title: String? = null,
    top: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    AppGroup(modifier, title = title, top = top, inset = 0.dp, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(figure, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        line?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        content()
    }
}

/** A row of goals that opens something: the whole row is the target (DESIGN.md "Card rows"). */
@Composable
fun GoalRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placement: HighlightPlacement = HighlightPlacement.Row,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .fillMaxWidth()
            .highlight(placement = placement)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .highlightInset(clickable = enabled, placement = placement),
    ) {
        content()
    }
}
