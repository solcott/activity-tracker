package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import io.github.solcott.activitytracker.app.ShareTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * Share in a page's top bar, before its menu (ui/share-link): [link] is the page's shared link from its state, and with none (a build with
 * no https link host) nothing shows. On Android it opens the share sheet; on desktop and web it is Copy link and says "Link copied" at the
 * foot of the window for a moment.
 */
@Composable
fun ShareLinkAction(link: String?) {
    if (link == null) return
    val sharer = rememberLinkSharer()
    // Counts copies, so a second copy while the note shows keeps it up for its full time.
    var copies by remember { mutableIntStateOf(0) }
    AppIconButton(
        AppIcon.Share,
        contentDescription = ShareTexts.label(sharer.copies).string(),
        onClick = {
            sharer.share(link)
            if (sharer.copies) copies++
        },
    )
    if (copies > 0) {
        LaunchedEffect(copies) {
            delay(COPIED_SHOWN)
            copies = 0
        }
        LinkCopiedNote()
    }
}

/** "Link copied", over the foot of the window like a snackbar, read out once. */
@Composable
private fun LinkCopiedNote() {
    Popup(alignment = Alignment.BottomCenter, offset = IntOffset(0, -NOTE_LIFT)) {
        Text(
            ShareTexts.copied.string(),
            color = MaterialTheme.colorScheme.inverseOnSurface,
            style = MaterialTheme.typography.bodyMedium,
            modifier =
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    .background(MaterialTheme.colorScheme.inverseSurface, MaterialTheme.shapes.small)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

private val COPIED_SHOWN = 2.seconds
private const val NOTE_LIFT = 96
