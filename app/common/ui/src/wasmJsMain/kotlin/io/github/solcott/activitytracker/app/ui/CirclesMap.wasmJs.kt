package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import io.github.solcott.activitytracker.app.MapBounds
import io.github.solcott.activitytracker.app.MapCircle
import kotlinx.collections.immutable.ImmutableList

/** The drawn stand-in: MapLibre has no wasmJs target yet (see [ActivityMap]). */
@Composable
actual fun CirclesMap(circles: ImmutableList<MapCircle>, bounds: MapBounds, description: String, modifier: Modifier, height: Dp) =
    CirclesPreview(circles, bounds, description, modifier, height)
