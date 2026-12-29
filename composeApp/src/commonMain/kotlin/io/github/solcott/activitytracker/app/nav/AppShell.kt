package io.github.solcott.activitytracker.app.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.BuildInfo
import io.github.solcott.activitytracker.app.NetworkConfigs
import io.github.solcott.activitytracker.app.explore.ExploreScreen
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.settings.AccountScreen
import io.github.solcott.activitytracker.app.settings.SettingsScreen
import io.github.solcott.activitytracker.app.shell.ShellAddChoices
import io.github.solcott.activitytracker.app.shell.ShellAddKind
import io.github.solcott.activitytracker.app.ui.InboxMark
import io.github.solcott.activitytracker.app.ui.YouAvatar
import io.github.solcott.activitytracker.app.ui.adaptive.DesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.LocalDesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellFabInset
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAddFabSlot
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAddRailFab
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAddScrim
import io.github.solcott.activitytracker.app.ui.adaptive.WebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.WebDocumentTitle
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.rememberShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.revealHeadingOnScrollUp
import io.github.solcott.activitytracker.app.ui.adaptive.shellColors
import io.github.solcott.activitytracker.app.ui.shellAddItems
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalDarkTheme
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.data.clubs.SidebarClub
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The signed-in app's navigation chrome around [content] (the navigable screens): on phones and narrow windows an attached dusk bar
 * (Material 3 Expressive's short navigation bar) with the violet Add floating above it, which hides while a page scrolls down; on tablets
 * and mid-width windows the attached dusk rail (Expressive's collapsed wide rail) with Add at its top; on desktop at every width the inset
 * dusk panel ([DesktopPanel], icons only under 840dp) beside a unified toolbar ([DesktopToolbar]) that holds the pages' bars
 * ([LocalDesktopChrome]) and Add; and on the web, a website's header at every width ([WebHeader]), whose violet sky each page's heading
 * continues ([LocalWebChrome]). Full-screen flows ([TopLevelDestination.showsNavigation]) hide it, and the on-screen keyboard hides the
 * phone's bar and Add.
 *
 * On desktop the shell keeps the window's menu bar commands ([DesktopWindow.commands]) and each tab's Forward ([ForwardHistory]), lists the
 * athlete's [clubs] in the panel, and hands a query typed in the toolbar to Find athletes ([onSearch]) before opening it.
 *
 * Add's choices ([ShellAddChoices]: Record where the device records ([canRecord]), Manual activity, Import a file) open on the current
 * tab's stack. While the shell offers Add it provides [LocalShellAdd], so the feed drops its own.
 *
 * You is the athlete's photo ([YouAvatar]), or the person icon with none, marked while their Inbox holds something.
 *
 * Choosing a tab swaps in its back stack (saving the current one), so each tab keeps its place. Choosing the current tab again goes back to
 * its root.
 */
@Composable
fun AppShell(
    backStack: SaveableBackStack,
    navigator: Navigator,
    viewerDid: String,
    modifier: Modifier = Modifier,
    /** The athlete's profile photo, which You shows (ui/app-shell); null with none or until it's read. */
    avatarUrl: String? = null,
    /** What the athlete's Inbox holds, which You is marked with (ui/app-shell). */
    inbox: InboxCounts = InboxCounts(),
    /** The signed-in athlete's handle, which the web footer's About shows (ui/web-shell); null leaves it out. */
    handle: String? = null,
    /** Whether the device can record (a phone with GPS), which puts Record first among Add's choices. */
    canRecord: Boolean = false,
    /** Whether the on-screen keyboard is open, which hides the phone's bar and Add. */
    imeVisible: Boolean = WindowInsets.ime.getBottom(LocalDensity.current) > 0,
    /** The athlete's clubs, which desktop's panel lists under Your clubs. */
    clubs: ImmutableList<SidebarClub> = persistentListOf(),
    /**
     * Hands a query typed in desktop's toolbar to Find athletes, which the shell opens on the tab shown
     * ([io.github.solcott.activitytracker.app.search.SearchHandoff]).
     */
    onSearch: (String) -> Unit = {},
    content: @Composable (Modifier) -> Unit,
) {
    val platform = LocalUiPlatform.current
    val root = backStack.rootRecord?.screen
    val current = root?.let { TopLevelDestination.of(it, viewerDid) }
    val showNavigation = showsNavigation(backStack)
    // The map fills Explore to the bar and its sheet comes down over it, so a phone has no floating Add there (ui/app-shell).
    val mapFills = backStack.topRecord?.screen == ExploreScreen
    val select: (TopLevelDestination) -> Unit = { destination -> selectTab(backStack, navigator, viewerDid, destination, toRoot = true) }

    // Moves (rather than recreates) the screens when a resize swaps the layout.
    val screens = remember(content) { movableContentOf(content) }
    val footerSelect by rememberUpdatedState(select)
    val footerNavigator by rememberUpdatedState(navigator)
    val footerHandle by rememberUpdatedState(handle)
    val chrome = remember {
        WebChrome(
            footer = {
                WebFooter(
                    WebFooterLinks(
                        footerSelect,
                        openSettings = {
                            footerSelect(TopLevelDestination.You)
                            footerNavigator.goTo(SettingsScreen)
                        },
                        // The export is on Account, under Settings.
                        openExport = {
                            footerSelect(TopLevelDestination.You)
                            footerNavigator.goTo(SettingsScreen)
                            footerNavigator.goTo(AccountScreen)
                        },
                        handle = footerHandle,
                    ),
                    privacyUrl = webPrivacyUrl(),
                    sourceUrl = webSourceUrl(),
                )
            },
        )
    }
    val shellAdd = rememberShellAdd()
    val pageFrame = remember(chrome, shellAdd) { WebPageFrame(chrome, shellAdd) }
    val addLabel = ShellAddChoices.label().string()
    val addItems = shellAddItems(canRecord) { navigator.goTo(addScreen(it)) }
    val hideAdd = with(LocalDensity.current) { remember { AddScrollHider(ADD_HIDE_AFTER.toPx()) } }
    // A new page shows Add again, whatever the last one was scrolled to.
    SideEffect(backStack.topRecord?.key) { hideAdd.reset() }
    val window = LocalDesktopWindow.current ?: remember { DesktopWindow() }
    val desktopChrome = remember { DesktopChrome() }
    val desktopFrame = remember(desktopChrome, shellAdd, window) { DesktopPageFrame(desktopChrome, shellAdd, window) }
    val commands =
        if (platform == UiPlatform.Desktop) {
            desktopCommands(backStack, navigator, viewerDid, current, showNavigation, window, desktopChrome, select)
        } else {
            null
        }
    val search: (String) -> Unit = { query ->
        onSearch(query)
        showFindAthletes(backStack, navigator)
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val style = NavigationStyle.of(platform, maxWidth, showNavigation)
        val compact = maxWidth < WindowWidth.MEDIUM_MIN
        when (style) {
            null -> screens(Modifier.fillMaxSize())
            NavigationStyle.Bar -> {
                // The keyboard takes the bar's place, so a page's field sits just above it.
                val showBar = !imeVisible
                val addRoom = showBar && !mapFills
                val showAdd = addRoom && hideAdd.shows(shellAdd)
                // Add folds its choices away when it leaves.
                SideEffect(showAdd) { if (!showAdd) shellAdd.expanded = false }
                var barHeight by remember { mutableStateOf(0.dp) }
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize()) {
                        // The bar pads itself clear of the gesture area, so screens above it mustn't: they lose the bar's height from
                        // every bottom inset. Pages leave Add's room under their content ([LocalShellFabInset]).
                        val density = LocalDensity.current
                        CompositionLocalProvider(
                            LocalShellAdd provides shellAdd,
                            LocalShellFabInset provides if (addRoom) SHELL_FAB_INSET else 0.dp,
                        ) {
                            screens(
                                Modifier.weight(1f)
                                    .revealHeadingOnScrollUp(chrome)
                                    .consumeWindowInsets(PaddingValues(bottom = if (showBar) barHeight else 0.dp))
                                    .nestedScroll(hideAdd),
                            )
                        }
                        if (showBar) {
                            ShellBar(
                                current,
                                select,
                                avatarUrl,
                                inbox,
                                Modifier.onSizeChanged { barHeight = with(density) { it.height.toDp() } },
                            )
                        }
                    }
                    ShellAddScrim(shellAdd)
                    ShellAddFabSlot(
                        showAdd,
                        addLabel,
                        addItems,
                        Modifier.align(Alignment.BottomEnd)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            .padding(end = ADD_MARGIN, bottom = barHeight + ADD_MARGIN),
                        add = shellAdd,
                    )
                }
            }
            NavigationStyle.Rail ->
                Row(Modifier.fillMaxSize()) {
                    ShellRail(current, select, avatarUrl, inbox) { ShellAddRailFab(addLabel, addItems, add = shellAdd) }
                    Box(Modifier.weight(1f)) {
                        CompositionLocalProvider(LocalShellAdd provides shellAdd) {
                            screens(Modifier.fillMaxSize().consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)))
                        }
                        ShellAddScrim(shellAdd)
                    }
                }
            NavigationStyle.Website ->
                Box(Modifier.fillMaxSize()) {
                    // Not in the header, which a full-screen flow hides: the tab is named after the flow too.
                    WebDocumentTitle(chrome)
                    CompositionLocalProvider(LocalPageFrame provides pageFrame) { screens(Modifier.fillMaxSize()) }
                    // Over the page, so its shadow falls on the content passing under it. It goes and comes back with the page it frames,
                    // out by the time a full-screen flow's page has faded in.
                    AnimatedVisibility(
                        visible = showNavigation,
                        enter = NavigationEnter,
                        exit = NavigationExit,
                    ) {
                        WebHeader(WebHeaderMode.SignedIn(current, select, navigator, shellAdd, inbox), chrome, compact = compact)
                    }
                }
            NavigationStyle.Panel -> {
                val form = PanelForm.of(maxWidth, window.sidebarHidden)
                desktopFrame.form = form
                // A group, so the panel and toolbar come before the page for screen readers ([readBeforeThePage]).
                Box(Modifier.fillMaxSize().semantics { isTraversalGroup = true }) {
                    // Composed before the page, so Tab reaches them first.
                    DesktopShellPanel(
                        showNavigation,
                        form,
                        current,
                        select,
                        navigator,
                        avatarUrl,
                        inbox,
                        clubs,
                        window,
                        desktopChrome,
                        checkNotNull(commands),
                        shellAdd,
                        addLabel,
                        addItems,
                        search,
                    )
                    CompositionLocalProvider(LocalPageFrame provides desktopFrame) { screens(Modifier.fillMaxSize()) }
                }
            }
        }
    }
}

