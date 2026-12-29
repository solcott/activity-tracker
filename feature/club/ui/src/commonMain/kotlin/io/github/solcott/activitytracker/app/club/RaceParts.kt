package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.boards.RankBoardTexts
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.RankRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppRowGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RaceFinish

// A race's parts of its event page (clubs/race-events, design 1A): the band under the title, Course and Results.

/**
 * The band under a race's title: its state in the strong line ("Live · 3 h 12 min left") and what follows muted under it, on a tonal strip
 * that takes the secondary container while the race is live and stays neutral otherwise. Its words change at the window's boundaries; it
 * doesn't animate. Read aloud politely when it changes.
 */
@Composable
internal fun RaceBandUi(band: RaceBand, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (ground, ink) =
        when {
            band.live -> colors.secondaryContainer to colors.onSecondaryContainer
            else -> colors.surfaceContainerHigh to colors.onSurface
        }
    Row(
        modifier
            .fillMaxWidth()
            .background(ground, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .testTag(RaceBandTag),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (band.live) PlatformIcon(AppIcon.Live, null, size = 14.dp, tint = ink)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                band.title.string(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (band.cancelled) colors.onSurfaceVariant else ink,
            )
            band.line?.let { Text(it.string(), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
        }
    }
}

/** The test tag of a [RaceBandUi]. */
const val RaceBandTag = "race-band"

/** A race's Course, first after the title block so the course shows in the first view (before pace groups and the description). */
internal fun LazyListScope.raceCourse(state: ClubEventState) {
    if (state.race != null && state.course.isNotEmpty()) item(key = "course") { RaceCourse(state) }
}

/** A race's Results, unless it was cancelled, after the event's description. */
internal fun LazyListScope.raceResults(state: ClubEventState) {
    if (state.race != null && state.showsResults) item(key = "results") { RaceResults(state) }
}

/** The Course: each segment in race order, numbered, with its length, opening its segment. */
@Composable
internal fun RaceCourse(state: ClubEventState, modifier: Modifier = Modifier) {
    val units = LocalUnitSystem.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AppRowGroup(state.course, modifier, title = RaceTexts.course.string()) { index, segment ->
        AppItemRow(
            title = { Text(segment.name, style = MaterialTheme.typography.bodyLarge) },
            onClick = { state.eventSink(ClubEventEvent.OpenSegment(segment.uri.value)) },
            placement = HighlightPlacement.Row,
            leading = {
                Text(
                    RaceTexts.position(index).string(),
                    Modifier.widthIn(min = 20.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = muted,
                )
            },
            trailing = { Text(RaceTexts.length(segment, units).string(), style = MaterialTheme.typography.bodyMedium, color = muted) },
        )
    }
}

/**
 * The Results: while the race is upcoming, that results open when it starts; then the first three as the board's rows, the viewer's own
 * place under them when it's lower, and All results opening the board.
 */
@Composable
internal fun RaceResults(state: ClubEventState, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    AppGroup(modifier, title = RaceTexts.results.string()) {
        state.resultsNote?.let {
            Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = muted)
            return@AppGroup
        }
        state.resultsError?.let { ErrorRetryRow(it, { state.eventSink(ClubEventEvent.Retry) }) }
        state.resultsEmpty?.let {
            Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = muted)
        }
        state.sharedResultsDay?.let {
            Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = muted)
        }
        AppStripRows(state.topResults) { _, entry ->
            RankRow(
                RankBoardTexts.rank(entry.rank).string(),
                accented = RankBoardTexts.isPodium(entry.rank),
                entry.athlete,
                detail = state.resultDay(entry)?.string(),
                value = RaceTexts.time(entry.finish).string(),
                onClick = { state.eventSink(ClubEventEvent.OpenResult(entry.finish.activity.value)) },
                own = state.isOwnResult(entry),
                placement = HighlightPlacement.Row,
            )
        }
        state.ownResult?.let { own ->
            val finish = own.finish ?: return@let
            AppStripDivider()
            OwnFinishRow(state.viewerDid, own.rank ?: 0, finish, state.ownResultDay?.string(), gap = null) {
                state.eventSink(ClubEventEvent.OpenResult(finish.activity.value))
            }
        }
        // Its label starts where the page's text does.
        AppTextButton({ state.eventSink(ClubEventEvent.OpenRaceBoard) }, Modifier.flushStart()) {
            Text(RaceTexts.allResults.string())
        }
    }
}

/**
 * The viewer's own finish as a board row, when the rows loaded don't hold it: their [rank], "You", the [day] (none while the board says it
 * once) and the time, with the [gap] to first under it.
 */
@Composable
internal fun OwnFinishRow(viewerDid: String, rank: Int, finish: RaceFinish, day: String?, gap: String?, onClick: () -> Unit) {
    RankRow(
        RankBoardTexts.rank(rank).string(),
        accented = RankBoardTexts.isPodium(rank),
        ProfileViewBasic(Did(viewerDid), handle = Handle.INVALID, displayName = RaceTexts.you.string()),
        detail = day,
        value = RaceTexts.time(finish).string(),
        onClick = onClick,
        own = true,
        note = gap,
        placement = HighlightPlacement.Row,
    )
}
