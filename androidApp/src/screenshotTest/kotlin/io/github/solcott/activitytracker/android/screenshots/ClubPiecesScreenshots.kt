package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.club.ClubPieceSamples
import io.github.solcott.activitytracker.app.club.ClubRowKind
import io.github.solcott.activitytracker.app.ui.ClubHeaderMosaic
import io.github.solcott.activitytracker.app.ui.ClubRow

// The club pieces the club screens share (clubs/club-page): the row in each of its lists (a member's club, a request, a ranked result), and
// the header mosaic.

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

@PreviewTest
@PreviewComponentVariants
@Composable
private fun ClubMosaics() {
    ComponentPreview { ClubPieceSamples.mosaics.forEach { ClubHeaderMosaic(it, height = 100.dp) } }
}