/** How the shell navigates on a platform and at a width. */
internal enum class NavigationStyle {
    Bar,
    Rail,
    /** Desktop's inset dusk panel and unified toolbar, at every width (ui/app-shell, ui/window-layout). */
    Panel,
    /** The web's website shell: a pinned header over pages whose headings sit in its violet sky (ui/web-shell). */
    Website;

    companion object {
        /**
         * The style on [platform] at [width], or null where a full-screen flow hides the navigation ([showsNavigation] false). The web and
         * desktop keep their style there, and their navigation leaves by itself.
         */
        fun of(platform: UiPlatform, width: Dp, showsNavigation: Boolean): NavigationStyle? =
            when {
                // Its pages choose their own frame ([PageFrame]), so a full-screen flow opens over the page it came from.
                platform == UiPlatform.Web -> Website
                platform == UiPlatform.Desktop -> Panel
                !showsNavigation -> null
                width < WindowWidth.MEDIUM_MIN -> Bar
                else -> Rail
            }
    }
}

/** The phone's attached dusk bar (ui/app-shell): Expressive's short navigation bar, its dusk running under the gesture area. */
@Composable
private fun ShellBar(
    current: TopLevelDestination?,
    select: (TopLevelDestination) -> Unit,
    avatarUrl: String?,
    inbox: InboxCounts,
    modifier: Modifier = Modifier,
) {
    val colors = shellColors()
    val itemColors =
        ShortNavigationBarItemDefaults.colors(
            selectedIconColor = colors.onDusk,
            selectedTextColorTopIconPosition = colors.onDusk,
            selectedIndicatorColor = colors.selected,
            unselectedIconColor = colors.onDuskMuted,
            unselectedTextColor = colors.onDuskMuted,
        )
    ShortNavigationBar(
        modifier.testTag(SHELL_BAR_TAG),
        containerColor = attachedDusk(),
        contentColor = colors.onDusk,
        windowInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
    ) {
        TopLevelDestination.entries.forEach { destination ->
            ShortNavigationBarItem(
                selected = destination == current,
                onClick = { select(destination) },
                icon = { DestinationIcon(destination, current, avatarUrl, inbox) },
                label = { DestinationLabel(destination, inbox) },
                colors = itemColors,
                modifier = Modifier.handCursor(),
            )
        }
    }
}

