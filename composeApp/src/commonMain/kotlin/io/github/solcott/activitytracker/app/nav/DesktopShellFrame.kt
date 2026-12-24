package io.github.solcott.activitytracker.app.nav

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.backstack.SaveableBackStack
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.settings.AccountScreen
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

/** A full-screen flow: on macOS under the transparent title bar's row, so its own bar isn't under the traffic lights. */
@Composable
internal fun FullScreenFlow(underTitleBar: Boolean, window: DesktopWindow, screens: @Composable (Modifier) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        if (underTitleBar) Spacer(Modifier.fillMaxWidth().height(MAC_TITLE_BAR_HEIGHT).then(window.titleBarArea))
        screens(Modifier.weight(1f))
    }
}

/** Desktop's shell: the dusk panel beside the unified toolbar over the screens (ui/app-shell, ui/desktop-window). */
@Suppress("LongParameterList") // The shell's state, each passed in.
@Composable
internal fun DesktopShellPanel(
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
    screens: @Composable (Modifier) -> Unit,
) {
    val openClub: (String) -> Unit = { club ->
        select(TopLevelDestination.Clubs)
        navigator.goTo(ClubScreen(club))
    }
    DisposableEffect(window) {
        window.toolbarShown = true
        onDispose { window.toolbarShown = false }
    }
    Row(Modifier.fillMaxSize()) {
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
        // The toolbar offers Add and holds the pages' bars (ui/app-shell). It draws a page's actions too, so they see the shell's Add
        // as the page does.
        CompositionLocalProvider(LocalDesktopChrome provides desktopChrome, LocalShellAdd provides shellAdd) {
            Column(Modifier.weight(1f)) {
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
                screens(Modifier.weight(1f).revealHeadingOnScrollUp(desktopChrome))
            }
        }
    }
}
