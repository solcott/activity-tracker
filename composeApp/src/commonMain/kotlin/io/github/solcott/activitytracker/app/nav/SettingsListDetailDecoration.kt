package io.github.solcott.activitytracker.app.nav

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.layout.PaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.ThreePaneScaffoldValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.slack.circuit.foundation.Circuit
import com.slack.circuit.foundation.CircuitCompositionLocals
import com.slack.circuit.foundation.CircuitContent
import com.slack.circuit.foundation.NavDecoration
import com.slack.circuit.foundation.ProvideRecordLifecycle
import com.slack.circuit.foundation.animation.AnimatedNavDecoration
import com.slack.circuit.foundation.animation.AnimatedNavDecorator
import com.slack.circuit.foundation.animation.AnimatedNavEvent
import com.slack.circuit.foundation.animation.AnimatedNavState
import com.slack.circuit.runtime.ExperimentalCircuitApi
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.navigation.NavArgument
import com.slack.circuit.runtime.navigation.NavStackList
import com.slack.circuit.runtime.navigation.navStackListOf
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuitx.gesturenavigation.GestureNavigationDecorationFactory
import io.github.solcott.activitytracker.app.host.settingsPagesOnTop
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsScreen
import io.github.solcott.activitytracker.app.settings.LocalSettingsPane
import io.github.solcott.activitytracker.app.settings.PrivacyZonesScreen
import io.github.solcott.activitytracker.app.settings.SettingsPage
import io.github.solcott.activitytracker.app.settings.SettingsPane
import io.github.solcott.activitytracker.app.settings.SettingsScreen
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.LocalDesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.LocalIsPaneRoot
import io.github.solcott.activitytracker.app.ui.adaptive.LocalPaneEdge
import io.github.solcott.activitytracker.app.ui.adaptive.LocalPaneHeader
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShowLargeTitle
import io.github.solcott.activitytracker.app.ui.adaptive.LocalSplitHeading
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.PaneEdge
import io.github.solcott.activitytracker.app.ui.adaptive.PaneHeader
import io.github.solcott.activitytracker.app.ui.adaptive.SplitHeading
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeFooter
import io.github.solcott.activitytracker.app.ui.adaptive.WebChromeMaxWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.adaptive.webChromeMargin
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.settings_title
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * The signed-in app's decoration: [SettingsListDetailDecoration] around the gesture navigation one (Android's predictive back). When the
 * viewer asks for less motion ([reducedMotion]) pages cross-fade instead of sliding, and no screen's own transform applies; the back
 * gesture still works.
 */
@OptIn(ExperimentalCircuitApi::class)
internal fun appNavDecoration(circuit: Circuit, reducedMotion: Boolean = false): NavDecoration =
    SettingsListDetailDecoration(
        if (reducedMotion) {
            AnimatedNavDecoration(emptyMap(), CrossFadeDecoratorFactory(GestureNavigationDecorationFactory()))
        } else {
            AnimatedNavDecoration(circuit.animatedScreenTransforms, GestureNavigationDecorationFactory())
        },
    )

/** [inner]'s decorators, with every page change a short cross-fade in place of its slide. */
private class CrossFadeDecoratorFactory(private val inner: AnimatedNavDecorator.Factory) : AnimatedNavDecorator.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : NavArgument> create(): AnimatedNavDecorator<T, *> =
        CrossFadeDecorator(inner.create<T>() as AnimatedNavDecorator<T, AnimatedNavState>)
}

private class CrossFadeDecorator<T : NavArgument>(private val inner: AnimatedNavDecorator<T, AnimatedNavState>) :
    AnimatedNavDecorator<T, AnimatedNavState> {
    override fun updateNavigator(navigator: Navigator) = inner.updateNavigator(navigator)

    override fun targetState(args: NavStackList<T>): AnimatedNavState = inner.targetState(args)

    @Composable override fun updateTransition(args: NavStackList<T>): Transition<AnimatedNavState> = inner.updateTransition(args)

    override fun AnimatedContentTransitionScope<AnimatedNavState>.transitionSpec(animatedNavEvent: AnimatedNavEvent): ContentTransform =
        fadeIn(tween(REDUCED_NAV_FADE_MS)) togetherWith fadeOut(tween(REDUCED_NAV_FADE_MS))

    @Composable
    override fun AnimatedContentScope.Decoration(targetState: AnimatedNavState, innerContent: @Composable (T) -> Unit) {
        with(inner) { Decoration(targetState, innerContent) }
    }
}

/** How long a page takes to cross-fade into the next under reduced motion. */
private const val REDUCED_NAV_FADE_MS = 150

