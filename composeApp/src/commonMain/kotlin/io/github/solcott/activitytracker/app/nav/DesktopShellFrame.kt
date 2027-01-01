package io.github.solcott.activitytracker.app.nav

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.settings.AccountScreen
import io.github.solcott.activitytracker.app.settings.HelpScreen
import io.github.solcott.activitytracker.app.settings.SettingsScreen
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.DesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.LocalDesktopChrome
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.ShellAdd
import io.github.solcott.activitytracker.app.ui.adaptive.revealHeadingOnScrollUp
import io.github.solcott.activitytracker.data.clubs.SidebarClub
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import kotlinx.collections.immutable.ImmutableList

/**
 * The desktop shell's commands, kept on [window] for its menu bar while this shell shows, and the Forward history they go by (watched from
 * the stack).
 */
@Suppress("LongParameterList") // The shell's state the commands act on.
@Composable
internal fun desktopCommands(
    backStack: SaveableBackStack,
    navigator: Navigator,
    viewerDid: String,
    current: TopLevelDestination?,
    showNavigation: Boolean,
    window: DesktopWindow,
    chrome: DesktopChrome,
    select: (TopLevelDestination) -> Unit,
): DesktopCommands {
    val history = remember { ForwardHistory() }
    LaunchedEffect(backStack, history) {
        snapshotFlow { backStack.rootRecord?.screen?.let { TopLevelDestination.of(it, viewerDid) } to backStack.map { it.screen } }
            .collect { (tab, stack) -> if (tab != null) history.observe(tab, stack.asReversed()) }
    }
    val forward = current?.let(history::next)
    val commands =
        DesktopCommands.of(showNavigation, canGoBack = backStack.size > 1, canGoForward = forward != null) { command ->
            command.destination?.let(select)
            when (command) {
                DesktopCommand.NewActivity -> navigator.goTo(ManualActivityScreen)
                DesktopCommand.ImportFile -> navigator.goTo(ImportActivityScreen())
                DesktopCommand.Settings -> {
                    select(TopLevelDestination.You)
                    navigator.goTo(SettingsScreen)
                }
                // The export is on Account, under Settings.
                DesktopCommand.ExportData -> {
                    select(TopLevelDestination.You)
                    navigator.goTo(SettingsScreen)
                    navigator.goTo(AccountScreen)
                }
                DesktopCommand.Help -> {
                    select(TopLevelDestination.You)
                    navigator.goTo(SettingsScreen)
                    navigator.goTo(HelpScreen)
                }
                // The page's own back, which may ask first; the stack's pop for a page with no bar.
                DesktopCommand.Back -> chrome.page?.back?.invoke() ?: navigator.pop()
                DesktopCommand.Forward -> forward?.let(navigator::goTo)
                DesktopCommand.ToggleSidebar -> window.sidebarHidden = !window.sidebarHidden
                DesktopCommand.FocusSearch -> window.searchFocus.requestFocus()
                DesktopCommand.Feed,
                DesktopCommand.Explore,
                DesktopCommand.Clubs,
                DesktopCommand.You -> Unit
            }
        }
    SideEffect { window.commands = commands }
    DisposableEffect(window) { onDispose { window.commands = null } }
    return commands
}

/**
 * Desktop's frame round one page (ui/app-shell): room for the panel ([form]) and the unified toolbar laid over it, which holds the page's
 * bar ([chrome]). A full-screen flow gets the window and keeps its own bar, on macOS under the transparent title bar's row, so that bar
 * isn't under the traffic lights.
 */
@Stable
internal class DesktopPageFrame(private val chrome: DesktopChrome, private val shellAdd: ShellAdd, private val window: DesktopWindow) :
    PageFrame {
    var form: PanelForm by mutableStateOf(PanelForm.Hidden)

    override val besideWidth: Dp
        get() = panelRoom(form)

    override val aboveHeight: Dp
        get() = TOOLBAR_ROOM

    @Composable
    override fun Framed(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalDesktopChrome provides chrome, LocalShellAdd provides shellAdd) {
            Box(Modifier.fillMaxSize().padding(start = besideWidth, top = aboveHeight).revealHeadingOnScrollUp(chrome)) { content() }
        }
    }

    @Composable
    override fun Flow(content: @Composable () -> Unit) {
        // Its own ground, as the page it opens over is still under it.
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            if (window.fullWindowContent) Spacer(Modifier.fillMaxWidth().height(MAC_TITLE_BAR_HEIGHT).then(window.titleBarArea))
            Box(Modifier.weight(1f)) { content() }
        }
    }
}

/**
 * Puts the panel or the toolbar before the page under it for screen readers, in the group the shell makes of them. Each on its own rather
 * than both as one: macOS finds what is at a point by the first in this order that holds it, and one node over the window would hold the
 * page's points too.
 */
private fun Modifier.readBeforeThePage(): Modifier = semantics {
    isTraversalGroup = true
    traversalIndex = -1f
}

/**
 * Desktop's shell: the dusk panel and the unified toolbar beside it (ui/app-shell, ui/desktop-window), over the screens, which leave them
 * room ([DesktopPageFrame]). Drawn over them so they go and come back with the page they frame ([visible]), not before it.
 */
@Suppress("LongParameterList") // The shell's state, each passed in.
@Composable
internal fun BoxScope.DesktopShellPanel(
    visible: Boolean,
    form: PanelForm,
    current: TopLevelDestination?,
    select: (TopLevelDestination) -> Unit,
    navigator: Navigator,
    avatarUrl: String?,
    inbox: InboxCounts,
    clubs: ImmutableList<SidebarClub>,
    window: DesktopWindow,
    desktopChrome: DesktopChrome,
    commands: DesktopCommands,
    shellAdd: ShellAdd,
    addLabel: String,
    addItems: ImmutableList<AppMenuItem>,
    search: (String) -> Unit,
) {
    val openClub: (String) -> Unit = { club ->
        select(TopLevelDestination.Clubs)
        navigator.goTo(ClubScreen(club))
    }
    ShellPart(visible) {
        DesktopPanel(
            form,
            current,
            select,
            avatarUrl,
            inbox,
            clubs,
            openClub,
            titleBarHeight = if (window.fullWindowContent) MAC_TITLE_BAR_HEIGHT else 0.dp,
        )
    }
    ShellPart(visible, Modifier.padding(start = panelRoom(form)).fillMaxWidth()) {
        DisposableEffect(window) {
            window.toolbarShown = true
            onDispose { window.toolbarShown = false }
        }
        // The toolbar offers Add and holds the pages' bars (ui/app-shell). It draws a page's actions too, so they see the shell's Add
        // as the page does.
        CompositionLocalProvider(LocalDesktopChrome provides desktopChrome, LocalShellAdd provides shellAdd) {
            DesktopToolbar(
                desktopChrome,
                window,
                commands,
                shellAdd,
                addLabel,
                addItems,
                onSearch = search,
                // With the panel hidden, the traffic lights sit at the toolbar's start.
                startInset = if (form == PanelForm.Hidden && window.fullWindowContent) TRAFFIC_LIGHTS_WIDTH else 0.dp,
            )
        }
    }
}

/** The panel or the toolbar over the page, no larger than itself, fading with the page it frames. */
@Composable
private fun ShellPart(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.zIndex(1f).then(modifier).readBeforeThePage(),
        enter = NavigationEnter,
        exit = NavigationExit,
    ) {
        content()
    }
}
