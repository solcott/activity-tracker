package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubPieceSamples
import io.github.solcott.activitytracker.app.ui.ClubHeaderMosaic
import io.github.solcott.activitytracker.app.ui.ClubRow
import io.github.solcott.activitytracker.app.ui.MarkBadge

// The club pieces the club screens share (clubs/club-page): the row, with its role badge or something in its place, and the header mosaic.

@PreviewTest
@PreviewComponentVariants
@Composable
private fun ClubRows() {
    ComponentPreview {
        val (owner, member, other) = ClubPieceSamples.rows
        ClubRow(owner, onClick = {})
        ClubRow(member, onClick = {})
        ClubRow(other, onClick = {}) { MarkBadge("Pending") }
    }
}

@PreviewTest
@PreviewComponentVariants
@Composable
private fun ClubMosaics() {
    ComponentPreview { ClubPieceSamples.mosaics.forEach { ClubHeaderMosaic(it, height = 100.dp) } }
}
