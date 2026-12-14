package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.browse.BrowseSelection
import io.github.solcott.activitytracker.app.browse.MapBrowseState
import io.github.solcott.activitytracker.app.text.AppText

/**
 * A map browse screen's [MapBrowseLayout] with the parts segment and site browse share (segments/segment-browse, sites/site-browse):
 * [browse]'s search header labelled [searchLabel], the screen's [heading], the pinned [selection] card, whose clear clears [browse]'s
 * selection and whose open sends [onOpenSelection], the map with [hover]'s highlight, and the screen's [rows].
 */
@Composable
fun MapBrowseFrame(
    browse: MapBrowseState,
    hover: MapBrowseHover,
    searchLabel: AppText,
    selection: BrowseSelection?,
    onOpenSelection: () -> Unit,
    heading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    rows: @Composable (Modifier) -> Unit,
) {
    MapBrowseLayout(
        header = { MapBrowseHeader(browse, searchLabel) },
        heading = heading,
        selection = {
            BrowseSelectionCard(
                selection,
                // An amenity's card unpins it; a place's clears the selection.
                onClear = {
                    browse.eventSink(if (selection?.amenity != null) browse.selectAmenityEvent(null) else browse.clearSelectionEvent)
                },
                onOpen = onOpenSelection,
            )
        },
        map = { MapBrowseMap(browse, hover, it) },
        rows = rows,
        modifier = modifier,
    )
}
