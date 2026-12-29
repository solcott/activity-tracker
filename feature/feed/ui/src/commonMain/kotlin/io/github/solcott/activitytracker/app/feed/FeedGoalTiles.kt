package io.github.solcott.activitytracker.app.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.goals.GoalGlance
import io.github.solcott.activitytracker.app.ui.GoalBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppHighlight
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTile
import io.github.solcott.activitytracker.app.ui.adaptive.LocalPageBleed
import io.github.solcott.activitytracker.app.ui.adaptive.pageBleed
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.goal_all
import io.github.solcott.activitytracker.composeApp.resources.goal_your_goals
import io.github.solcott.activitytracker.lexicon.app.GoalView
import org.jetbrains.compose.resources.stringResource

/**
 * Your goals, at the head of the athlete's own Following feed (goals/goals-page): a heading with All goals, then a tile per goal in
 * progress in a row that scrolls sideways, this week's first. Each tile is its kind and period, its figure, and its bar or session marks,
 * and reads as its goal, value and target.
 */
@Composable
internal fun FeedGoalTiles(goals: GoalGlance, onAll: () -> Unit, onGoal: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        AppGroupHeader(
            stringResource(Res.string.goal_your_goals),
            trailing = {
                AppTextButton(onClick = onAll, Modifier.offset(x = AppHighlight.Horizontal)) { Text(stringResource(Res.string.goal_all)) }
            },
            top = 0.dp,
            inset = 0.dp,
        )
        // On a phone the tiles scroll to the page's edge rather than clipping short of it.
        LazyRow(
            Modifier.pageBleed(),
            contentPadding = PaddingValues(horizontal = LocalPageBleed.current ?: 0.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(goals.shown, key = { it.uri.value }) { goal -> GoalTile(goals, goal) { onGoal(goal.uri.value) } }
        }
    }
}

@Composable
private fun GoalTile(goals: GoalGlance, goal: GoalView, onClick: () -> Unit) {
    val spoken = goals.spoken(goal).string()
    AppTile(Modifier.width(TILE_WIDTH), onClick) {
        Column(
            Modifier.padding(12.dp).clearAndSetSemantics { contentDescription = spoken },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                goals.kicker(goal).string(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                goals.progress(goal)?.string().orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            val marks = goals.marks(goal)
            when {
                marks > 0 -> SessionMarks(marks, goals.marksDone(goal))
                goals.showsBar(goal) -> GoalBar(goals.share(goal), goals.paceShare(goal))
            }
        }
    }
}

/** A sessions goal's sessions as dots: filled for each done. */
@Composable
private fun SessionMarks(count: Int, done: Int) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { i ->
            val shape = CircleShape
            Box(
                Modifier.size(MARK)
                    .then(if (i < done) Modifier.background(colors.primary, shape) else Modifier.border(1.5.dp, colors.outline, shape)),
            )
        }
    }
}

private val TILE_WIDTH = 168.dp
private val MARK = 8.dp