/**
 * The tablet's attached dusk rail (ui/app-shell): Expressive's wide rail, collapsed to 96dp, full height, with [add] at its top and the
 * destinations labelled under it, inside the display cutout and the system bars.
 */
@Composable
private fun ShellRail(
    current: TopLevelDestination?,
    select: (TopLevelDestination) -> Unit,
    avatarUrl: String?,
    inbox: InboxCounts,
    modifier: Modifier = Modifier,
    add: @Composable () -> Unit,
) {
    val colors = shellColors()
    val itemColors =
        WideNavigationRailItemDefaults.colors(
            selectedIconColor = colors.onDusk,
            selectedTextColorTopIconPosition = colors.onDusk,
            selectedIndicatorColor = colors.selected,
            unselectedIconColor = colors.onDuskMuted,
            unselectedTextColor = colors.onDuskMuted,
        )
    WideNavigationRail(
        modifier.fillMaxHeight().testTag(SHELL_RAIL_TAG),
        shape = RectangleShape,
        colors = WideNavigationRailDefaults.colors(containerColor = attachedDusk(), contentColor = colors.onDusk),
        // The header is placed at the rail's start: a box the rail's width centres Add in it.
        header = { Box(Modifier.width(RAIL_WIDTH).padding(bottom = RAIL_HEADER_GAP), contentAlignment = Alignment.Center) { add() } },
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical),
    ) {
        TopLevelDestination.entries.forEach { destination ->
            WideNavigationRailItem(
                selected = destination == current,
                onClick = { select(destination) },
                icon = { DestinationIcon(destination, current, avatarUrl, inbox) },
                label = { DestinationLabel(destination, inbox) },
                railExpanded = false,
                colors = itemColors,
                modifier = Modifier.handCursor(),
            )
        }
    }
}

