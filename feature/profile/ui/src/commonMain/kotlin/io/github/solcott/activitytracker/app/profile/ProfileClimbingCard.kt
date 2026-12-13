package io.github.solcott.activitytracker.app.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.chart.PyramidBars
import io.github.solcott.activitytracker.app.ui.string

/**
 * The profile's Climbing card (climbing/route-ticks), after the Goals card: the hardest route and the hardest boulder as Stat Blocks beside
 * a still mini-pyramid of the system with the most sends, then "47 sends in 12 months ›"; the whole card opens the pyramid page.
 */
@Composable
internal fun ProfileClimbingCard(state: ProfileState, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.testTag(CLIMBING_CARD_TAG)) {
        AppSectionHeader(state.climbingTitle.string())
        AppCard(onClick = onOpen) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    state.climbingFigures.forEach { AppStat(it.value.string(), it.label.string(), Modifier.weight(1f)) }
                    state.climbingChart?.let { PyramidBars(it, Modifier.width(MINI_PYRAMID), compact = true) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        state.climbingSends.string(),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private val MINI_PYRAMID = 96.dp

/** Where tests find the Climbing card. */
internal const val CLIMBING_CARD_TAG = "profile-climbing"
