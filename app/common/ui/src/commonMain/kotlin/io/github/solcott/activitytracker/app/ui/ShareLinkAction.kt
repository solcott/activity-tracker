package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import io.github.solcott.activitytracker.app.ShareTexts
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

/**
 * Share in a page's top bar, before its menu (ui/share-link): [link] is the page's shared link from its state, and with none (a build with
 * no https link host) nothing shows. On Android it opens the share sheet; on desktop and web it is Copy link and says "Link copied" at the
 * foot of the window for a moment. With [more] (the owner's Post to Bluesky, feed/bluesky-cross-post) it opens a menu instead: the share
 * row first, then [more].
 */
@Composable
fun ShareLinkAction(
    link: String?,
    modifier: Modifier = Modifier,
    more: ImmutableList<AppMenuItem> = persistentListOf(),
    /** Behind the button, for one over a photo. */
    container: Color = Color.Unspecified,
) {
    if (link == null) return
    val sharer = rememberLinkSharer()
    // Counts copies, so a second copy while the note shows keeps it up for its full time.
    var copies by remember { mutableIntStateOf(0) }
    val label = ShareTexts.label(sharer.copies).string()
    val share = {
        sharer.share(link)
        if (sharer.copies) copies++
    }
    if (more.isEmpty()) {
        AppIconButton(AppIcon.Share, contentDescription = label, onClick = share, modifier = modifier, container = container)
    } else {
        var open by remember { mutableStateOf(false) }
        Box(modifier) {
            AppIconButton(AppIcon.Share, ShareTexts.menuLabel.string(), { open = true }, container = container)
            val items = remember(more, label) { (listOf(AppMenuItem(label) { share() }) + more).toImmutableList() }
            AppMenu(expanded = open, onDismiss = { open = false }, items = items)
        }
    }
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
    val lift = with(LocalDensity.current) { NOTE_LIFT.roundToPx() }
    Popup(popupPositionProvider = remember(lift) { WindowFoot(lift) }) {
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

/** Centred near the window's foot, wherever the button that opened it is (a Popup's alignment is the button's). */
private class WindowFoot(private val lift: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset =
        IntOffset(
            (windowSize.width - popupContentSize.width) / 2,
            windowSize.height - popupContentSize.height - lift,
        )
}

private val COPIED_SHOWN = 2.seconds
private val NOTE_LIFT = 48.dp
