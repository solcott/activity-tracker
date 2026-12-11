package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.goals.GoalGlance
import io.github.solcott.activitytracker.app.ui.GoalBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.goal_all
import io.github.solcott.activitytracker.composeApp.resources.goals_title
import io.github.solcott.activitytracker.lexicon.app.GoalView
import org.jetbrains.compose.resources.stringResource

/**
 * The profile's Goals card (goals/goals-page, "What's left now"): on the athlete's own profile this week's line, then up to three goals in
 * progress, each its name, figure and bar, and All goals opening the Goals page.
 */
@Composable
internal fun ProfileGoalsCard(goals: GoalGlance, onAll: () -> Unit, onGoal: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        AppSectionHeader(stringResource(Res.string.goals_title)) {
            AppTextButton(onClick = onAll) { Text(stringResource(Res.string.goal_all)) }
        }
        AppCard {
            Column(Modifier.padding(horizontal = 16.dp)) {
                goals.weekLine?.let {
                    Text(
                        it.string(),
                        Modifier.padding(top = 12.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                goals.rows.forEachIndexed { i, goal ->
                    if (i > 0) AppStripDivider()
                    GoalRow(goals, goal) { onGoal(goal.uri.value) }
                }
            }
        }
    }
}

@Composable
private fun GoalRow(goals: GoalGlance, goal: GoalView, onClick: () -> Unit) {
    val spoken = goals.spoken(goal).string()
    Column(
        Modifier.fillMaxWidth()
            .highlight(placement = HighlightPlacement.Fill)
            .clickable(role = Role.Button, onClick = onClick)
            .highlightInset(placement = HighlightPlacement.Fill)
            .clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(goals.name(goal).string(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            goals.progress(goal)?.let {
                Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (goals.showsBar(goal)) GoalBar(goals.share(goal), goals.paceShare(goal))
    }
}
