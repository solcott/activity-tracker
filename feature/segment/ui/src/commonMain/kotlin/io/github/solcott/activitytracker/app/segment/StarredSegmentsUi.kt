package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroupRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.signInAgainItem
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.segment_unstar
import io.github.solcott.activitytracker.composeApp.resources.starred_segment_unavailable
import io.github.solcott.activitytracker.composeApp.resources.starred_segments_empty
import io.github.solcott.activitytracker.composeApp.resources.starred_segments_title
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/** The athlete's starred segments, newest star first: each opens its segment, and its star unstars it. */
@CircuitInject(StarredSegmentsScreen::class, SessionScope::class)
@Composable
fun StarredSegmentsUi(state: StarredSegmentsState, modifier: Modifier = Modifier) {
    StarredSegmentsList(state, remember { SegmentTileShapes() }, modifier)
}

/** The page, its rows' lines kept in [shapes]. */
@Composable
internal fun StarredSegmentsList(state: StarredSegmentsState, shapes: SegmentTileShapes, modifier: Modifier = Modifier) {
    ListScreen(
        title = stringResource(Res.string.starred_segments_title),
        onBack = { state.eventSink(StarredSegmentsEvent.Back) },
        modifier = modifier,
        canLoadMore = state.segments.canLoadMore,
        onLoadMore = { state.eventSink(StarredSegmentsEvent.LoadMore) },
        edgeToEdge = true,
    ) {
        signInAgainItem(state.actionError, state.needsSignIn) { state.eventSink(StarredSegmentsEvent.SignInAgain) }
        val segments = state.segments
        pagedRefreshStatus(segments, UiError.Kind.LoadStarredSegments) { state.eventSink(StarredSegmentsEvent.Retry) }
        // One group of rows, newest star first (DESIGN.md "Place row", the starred row).
        itemsIndexed(segments.items, key = { _, starred -> starred.uri.value }, contentType = { _, _ -> "segment" }) { index, starred ->
            AppGroupRow(first = index == 0) {
                StarredRow(
                    starred,
                    shapes,
                    canOpen = state.canOpen(starred),
                    removing = state.isRemoving(starred),
                    onOpen = { state.eventSink(StarredSegmentsEvent.Open(starred.uri)) },
                    onUnstar = { state.eventSink(StarredSegmentsEvent.Unstar(starred.uri)) },
                )
            }
        }
        if (state.showsEmpty) {
            pagedFooter(segments, UiError.Kind.LoadStarredSegments, { state.eventSink(StarredSegmentsEvent.Retry) }) {
                EmptyListText(stringResource(Res.string.starred_segments_empty))
            }
        }
    }
}

/**
 * A star: its segment's row ([StarredSegmentRow]) with the filled star that unstars it. A gone segment says so, with no tile, length or
 * time, and doesn't open.
 */
@Composable
private fun StarredRow(
    starred: StarredSegment,
    shapes: SegmentTileShapes,
    canOpen: Boolean,
    removing: Boolean,
    onOpen: () -> Unit,
    onUnstar: () -> Unit,
) {
    val star: @Composable () -> Unit = {
        AppIconButton(
            AppIcon.Star,
            stringResource(Res.string.segment_unstar),
            onClick = onUnstar,
            enabled = !removing,
            filled = true,
            // Unset while it is being removed, so it dims as a disabled button does.
            tint = if (removing) Color.Unspecified else MaterialTheme.colorScheme.primary,
        )
    }
    val segment = starred.segment
    if (segment == null) {
        AppItemRow(
            title = {
                Text(
                    stringResource(Res.string.starred_segment_unavailable),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailing = { star() },
        )
    } else {
        StarredSegmentRow(segment, shapes, onOpen, enabled = canOpen, star)
    }
}
