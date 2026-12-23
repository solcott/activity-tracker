package io.github.solcott.activitytracker.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.toSize
import io.github.solcott.activitytracker.app.MapFrame
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme
import org.maplibre.compose.camera.CameraAnimation
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.interaction.GestureOptions
import org.maplibre.compose.map.MapState
import org.maplibre.compose.style.BaseStyle

/** The map tiles for the app's theme ([LocalDarkTheme]), so a forced dark theme or preview gets dark tiles, whatever the system says. */
@Composable
internal fun rememberAppMapStyle(): BaseStyle {
    val dark = LocalDarkTheme.current
    return remember(dark) { BaseStyle.Uri(if (dark) MapStyles.DARK else MapStyles.LIGHT) }
}

/** A map's size in dp, null until [mapSize] measures it: what its camera is framed for. */
@Stable
internal class MapSize {
    var value: DpSize? by mutableStateOf(null)
        internal set
}

@Composable internal fun rememberMapSize(): MapSize = remember { MapSize() }

/** Keeps [size] at this map's measured size in dp. */
@Composable
internal fun Modifier.mapSize(size: MapSize): Modifier {
    val density = LocalDensity.current
    return onSizeChanged { size.value = with(density) { it.toSize().toDpSize() } }
}

/**
 * Sets [mapState]'s camera to [frame] for the measured [size], again whenever [key1] or [key2] changes and, with [followSize], whenever the
 * size does (without it, only once it is first measured, so a resize keeps the viewer's pan). The camera is set as soon as the map is
 * measured: MapLibre applies it when its surface attaches, so the map never waits for a viewport to land on what it frames.
 */
@Composable
@NonRestartableComposable
internal fun FrameCamera(
    mapState: MapState,
    size: DpSize?,
    key1: Any?,
    key2: Any? = null,
    followSize: Boolean = true,
    frame: (DpSize) -> MapFrame?,
) {
    val currentFrame by rememberUpdatedState(frame)
    val sizeKey: Any? = if (followSize) size else size != null
    DisposableEffect(mapState, key1, key2, sizeKey) {
        size?.let(currentFrame)?.let { mapState.jumpTo(it.toCameraUpdate()) }
        onDispose {}
    }
}

/**
 * Sets the camera to [update] at once, or does nothing on a closed map. MapLibre closes a map it can't draw (a device with no GPU it can
 * use) while its screen still shows, and every camera call on a closed map throws, so the app's maps move only through this and [flyTo].
 */
internal fun MapState.jumpTo(update: CameraUpdate) {
    if (!isClosed) moveCamera(update)
}

/** Flies the camera to [update], or does nothing on a closed map, as [jumpTo]. */
internal suspend fun MapState.flyTo(update: CameraUpdate) {
    if (!isClosed) animateCamera(update, CameraAnimation.Fly.Standard)
}

/** Pan and zoom only: every map in the app stays north-up and flat. */
internal val NorthUpGestures: GestureOptions = GestureOptions {
    rotate { enabled = false }
    pitch { enabled = false }
}