/**
 * Lays Settings out beside the page it opened on a wide window (ui/settings-layout), and hands everything else to [delegate] (the gesture
 * navigation decoration) unchanged.
 *
 * **The back stack stays the only selection state.** When the stack ends in `[…, Settings, page, …subpage]` (only [SettingsPage]s above
 * Settings) and the content is at least [WindowWidth.Expanded] wide, [delegate] gets the stack trimmed to end at Settings, and Settings'
 * content is a [ListDetailPaneScaffold]: the list, and beside it the top record. With nothing above Settings the detail pane shows
 * [ActivityDefaultsScreen] as plain [CircuitContent], not a record, so what the stack holds never depends on the window's width. Narrow, or
 * with any other screen on top (a profile opened from the blocked list, Moderation), it passes through, so phones keep push, pop and the
 * edge swipe.
 *
 * Each record's content is a `movableContentOf` kept per record key, so crossing the breakpoint moves the list and the open page between
 * [delegate]'s slot and a pane instead of composing them again: the list keeps its scroll and nothing reloads.
 */
@Stable
internal class SettingsListDetailDecoration(private val delegate: NavDecoration) : NavDecoration {
    @Composable
    override fun <T : NavArgument> DecoratedContent(
        args: NavStackList<T>,
        navigator: Navigator,
        modifier: Modifier,
        content: @Composable (T) -> Unit,
    ) {
        val movable = remember { MovableRecords(content) }.also { it.content = content }
        BoxWithConstraints(modifier) {
            // The room a page has, inside the shell's frame for it.
            val frame = LocalPageFrame.current
            val room = WindowWidth.of(maxWidth - (frame?.besideWidth ?: 0.dp), maxHeight - (frame?.aboveHeight ?: 0.dp))
            val layout = SettingsLayout.of(args.toList(), wide = room == WindowWidth.Expanded)
            if (layout == null) {
                delegate.DecoratedContent(args, navigator, Modifier.fillMaxSize()) { FramedPage(it.screen) { movable.of(it)(it) } }
            } else {
                // The stack below Settings, then Settings itself: what the delegate animates and handles back for.
                val trimmed = checkNotNull(navStackListOf(args.toList().drop(layout.pages.size)))
                val top = layout.pages.firstOrNull()
                delegate.DecoratedContent(trimmed, navigator, Modifier.fillMaxSize()) { arg ->
                    if (arg.key != layout.settings.key) {
                        FramedPage(arg.screen) { movable.of(arg)(arg) }
                    } else {
                        FramedPage(arg.screen) {
                            ListAndDetail(
                                SettingsPane(twoPane = true, shownPage = layout.shownPage),
                                // The pane's first page has no back button: the list beside it is where to go instead.
                                detailIsPaneRoot = top == null || top == layout.pages.last(),
                                list = { movable.of(layout.settings)(layout.settings) },
                                detail = {
                                    if (top == null) CircuitContent(ActivityDefaultsScreen, navigator = navigator) else movable.of(top)(top)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** One movable content per record, so a record's composition follows it between the delegate's slot and a pane. */
@Stable
private class MovableRecords<T : NavArgument>(content: @Composable (T) -> Unit) {
    /** The latest content the navigable content passed, which every record's movable content draws. */
    var content by mutableStateOf(content)

    private val byKey = mutableMapOf<String, @Composable (T) -> Unit>()

    /** [arg]'s movable content, made once per record key in this holder, which the decoration remembers. */
    fun of(arg: T): @Composable (T) -> Unit = byKey.getOrPut(arg.key) { movableContentOf { record: T -> content(record) } }
}

/** Settings on a wide window: its record, and the settings pages above it, nearest first ([pages] empty while none is open). */
private class SettingsLayout<T : NavArgument>(val settings: T, val pages: List<T>) {
    /** The page the list marks: the first one opened, or the one shown until a row is chosen. */
    val shownPage: SettingsPage
        get() = pages.lastOrNull()?.screen as? SettingsPage ?: ActivityDefaultsScreen

    companion object {
        /** The layout for a stack listed top first, or null to pass it through. */
        fun <T : NavArgument> of(stack: List<T>, wide: Boolean): SettingsLayout<T>? =
            // The rule the presenter host asks too, so the two shells can't disagree about when Settings shows beside a page.
            settingsPagesOnTop(stack) { it.screen }?.takeIf { wide }?.let { pages -> SettingsLayout(stack[pages], stack.take(pages)) }
    }
}

/**
 * The list beside the detail, both live, under one heading (ui/settings-layout): the list's bar, which draws nothing in its pane
 * ([PaneHeader.Hidden]), hands its title and back to an [AppTopBar] over both, which each shell treats as any page's heading: the sky on
 * the web, one top bar on Android, the toolbar's title on desktop. The page heads its own pane with a small header ([PaneHeader.Compact]),
 * which drops its back button if [detailIsPaneRoot]. The list marks [pane]'s page.
 */
@Composable
private fun ListAndDetail(
    pane: SettingsPane,
    detailIsPaneRoot: Boolean,
    list: @Composable () -> Unit,
    detail: @Composable () -> Unit,
) {
    val heading = remember { SplitHeading() }
    val edges = remember { persistentListOf(PaneEdge(), PaneEdge()) }
    val behavior = rememberAppTopBarScrollBehavior()
    val bar: @Composable () -> Unit = {
        // On desktop the toolbar holds the title from the start: no large title over both panes.
        CompositionLocalProvider(LocalShowLargeTitle provides false) {
            AppTopBar(title = heading.title ?: stringResource(Res.string.settings_title), onBack = heading.back, scrollBehavior = behavior)
        }
    }
    val panes: @Composable (Modifier) -> Unit = { modifier ->
        CompositionLocalProvider(LocalSplitHeading provides heading) {
            Panes(pane, detailIsPaneRoot, edges, list, detail, modifier)
        }
    }
    if (LocalWebChrome.current != null) {
        SkyOverPanes(remember(behavior.state, edges) { SplitScroll(behavior.state, edges) }, bar, panes)
    } else {
        Column(Modifier.fillMaxSize()) {
            bar()
            // The heading above has the window's top inset, so the panes' headers don't pad for it again.
            panes(Modifier.weight(1f).fillMaxWidth().consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)))
        }
    }
}

/**
 * The web's split (ui/web-shell): the heading in the sky, the panes in the window's height under it, inside the header's width, then the
 * site footer across the window, scrolled by [split]. The panes grow as the sky scrolls away, so their content is never under the window's
 * foot. Nothing here scrolls to bring a focused field into view: that's its pane's own scroll.
 */
@Composable
private fun SkyOverPanes(split: SplitScroll, bar: @Composable () -> Unit, panes: @Composable (Modifier) -> Unit) {
    Layout(
        contents =
            listOf(
                { Box(Modifier.scrollable(split.scrollable, Orientation.Vertical)) { bar() } },
                {
                    // A pane that can't scroll the way it's asked leaves the wheel or drag to its parent, so the panes' area scrolls the
                    // sky and the footer itself, after the connection, which only hears what the panes scroll.
                    BoxWithConstraints(
                        Modifier.scrollable(split.scrollable, Orientation.Vertical).nestedScroll(split.connection),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        val compact = maxWidth < WindowWidth.MEDIUM_MIN
                        // Less the panes' own 16dp content margin, so the cards sit on the wordmark's edge as on every web page.
                        val side = (webChromeMargin(compact) - PANE_CONTENT_MARGIN).coerceAtLeast(0.dp)
                        panes(Modifier.widthIn(max = WebChromeMaxWidth).fillMaxSize().padding(horizontal = side))
                    }
                },
                {
                    Box(
                        Modifier.scrollable(split.scrollable, Orientation.Vertical).onSizeChanged {
                            split.footerHeight = it.height.toFloat()
                        },
                    ) {
                        WebChromeFooter()
                    }
                },
            ),
        modifier = Modifier.fillMaxSize().clipToBounds(),
    ) { (sky, panesArea, footer), constraints ->
        val width = constraints.maxWidth
        val window = constraints.maxHeight
        val loose = Constraints(minWidth = width, maxWidth = width)
        val skyPlaced = sky.single().measure(loose)
        val footerPlaced = footer.single().measure(loose)
        val panesPlaced = panesArea.single().measure(Constraints.fixed(width, (window - skyPlaced.height).coerceAtLeast(0)))
        val offset = split.offset.roundToInt()
        layout(width, window) {
            skyPlaced.place(0, -offset)
            panesPlaced.place(0, skyPlaced.height - offset)
            footerPlaced.place(0, window - offset)
        }
    }
}

/** The list and the page side by side, each reporting its scroll ends through its [PaneEdge] in [edges]. */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun Panes(
    pane: SettingsPane,
    detailIsPaneRoot: Boolean,
    edges: ImmutableList<PaneEdge>,
    list: @Composable () -> Unit,
    detail: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListDetailPaneScaffold(
        directive = TwoPanes,
        value = BothPanes,
        modifier = modifier,
        listPane = {
            AnimatedPane(Modifier.preferredWidth(LIST_PANE_WIDTH).nestedScroll(edges[0].connection)) {
                OnScreen {
                    CompositionLocalProvider(
                        LocalSettingsPane provides pane,
                        LocalPaneHeader provides PaneHeader.Hidden,
                        LocalPaneEdge provides edges[0],
                        LocalWebChrome provides null,
                        LocalDesktopChrome provides null,
                        content = list,
                    )
                }
            }
        },
        detailPane = {
            AnimatedPane(Modifier.nestedScroll(edges[1].connection)) {
                OnScreen {
                    // Under the heading over both panes, the page heads only its own pane (ui/web-shell, ui/settings-layout).
                    CompositionLocalProvider(
                        LocalIsPaneRoot provides detailIsPaneRoot,
                        LocalPaneHeader provides PaneHeader.Compact,
                        LocalPaneEdge provides edges[1],
                        LocalWebChrome provides null,
                        LocalDesktopChrome provides null,
                        content = detail,
                    )
                }
            }
        },
    )
}

/**
 * Marks a record active for as long as its pane is composed. Circuit pauses the presenter of any record that isn't the stack's top, which
 * would freeze the list's summaries beside the open page; a pane that's composed is on screen and should run.
 */
@Composable
@NonRestartableComposable
private fun OnScreen(content: @Composable () -> Unit) {
    ProvideRecordLifecycle(isActive = true, content = content)
}

/**
 * Two panes side by side, with Material's spacing. Built by hand, as this layout is only used once the content is wide enough: no vertical
 * split, and no moving focus to the page that opened (it would land on the page's first field).
 */
private val TwoPanes =
    PaneScaffoldDirective(
        maxHorizontalPartitions = 2,
        horizontalPartitionSpacerSize = 24.dp,
        maxVerticalPartitions = 1,
        verticalPartitionSpacerSize = 0.dp,
        defaultPanePreferredWidth = 360.dp,
        defaultPanePreferredHeight = 420.dp,
        excludedBounds = emptyList(),
        shouldAutoFocusCurrentDestination = false,
    )

/** Both the list and the detail shown; no extra pane. */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
private val BothPanes =
    ThreePaneScaffoldValue(
        primary = PaneAdaptedValue.Expanded, // ListDetailPaneScaffoldRole.Detail
        secondary = PaneAdaptedValue.Expanded, // ListDetailPaneScaffoldRole.List
        tertiary = PaneAdaptedValue.Hidden,
    )

private val LIST_PANE_WIDTH = 360.dp

/** The side margin a pane's scrolling column or list keeps inside its pane (`ReadableList`, `ReadableScrollColumn`). */
private val PANE_CONTENT_MARGIN = 16.dp

/**
 * Settings laid out by [SettingsListDetailDecoration] as on a wide window, for previews and screenshots: [list] beside [page]. With
 * [pageOpen] false, [page] stands in for the page shown until a row is chosen, which the decoration draws as plain content rather than a
 * record. [shownPage] is the page [page] draws, whose row the list marks. Fill a wide enough space (840dp or more), or it lays out as a
 * phone: [list] alone.
 */
@Composable
fun SettingsListDetailPreview(
    list: @Composable () -> Unit,
    page: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    pageOpen: Boolean = true,
    shownPage: SettingsPage = PrivacyZonesScreen,
) {
    val args = checkNotNull(navStackListOf(listOfNotNull(PreviewArg(shownPage).takeIf { pageOpen }, PreviewArg(SettingsScreen))))
    // One page content, drawn by whichever of the two the layout uses: the record's slot, or the stand-in for the page shown first.
    val pageContent = remember { movableContentOf(page) }
    val circuit = remember { Circuit.Builder().setOnUnavailableContent { _, _ -> pageContent() }.build() }
    val decoration = remember { SettingsListDetailDecoration(TopOnlyDecoration) }
    CircuitCompositionLocals(circuit) {
        decoration.DecoratedContent(args, Navigator.NoOp, modifier) { arg -> if (arg.screen == SettingsScreen) list() else pageContent() }
    }
}

private data class PreviewArg(override val screen: Screen) : NavArgument {
    override val key: String = screen.toString()
}

/** Draws only the top of the stack, with no transitions: all a still preview needs from the gesture decoration. */
private object TopOnlyDecoration : NavDecoration {
    @Composable
    override fun <T : NavArgument> DecoratedContent(
        args: NavStackList<T>,
        navigator: Navigator,
        modifier: Modifier,
        content: @Composable (T) -> Unit,
    ) {
        Box(modifier) { content(args.top) }
    }
}
