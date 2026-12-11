package io.github.solcott.activitytracker.app.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitch
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.goal_say_when_met
import org.jetbrains.compose.resources.stringResource

/** The Say when it's met switch (goals/goal-met-marks): a switch row filling its card, [line] under its label. */
@Composable
internal fun SayWhenMetSwitch(on: Boolean, line: String, enabled: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .testTag(GoalTags.SAY_WHEN_MET)
            .highlight(placement = HighlightPlacement.Fill)
            .toggleable(on, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .highlightInset(placement = HighlightPlacement.Fill),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(Res.string.goal_say_when_met),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            )
            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AppSwitch(on, onCheckedChange = null, enabled = enabled)
    }
}

/** The goals screens' test tags. */
internal object GoalTags {
    const val SAY_WHEN_MET = "goalSayWhenMet"
    const val MARKED_BY = "goalMarkedBy"
}
