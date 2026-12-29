package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.segment.PlaceSign
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellFabInset
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShowsFooter
import io.github.solcott.activitytracker.app.ui.adaptive.PlacePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth

/**
 * A place page's layout (ui/card-pages): its [map] filling the page under a [MapSheetLayout] sheet headed by its [sign] as a board, or,
 * from [besideFrom] on, a [PlacePaneWidth] pane headed by the sign beside the map, with [docked] under the map there. [lines] are the
 * page's own lines on the sign; [list] is the page's parts, told whether it is in the sheet (where a page may lead it with what the pane
 * docks under the map). [map] is given what the resting sheet covers (none beside the pane). Each moves between the layouts as one
 * composition ([rememberMovable]), so crossing the breakpoint keeps where the map was panned and zoomed and what the list remembers.
 */
@Composable
fun PlacePageLayout(
    sign: PlaceSign?,
    map: @Composable (Modifier, coveredBottom: Dp) -> Unit,
    list: @Composable (Modifier, inSheet: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    besideFrom: WindowWidth = WindowWidth.Expanded,
    sheetState: MapSheetState = rememberMapSheetState(),
    docked: (@Composable () -> Unit)? = null,
    onSubtitleClick: (() -> Unit)? = null,
    lines: @Composable ColumnScope.() -> Unit = {},
) {
    // A full-window map: no site footer under it (ui/web-shell).
    CompositionLocalProvider(LocalShowsFooter provides false) {
        val movableMap = rememberMovable(map)
        val movableList = rememberMovable(list)
        WithWindowWidth(modifier) { width ->
            if (width >= besideFrom) {
                Row(Modifier.fillMaxSize()) {
                    Column(Modifier.width(PlacePaneWidth).fillMaxHeight()) {
                        sign?.let { PlaceSignView(it, onSubtitleClick = onSubtitleClick, lines = lines) }
                        movableList(Modifier.fillMaxWidth().weight(1f), false)
                    }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        movableMap(Modifier.fillMaxWidth().weight(1f), 0.dp)
                        docked?.invoke()
                    }
                }
            } else {
                MapSheetLayout(
                    map = { covered -> movableMap(Modifier.fillMaxSize(), covered) },
                    sheet = { movableList(Modifier.fillMaxSize(), true) },
                    state = sheetState,
                    // The page's padding leaves Add its room; the sheet runs on through it to the shell's bar.
                    under = LocalShellFabInset.current,
                    head =
                        sign?.let {
                            {
                                PlaceSignView(
                                    it,
                                    Modifier.padding(
                                        start = PLACE_SIGN_BOARD_INSET,
                                        end = PLACE_SIGN_BOARD_INSET,
                                        top = PLACE_SIGN_BOARD_TOP,
                                    ),
                                    onSubtitleClick = onSubtitleClick,
                                    board = true,
                                    lines = lines,
                                )
                            }
                        },
                )
            }
        }
    }
}

/**
 * A place page's list of cards under its sign, spaced 12dp: its first card 16dp under the sign, after the list's refresh status row (empty
 * while nothing refreshes) and the spacing below it.
 */
val PlaceListPadding: PaddingValues = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 12.dp)

/** [PlaceListPadding], and [inSheet] the room at the list's end that lets its last row scroll clear of the shell's floating Add. */
@Composable
fun placeListPadding(inSheet: Boolean): PaddingValues {
    val room = placeListRoom(inSheet)
    return remember(room) { PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 12.dp + room) }
}

/** The shell's floating Add's room at the end of a list [inSheet], which runs under it; none beside the map. */
@Composable @ReadOnlyComposable fun placeListRoom(inSheet: Boolean): Dp = if (inSheet) LocalShellFabInset.current else 0.dp

/** Over the group right under a place's sign, where a later group keeps `PageRhythm.SectionGap`. */
val PlaceFirstTop: Dp = 12.dp
