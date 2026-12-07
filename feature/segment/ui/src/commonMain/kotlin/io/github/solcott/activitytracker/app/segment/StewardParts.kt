package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.ClubAvatar
import io.github.solcott.activitytracker.app.ui.DomainBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.string

// A trail organization's word on the Trail and Segment pages (segments/trail-updates): the steward line under the name, and what it
// adds to the Conditions card.

/** "Looked after by Draper Trail Alliance" with the club's avatar and domain badge; one element to a screen reader, opening the club. */
@Composable
internal fun StewardLineRow(line: StewardLine, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val description = line.spoken.string()
    val text = line.text.string()
    Row(
        modifier
            .clickable(role = Role.Button) { onOpen(line.club) }
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick {
                    onOpen(line.club)
                    true
                }
            }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ClubAvatar(line.club, line.name, line.avatar, size = 24.dp)
        Text(text, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium)
        line.domain?.let { DomainBadge(it) }
    }
}

/**
 * What the steward adds to a Conditions card: its status lines in the status band's treatment (the stricter first when a land manager
 * disagrees), its notice with photos and byline, the tags it reported, and the next work day with Help out.
 */
@Composable
internal fun StewardCardBlock(card: StewardCard, onOpenWorkday: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        card.lines.forEach { StatusLineBand(it) }
        card.notice?.let { notice ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(notice.text, style = MaterialTheme.typography.bodyMedium)
                if (notice.photos.isNotEmpty()) PhotoStrip(notice.photos, more = null, onOpen = {})
                Text(notice.byline.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        card.tagsLine?.let {
            Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        card.workday?.let { WorkdayRow(it, onOpenWorkday) }
    }
}

/** One status line ("Closed until May 3") as the status band draws it, its source ("Per Draper Trail Alliance · 2 days ago") muted. */
@Composable
private fun StatusLineBand(line: TrailStatusLine) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(8.dp),
        color = if (line.closed) colors.errorContainer else colors.surfaceContainerHigh,
        contentColor = if (line.closed) colors.onErrorContainer else colors.onSurface,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PlatformIcon(
                if (line.closed) AppIcon.Closed else AppIcon.Check,
                null,
                tint = if (line.closed) colors.onErrorContainer else colors.onSurfaceVariant,
                size = 20.dp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(line.title.string(), style = MaterialTheme.typography.titleSmall)
                line.source?.let {
                    Text(
                        it.string(),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** "Work day · Sat, Apr 26, 8:00 AM" over "Bridge approach · 9 going", with Help out (outlined) opening the event. */
@Composable
private fun WorkdayRow(workday: WorkdayStrip, onOpen: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
            Text(workday.title.string(), style = MaterialTheme.typography.titleSmall)
            Text(workday.line.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AppSecondaryButton(onClick = { onOpen(workday.event) }) { Text(workday.helpOut.string()) }
    }
}
