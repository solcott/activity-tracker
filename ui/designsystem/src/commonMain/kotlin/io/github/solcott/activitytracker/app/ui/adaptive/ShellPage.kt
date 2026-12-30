package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.TopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * A page's bar as a shell that draws it takes it over: the web's pinned bar ([WebChrome]) and desktop's toolbar ([DesktopChrome]) show its
 * [title] once its heading has scrolled away, and desktop's toolbar also holds its [actions] and runs its [back].
 */
@Stable
class ShellPage internal constructor() {
    var title: String by mutableStateOf("")
        internal set

    var titleMenu: ImmutableList<AppMenuItem>? by mutableStateOf(null)
        internal set

    /** How far the page's heading has scrolled away: its `collapsedFraction` is 1 once the heading is under the shell's bar. */
    var barState: TopAppBarState? by mutableStateOf(null)
        internal set

    /**
     * For a page whose own headline names it (a place page's sign, the activity's headline: [AppTopBar]'s `titleShown`), whether that
     * headline has gone, so the shell shows the title; null for a page whose heading carries the title, where [barState] decides.
     */
    var headlineGone: Boolean? by mutableStateOf(null)
        internal set

    /** Where the page's coloured header is, whose colours desktop's toolbar takes while it is under it. */
    var header: PageHeader by mutableStateOf(PageHeader.None)
        internal set

    /** The header's own colour ([HeaderColors]), or null for the app's violet. */
    var ground: Color? by mutableStateOf(null)
        internal set

    /** What the page's back does (a page may ask before leaving), or null at a tab's root or a pane's first page. */
    var back: (() -> Unit)? by mutableStateOf(null)
        internal set

    /** The page's actions, which desktop's toolbar shows after the title. */
    var actions: (@Composable RowScope.() -> Unit)? by mutableStateOf(null)
        internal set

    /** Whether a shell's bar shows the title now: the headline gone, or the heading most of the way scrolled under the bar. */
    val titleInBar: Boolean
        get() = headlineGone ?: barState.let { it != null && it.collapsedFraction > TITLE_FROM }

    /** How far the title has faded in, from 0 as it starts to show to 1. */
    val titleAlpha: Float
        get() = if (headlineGone != null) 1f else (((barState?.collapsedFraction ?: 0f) - TITLE_FROM) / (1f - TITLE_FROM)).coerceIn(0f, 1f)

    companion object {
        /** How far the heading has scrolled away before the bar starts to show the title. */
        internal const val TITLE_FROM = 0.7f
    }
}

/** Something a shell provides that a page's [AppTopBar] hands its [ShellPage] to while it shows. */
@Stable
interface ShellPageHolder {
    var page: ShellPage?
}

/** Registers [page] with [holder] while this composition shows it, and lets it go after. */
@Composable
internal fun RegisterShellPage(holder: ShellPageHolder, page: ShellPage) {
    DisposableEffect(holder, page) {
        holder.page = page
        onDispose { if (holder.page === page) holder.page = null }
    }
}

/**
 * A page's heading that scrolls away with the page, unsquashed: with a [barState] its height shrinks by what the page has scrolled and its
 * content moves up by the same, so the shell's bar takes over the title.
 */
@Composable
internal fun ScrollAwayHeading(barState: TopAppBarState?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(
        content = content,
        // Keyboard focus reaching its back button or actions brings the heading back, rather than focusing what has scrolled away.
        modifier.clipToBounds().onFocusChanged { if (it.hasFocus) barState?.heightOffset = 0f },
    ) { measurables, constraints ->
        val placeable = measurables.single().measure(constraints.copy(minHeight = 0, maxHeight = Int.MAX_VALUE))
        val full = placeable.height
        barState?.let { if (it.heightOffsetLimit != -full.toFloat()) it.heightOffsetLimit = -full.toFloat() }
        val offset = (barState?.heightOffset ?: 0f).roundToInt()
        layout(placeable.width, (full + offset).coerceAtLeast(0)) { placeable.place(0, offset) }
    }
}

/**
 * Brings the shown page's heading all the way back on a wheel or trackpad scroll up that nothing under the pointer took (ui/web-shell,
 * ui/app-shell). A list at its top drops a wheel scroll up rather than passing it on, so the heading, which comes back only with what the
 * list leaves over, stayed part hidden whenever the list reached its top with none to spare, or the bar settled it shut there.
 */
fun Modifier.revealHeadingOnScrollUp(holder: ShellPageHolder): Modifier =
    pointerInput(holder) {
        coroutineScope {
            var opening: Job? = null
            awaitPointerEventScope {
                while (true) {
                    // After the page's own scrollables, which have taken any scroll they could use.
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val bar = holder.page?.barState?.takeIf { event.opensHeading(it) } ?: continue
                    event.changes.forEach { it.consume() }
                    if (opening?.isActive != true) {
                        opening = launch { animate(bar.heightOffset, 0f) { value, _ -> bar.heightOffset = value } }
                    }
                }
            }
        }
    }

/** A scroll up that nothing took, while [bar]'s heading is part or all hidden. */
private fun PointerEvent.opensHeading(bar: TopAppBarState): Boolean =
    type == PointerEventType.Scroll &&
        changes.none { it.isConsumed } &&
        changes.sumOf { it.scrollDelta.y.toDouble() } < 0 &&
        bar.heightOffset < 0f
