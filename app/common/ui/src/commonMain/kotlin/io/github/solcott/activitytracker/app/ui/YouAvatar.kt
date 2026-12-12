package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon

/**
 * You in the shell's navigation (ui/app-shell): the athlete's profile photo from [url], cropped round, or the person icon when they have
 * none, while it loads and when it fails. [selected] with the photo showing, it sits inside a 2dp [ring] (white on dusk, violet on a light
 * ground). Decorative: the destination names it "You".
 */
@Composable
fun YouAvatar(url: String?, selected: Boolean, ring: Color, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    var failed by remember(url) { mutableStateOf(false) }
    var loaded by remember(url) { mutableStateOf(false) }
    val shown = url != null && loaded && !failed
    Box(
        modifier.size(size).then(if (selected && shown) Modifier.border(RING, ring, CircleShape).padding(RING + RING_GAP) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null && !failed) {
            AsyncImage(
                url,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(CircleShape).testTag(YOU_PHOTO_TAG),
                contentScale = ContentScale.Crop,
                onSuccess = { loaded = true },
                onError = { failed = true },
            )
        }
        if (!shown) {
            PlatformIcon(AppIcon.You, null, Modifier.testTag(YOU_ICON_TAG), filled = selected, size = size)
        }
    }
}

/** The photo's test tag, and the person icon's in its place. */
const val YOU_PHOTO_TAG = "youPhoto"
const val YOU_ICON_TAG = "youIcon"

private val RING = 2.dp
private val RING_GAP = 1.dp
