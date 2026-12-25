package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * What floats over a map (DESIGN.md "Live capture"): a round surface in the sheet's colour with a small shadow, so it reads over any tiles.
 * [AppMapButton] and [AppStatusPill] are drawn on it; with [onClick] the whole surface is one button, and [border] rings it.
 */
@Composable
fun AppMapSurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    border: BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    val colour = MaterialTheme.colorScheme.surface
    if (onClick == null) {
        Surface(modifier, shape = CircleShape, color = colour, shadowElevation = MAP_SHADOW, border = border, content = content)
    } else {
        Surface(onClick, modifier, shape = CircleShape, color = colour, shadowElevation = MAP_SHADOW, border = border, content = content)
    }
}

/**
 * An icon button over a map (zoom, recenter, expand, Record's back and camera): [icon] on an [AppMapSurface], named [contentDescription].
 * Its disc is the icon button's size unless [modifier] sizes it (Record's 48dp actions).
 */
@Composable
fun AppMapButton(icon: AppIcon, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    AppMapSurface(modifier) {
        Box(contentAlignment = Alignment.Center) {
            // The surface gives its content the ink, which the button dims while disabled.
            AppIconButton(icon, contentDescription = contentDescription, onClick = onClick, enabled = enabled)
        }
    }
}

/** The small shadow of what floats over a map. */
internal val MAP_SHADOW = 2.dp
