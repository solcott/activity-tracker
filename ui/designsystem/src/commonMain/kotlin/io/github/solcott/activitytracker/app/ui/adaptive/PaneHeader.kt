package io.github.solcott.activitytracker.app.ui.adaptive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_back
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * How a screen's [AppTopBar] heads a pane drawn beside another under one heading over both (Settings on a wide window, ui/settings-layout).
 */
enum class PaneHeader {
    /** A screen's own bar: everywhere but a split. */
    None,

    /**
     * The page pane's small header: 48dp on the pane's background with no container, the back arrow unless it's the pane's first page
     * ([LocalIsPaneRoot]), the title in `titleMedium`, the actions trailing, and a hairline once the pane's content has scrolled under it.
     */
    Compact,

    /** The list pane: no bar, since the heading over both panes names it. Its title and back go to that heading ([LocalSplitHeading]). */
    Hidden,
}

/** How this screen's [AppTopBar] heads its pane ([PaneHeader]); [PaneHeader.None] outside a split. */
val LocalPaneHeader = compositionLocalOf { PaneHeader.None }

/**
 * Whether desktop's shell draws a page's large title inline under its toolbar. False for the heading over a split, so the toolbar holds the
 * title from the start rather than a large title spanning both panes (ui/settings-layout).
 */
val LocalShowLargeTitle = compositionLocalOf { true }

/** What the list pane's hidden bar ([PaneHeader.Hidden]) hands the heading over the split: its title and its back. */
@Stable
class SplitHeading {
    /** The list's title, or null until its bar has composed. */
    var title: String? by mutableStateOf(null)
        internal set

    /** What the list's back does, or null at a tab's root. */
    var back: (() -> Unit)? by mutableStateOf(null)
        internal set
}

/** The heading over a split, which a [PaneHeader.Hidden] bar hands its title and back to; null outside one. */
val LocalSplitHeading = staticCompositionLocalOf<SplitHeading?> { null }

/** The page pane's small header ([PaneHeader.Compact]). */
@Composable
internal fun PaneTopBar(
    title: String,
    back: (() -> Unit)?,
    subtitle: String?,
    scrollBehavior: TopAppBarScrollBehavior?,
    titleMenu: ImmutableList<AppMenuItem>?,
    titleShown: Boolean,
    titleIcon: (@Composable () -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = scrollBehavior?.state
    // The hairline shows once the pane's content has scrolled under the header.
    val scrolledUnder by remember(state) { computedStateOf { (state?.overlappedFraction ?: 0f) > 0.01f } }
    val line by animateFloatAsState(if (scrolledUnder) 1f else 0f)
    Column(
        (if (titleShown) modifier else modifier.semantics { paneTitle = title })
            .testTag(TestTags.PANE_HEADER)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // Over the page's readable column, the title on its cards' edge as a ReadableScrollColumn places them.
            val side = maxOf(0.dp, (maxWidth - ReadableMaxWidth) / 2) + 4.dp
            Row(
                Modifier.fillMaxWidth().heightIn(min = PaneHeaderHeight).padding(horizontal = side),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (back != null) {
                    AppIconButton(AppIcon.Back, stringResource(Res.string.action_back), back, Modifier.testTag(TestTags.BACK))
                } else {
                    // With the row's 4dp inset and 4dp spacing, puts the title on the cards' edge, where a back arrow's glyph sits.
                    Spacer(Modifier.width(8.dp))
                }
                Row(
                    Modifier.weight(1f).semantics { heading() },
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedVisibility(titleShown, enter = fadeIn(), exit = fadeOut()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            titleIcon?.invoke()
                            Column {
                                TopBarTitle(title, MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), titleMenu)
                                subtitle?.let {
                                    Text(
                                        it,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, content = actions)
            }
        }
        Box(
            Modifier.fillMaxWidth().height(1.dp).graphicsLayer { alpha = line }.background(MaterialTheme.colorScheme.outlineVariant),
        )
    }
}

/** The page pane's header row, its hairline under it. */
private val PaneHeaderHeight = 48.dp

/**
 * Where a pane beside another reports how far its content can scroll (ui/web-shell): a split's heading scrolls away with either pane, and
 * the footer under them waits for both to end. A scroll container ([ReadableList], [ScrollbarBox]) reports its state while it shows
 * ([ReportPaneScroll]); for a pane with none, its ends are learned from the scrolls it leaves over, through [connection].
 */
@Stable
class PaneEdge {
    /** The pane's scroll container, as it reported itself; null for one that hasn't. */
    var scrollable: ScrollableState? by mutableStateOf(null)

    private var leftTop by mutableStateOf(false)
    private var reachedEnd by mutableStateOf(false)

    /** Whether the pane's content is at its top. */
    val atTop: Boolean
        get() = scrollable?.let { !it.canScrollBackward } ?: !leftTop

    /** Whether the pane's content is at its end, or fits. */
    val atEnd: Boolean
        get() = scrollable?.let { !it.canScrollForward } ?: reachedEnd

    /**
     * Learns the ends from the scrolls the pane passes on: one left over going down means its end (a pane that fits leaves its first
     * whole), one it takes going up means it has left its end again; the same for the top.
     */
    val connection: NestedScrollConnection =
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y < 0f) leftTop = true
                if (consumed.y > 0f) reachedEnd = false
                if (available.y < 0f) reachedEnd = true
                if (available.y > 0f) leftTop = false
                return Offset.Zero
            }
        }
}

/** The pane this content is drawn in beside another ([PaneEdge]); null outside a split. */
val LocalPaneEdge = staticCompositionLocalOf<PaneEdge?> { null }

/** Reports [state] as the pane's scroll container ([PaneEdge]) while this composition shows it. Nothing outside a split. */
// Restarting it would only re-run the effect, which follows its keys anyway.
@Composable
@NonRestartableComposable
fun ReportPaneScroll(state: ScrollableState) {
    val edge = LocalPaneEdge.current ?: return
    DisposableEffect(edge, state) {
        edge.scrollable = state
        onDispose { if (edge.scrollable === state) edge.scrollable = null }
    }
}
