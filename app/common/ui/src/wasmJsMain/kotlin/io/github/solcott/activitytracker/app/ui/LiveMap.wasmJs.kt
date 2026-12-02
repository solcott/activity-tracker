package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import io.github.solcott.activitytracker.app.RouteMap
import io.github.solcott.activitytracker.location.GeoPoint
import kotlinx.collections.immutable.ImmutableList

/** The web doesn't record, and has no MapLibre: the sketch. */
@Composable
actual fun LiveMap(
    route: RouteMap?,
    position: GeoPoint?,
    pins: ImmutableList<GeoPoint>,
    following: Boolean,
    onPan: () -> Unit,
    modifier: Modifier,
    coveredBottom: Dp,
) = LiveMapSketch(route, position, pins, modifier, coveredBottom)
