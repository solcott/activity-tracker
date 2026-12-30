package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubEventSamples
import io.github.solcott.activitytracker.app.club.ClubEventTexts
import io.github.solcott.activitytracker.app.club.ClubPieceSamples
import io.github.solcott.activitytracker.app.club.ClubRowKind
import io.github.solcott.activitytracker.app.club.ClubSamples
import io.github.solcott.activitytracker.app.club.ClubUi
import io.github.solcott.activitytracker.app.ui.ClubEventCard
import io.github.solcott.activitytracker.app.ui.ClubEventDateRow
import io.github.solcott.activitytracker.app.ui.ClubRow
import io.github.solcott.activitytracker.app.ui.EventDateBlock

// The club pieces the club screens share (clubs/club-page): the row in each of its lists (a member's club, a request, a ranked result),
// and the event card with its dates.

@PreviewTest
@PreviewComponentVariants
@Composable
private fun ClubRows() {
    ComponentPreview {
        val (owner, member, other) = ClubPieceSamples.rows
        ClubRow(owner, ClubRowKind.Member, onClick = {})
        ClubRow(member, ClubRowKind.Member, onClick = {})
        ClubRow(other, ClubRowKind.Requested, onClick = {})
        ClubRow(owner.copy(viewer = null, distance = 18_000), ClubRowKind.Result, onClick = {}, ranked = true)
    }
}

/** The event card (clubs/club-events): a series with its dates link, a cancelled social, a full ride, a past one, and with its club. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ClubEventCards() {
    ComponentPreview {
        ClubEventCard(ClubEventSamples.tuesday, onClick = {}, onMoreDates = {})
        ClubEventCard(ClubEventSamples.cancelledSocial, onClick = {})
        ClubEventCard(ClubEventSamples.dawnPatrol, onClick = {})
        ClubEventCard(ClubEventSamples.past[0], onClick = {}, past = true)
        ClubEventCard(ClubEventSamples.dawnPatrol, onClick = {}, club = ClubPieceSamples.rows[0])
    }
}

/** The date block and a series' date rows. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun ClubEventDates() {
    ComponentPreview {
        EventDateBlock(ClubEventTexts.dateBlock(ClubEventSamples.tuesday))
        ClubEventSamples.seriesDates.take(3).forEach { ClubEventDateRow(it, onClick = {}) }
    }
}

/** Text at twice its size: the chips keep their gap under the tabs as they grow (DESIGN.md "Under the control"). */
@PreviewTest
@Preview(name = "large-text", widthDp = 400, heightDp = 1500, fontScale = 2f, device = SCREENSHOT_DEVICE)
@Composable
private fun ClubStatsLargeText() {
    ScreenPreview { ClubUi(ClubSamples.stats.loaded()) }
}
