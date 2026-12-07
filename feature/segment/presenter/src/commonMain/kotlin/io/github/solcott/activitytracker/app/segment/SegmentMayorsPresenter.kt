package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.rememberRankBoard
import io.github.solcott.activitytracker.app.rememberShownName
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.MayorEntry
import io.github.solcott.activitytracker.lexicon.app.currentName

@CircuitInject(SegmentMayorsScreen::class, SessionScope::class)
@Composable
fun SegmentMayorsPresenter(screen: SegmentMayorsScreen, navigator: Navigator, segments: SegmentRepository): SegmentMayorsState {
    val uri = AtUri(screen.uri)
    val filters = rememberBoardFilters(BoardKind.Mayors, screen.board)
    // Each board is its own list, and the viewer's own entry, each page's meta, changes with it (rememberRankBoard).
    val board =
        rememberRankBoard(uri, filters.key, viewerOf = { it.viewer }, athleteOf = { entry: MayorEntry -> entry.athlete }) { cursor ->
            segments.mayorsPage(uri, filters.period, filters.scope, filters.requested, cursor, filters.brackets)
        }
    val entries = board.entries
    val types = rememberBoardTypes(entries.meta, filters.requested)

    return SegmentMayorsState(
        name = rememberShownName(screen.name, uri) { segments.segment(uri).currentName },
        filters = filters.fields(types),
        entries = entries,
        viewerEntry = board.viewerEntry,
    ) { event ->
        when (event) {
            SegmentMayorsEvent.Back -> navigator.pop()
            SegmentMayorsEvent.LoadMore -> board.loadMore()
            SegmentMayorsEvent.Retry -> board.retry()
            is SegmentMayorsEvent.OpenAthlete -> navigator.goTo(ProfileScreen(event.did.value))
        }
    }
}
