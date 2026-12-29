package io.github.solcott.activitytracker.app.inbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.club.ClubRowKind
import io.github.solcott.activitytracker.app.ui.ClubAvatar
import io.github.solcott.activitytracker.app.ui.ClubRow
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.StatusBadge
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.app.ClubEventUpdate
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic

/**
 * Your clubs (clubs/club-updates; DESIGN.md, Inbox): each club that approved the athlete's request, then a row for each of their events
 * that changed, folded together. It loads and fails with Latest, which says so.
 */
internal fun LazyListScope.yourClubs(state: InboxState) {
    item(key = "yourClubs") {
        var open by rememberSaveable { mutableStateOf(false) }
        val clubs = state.yourClubs
        val updates = clubs.updatesShown(open)
        val approved = clubs.approvedShown(open)
        AppGroup(title = InboxClubTexts.title.string()) {
            approved.forEachIndexed { index, club -> ApprovedClubCard(state, club, divider = index > 0) }
            if (approved.isNotEmpty() && updates.isNotEmpty()) AppStripDivider()
            AppStripRows(updates) { _, update -> ClubUpdateRow(state, update) }
            ShowAll(clubs.count, open) { open = true }
        }
    }
}

/** A club that approved the athlete's request to join: its row, that it did, and Open, which finishes joining, its one action. */
@Composable
private fun ApprovedClubCard(state: InboxState, club: ClubViewBasic, divider: Boolean) {
    val open = { state.eventSink(InboxEvent.OpenApprovedClub(club.did)) }
    DecisionCard(
        lead = { ClubRow(club, ClubRowKind.Invite, onClick = open, placement = HighlightPlacement.Fill) },
        asks = InboxClubTexts.approved.string(),
        enabled = true,
        decline = null,
        primary = InboxClubTexts.open,
        onPrimary = open,
        divider = divider,
    )
}

/**
 * An event of the athlete's that changed: the club's square picture, what happened, a dot before that while it's new, then the event with
 * when it starts, and the event page's own badge for it. The whole row opens the event.
 */
@Composable
private fun ClubUpdateRow(state: InboxState, update: ClubEventUpdate) {
    val now = LocalClock.current.now()
    val zone = LocalTimeZone.current
    val spoken = InboxClubTexts.spoken(update, now, zone).string()
    val club = InboxClubTexts.club(update).string()
    Row(
        Modifier.fillMaxWidth()
            .highlight(placement = HighlightPlacement.Fill)
            .clickable(role = Role.Button) { state.eventSink(InboxEvent.OpenEvent(update)) }
            .highlightInset(placement = HighlightPlacement.Fill)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
            },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        ClubAvatar(update.club.value, club, update.clubAvatar, size = 40.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            InboxSentence(InboxClubTexts.what(update).string(), club, isNew = update.isNew == true)
            Text(
                InboxClubTexts.line(update, now, zone).string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val badge = Modifier.padding(top = 4.dp)
            InboxClubTexts.status(update)?.let { StatusBadge(it, badge) }
            InboxClubTexts.answer(update)?.let { MarkBadge(it.string(), badge) }
        }
    }
}
