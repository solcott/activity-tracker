package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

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
    Surface(tile, shape = TileShape, color = AppCardColors.tile) {
        CompositionLocalProvider(LocalFocusRingClip provides clip, LocalOnPage provides false, content = content)
    }
}

private val TileCorner = 12.dp
private val TileShape = RoundedCornerShape(TileCorner)
