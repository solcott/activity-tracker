package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.calendar.WeekDay
import kotlinx.collections.immutable.ImmutableList

/**
 * A week from Monday to Sunday (DESIGN.md "Week strip"): each day's initial over a mark, today's initial bold, past days muted, and a ring
 * in ink on a [WeekDay.marked] day. The strip reads as one element, [spoken]; each marked day is also a button of its own, named by
 * [WeekDay.spoken], which [onDay] answers. Kotlin's `WeekStrip` chooses the days; iOS draws the same as `WeekStrip`.
 */
@Composable
fun WeekStrip(days: ImmutableList<WeekDay>, spoken: String, onDay: (WeekDay) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().semantics { contentDescription = spoken }, horizontalArrangement = Arrangement.SpaceBetween) {
        days.forEach { day -> Day(day, onDay, Modifier.weight(1f)) }
    }
}

@Composable
private fun Day(day: WeekDay, onDay: (WeekDay) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val ink = if (day.past) colors.onSurfaceVariant else colors.onSurface
    val name = day.spoken?.string()
    val semantics =
        if (day.marked && name != null) {
            Modifier.clip(MARK_SHAPE)
                .clickable(role = Role.Button) { onDay(day) }
                .clearAndSetSemantics {
                    contentDescription = name
                    role = Role.Button
                }
        } else {
            Modifier.clearAndSetSemantics {}
        }
    Column(modifier.then(semantics), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            day.label.string(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (day.today) FontWeight.Bold else FontWeight.Normal,
            color = if (day.today) colors.onSurface else colors.onSurfaceVariant,
        )
        Box(
            Modifier.size(MARK).then(if (day.marked) Modifier.border(RING, ink, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(DOT)
                    .background(
                        when {
                            day.marked -> ink
                            day.today -> colors.onSurface
                            day.past -> colors.outlineVariant
                            else -> colors.outline
                        },
                        CircleShape,
                    ),
            )
        }
    }
}

private val MARK = 28.dp
private val DOT = 6.dp
private val RING = 2.dp
private val MARK_SHAPE = RoundedCornerShape(8.dp)
