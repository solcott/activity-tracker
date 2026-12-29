package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme

/**
 * A filled surface one tonal step from the page, never outlined, for the few things that keep one (ui/card-pages "What keeps a surface"): a
 * tile in a row that scrolls sideways, an item quoted or embedded in another, and a notice. Everything else is an [AppGroup]. With
 * [onClick] the whole tile is one button. Pad the content inside it, and never put a tile in a tile.
 */
@Composable
fun AppTile(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, onClickLabel: String? = null, content: @Composable () -> Unit) {
    val clip = remember { FocusRingClip(TileCorner) }
    val placed = modifier.fillMaxWidth().onPlaced { clip.coordinates = it }
    val tile =
        if (onClick == null) {
            placed
        } else {
            placed
                .clip(TileShape)
                .clickable(
                    interactionSource = null,
                    indication = FocusRing.indication(TileShape),
                    onClickLabel = onClickLabel,
                    role = Role.Button,
                    onClick = onClick,
                )
                .handCursor()
        }
    Surface(tile, shape = TileShape, color = AppTileDefaults.color) {
        CompositionLocalProvider(LocalFocusRingClip provides clip, content = content)
    }
}

/** An [AppTile]'s look, for a drawing that takes it without being one (DESIGN.md Colors). */
object AppTileDefaults {
    /** One step up from the page: Surface Container on light, Surface Container High on dark. */
    val color: Color
        @Composable
        @ReadOnlyComposable
        get() = if (LocalDarkTheme.current) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer
}

private val TileCorner = 12.dp
private val TileShape = RoundedCornerShape(TileCorner)