/** Attached navigation's ground: dusk, or the deeper attached dusk in dark mode. */
@Composable
@ReadOnlyComposable
private fun attachedDusk(): Color = shellColors().let { if (LocalDarkTheme.current) it.duskAttached else it.dusk }

/**
 * Hides Add while a page scrolls down by more than [threshold] pixels, and shows it on any scroll up and once a scroll meets the content's
 * end (ui/app-shell). It reads the drag before the page takes it, since a collapsing title takes a scroll's first part before the list
 * moves, and it consumes nothing.
 */
private class AddScrollHider(private val threshold: Float) : NestedScrollConnection {
    var hidden by mutableStateOf(false)
    private var down = 0f

    /** Whether the last scroll down met the content's end, where Add stays shown until the page scrolls back up. */
    private var atEnd = false

    /** Whether [add] floats: nothing covers it and the page hasn't been scrolled down past it. */
    fun shows(add: ShellAdd): Boolean = !add.covered && !hidden

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        when {
            available.y < 0f && !atEnd -> {
                down -= available.y
                if (down > threshold) hidden = true
            }
            available.y > 0f -> {
                down = 0f
                atEnd = false
                hidden = false
            }
        }
        return Offset.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        // Nothing more to scroll downward: the end.
        if (available.y < 0f) {
            down = 0f
            atEnd = true
            hidden = false
        }
        return Offset.Zero
    }

    /** A new page starts with Add shown. */
    fun reset() {
        down = 0f
        atEnd = false
        hidden = false
    }
}

