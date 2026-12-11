package io.github.solcott.activitytracker.app.goals

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.AudienceMark
import io.github.solcott.activitytracker.app.ui.adaptive.AppCardColors
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts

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

/** An event's date block: the month over the day, on a tile. */
@Composable
fun GoalDateBlock(month: AppText?, day: AppText?, modifier: Modifier = Modifier) {
    Column(
        modifier
            .widthIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(AppCardColors.tile)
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

/** A card's kicker: small capitals in the muted colour ("THIS WEEK · DEC 7–13"). */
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

/** A row of a goal card that opens something: the whole row is the target, its highlight filling the card (DESIGN.md "Card rows"). */
@Composable
fun GoalCardRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placement: HighlightPlacement = HighlightPlacement.Fill,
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
