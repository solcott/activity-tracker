package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.EmptyListText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.PlaceRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.lazyCardRow
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.signInAgainItem
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.segment_unstar
import io.github.solcott.activitytracker.composeApp.resources.starred_segments_empty
import io.github.solcott.activitytracker.composeApp.resources.starred_segments_title
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.currentName
import org.jetbrains.compose.resources.stringResource

/** The athlete's starred segments, newest star first: each opens its segment, and its star unstars it. */
@CircuitInject(StarredSegmentsScreen::class, SessionScope::class)
@Composable
fun StarredSegmentsUi(state: StarredSegmentsState, modifier: Modifier = Modifier) {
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
        // One card of place rows, newest star first (DESIGN.md "Place row").
        itemsIndexed(segments.items, key = { _, starred -> starred.uri.value }) { index, starred ->
            Box(Modifier.lazyCardRow(first = index == 0, last = index == segments.items.lastIndex)) {
                StarredRow(
                    starred,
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
 * A star as a place row: the segment's swatch, current name and what it is ("Ride", "Ride · Archived"), its length trailing, then the
 * filled star that unstars it. A gone segment says so, with no mark and no length, and doesn't open.
 */
@Composable
private fun StarredRow(starred: StarredSegment, canOpen: Boolean, removing: Boolean, onOpen: () -> Unit, onUnstar: () -> Unit) {
    val segment = starred.segment
    val units = LocalUnitSystem.current
    PlaceRow(
        segment?.let { AppText.written(it.currentName) } ?: AppText.named("starred_segment_unavailable"),
        segment?.let(StarredSegmentsTexts::line),
        Modifier.highlight(placement = HighlightPlacement.Fill)
            .clickable(role = Role.Button, enabled = canOpen, onClick = onOpen)
            .highlightInset(clickable = canOpen, placement = HighlightPlacement.Fill),
        mark = segment?.let { BrowseMark.Line(StarredSegmentsTexts.rating(it)) },
        value = segment?.let { StarredSegmentsTexts.lengthParts(it, units) },
    ) {
        AppIconButton(
            AppIcon.Star,
            stringResource(Res.string.segment_unstar),
            onClick = onUnstar,
            enabled = !removing,
            filled = true,
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}