/** The screen an Add choice opens. */
private fun addScreen(kind: ShellAddKind): Screen =
    when (kind) {
        ShellAddKind.Record -> RecordScreen
        ShellAddKind.Manual -> ManualActivityScreen
        ShellAddKind.Import -> ImportActivityScreen()
    }

/**
 * [destination]'s icon in the rail or bar, filled while it is the [current] one; You is the athlete's photo, in a white ring while
 * selected, marked while their [inbox] holds something.
 */
@Composable
private fun DestinationIcon(destination: TopLevelDestination, current: TopLevelDestination?, avatarUrl: String?, inbox: InboxCounts) {
    val selected = destination == current
    if (destination == TopLevelDestination.You) {
        val white = shellColors().onDusk
        YouAvatar(avatarUrl, selected, ring = white, mark = InboxMark(white, attachedDusk()).takeIf { inbox.total > 0 })
    } else {
        PlatformIcon(destination.icon, null, filled = selected)
    }
}

/** [destination]'s name in the rail or bar; You's is read with what the [inbox] holds. */
@Composable
private fun DestinationLabel(destination: TopLevelDestination, inbox: InboxCounts) {
    val name = destination.title.string()
    val spoken = destination.spoken(inbox).string()
    Text(name, if (spoken == name) Modifier else Modifier.clearAndSetSemantics { contentDescription = spoken })
}

/** The room pages leave under their content on phones for Add: its 56dp and its 16dp margins (ui/app-shell). */
private val SHELL_FAB_INSET = 88.dp
private val ADD_MARGIN = 16.dp

/** How far a page scrolls down before Add slides away. */
private val ADD_HIDE_AFTER = 8.dp
private val RAIL_HEADER_GAP = 16.dp

/** Expressive's collapsed rail. */
private val RAIL_WIDTH = 96.dp

/** The phone bar's and the tablet rail's test tags. */
internal const val SHELL_BAR_TAG = "shellBar"
internal const val SHELL_RAIL_TAG = "shellRail"

/** The app's repository, which the web footer links in debug builds. */
private const val SOURCE_URL = "https://github.com/solcott/activity-tracker"

/**
 * The AppView's privacy page for the web footer's About (ui/privacy-page): in release builds while its text is approved, always in debug.
 */
internal fun webPrivacyUrl(): String? = "${NetworkConfigs.APPVIEW_URL}/privacy".takeIf { BuildInfo.linksPrivacyPage }

/** The repository, for the web footer's About in debug builds only. */
internal fun webSourceUrl(): String? = SOURCE_URL.takeIf { BuildInfo.isDebug }

/**
 * How long Circuit's page changes take to fade the new page in, and wait first when it opens over another: navigation laid over the pages
 * keeps to both, out by the time a full-screen flow's page has faded in.
 */
private const val PAGE_FADE_MS = 83
private const val PAGE_FADE_DELAY_MS = 50

/** How the web's header and desktop's panel and toolbar come back with the page they frame. */
internal val NavigationEnter = fadeIn(tween(PAGE_FADE_MS, easing = LinearEasing))

/** How they leave with it, under a full-screen flow. */
internal val NavigationExit = fadeOut(tween(PAGE_FADE_MS, delayMillis = PAGE_FADE_DELAY_MS, easing = LinearEasing))

/** Whether the page on top shows the shell's navigation: not in a full-screen flow. */
private fun showsNavigation(backStack: SaveableBackStack): Boolean =
    backStack.topRecord?.screen?.let(TopLevelDestination::showsNavigation) ?: false
