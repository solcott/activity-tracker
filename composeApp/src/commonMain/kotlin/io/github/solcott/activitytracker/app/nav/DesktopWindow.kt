package io.github.solcott.activitytracker.app.nav

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import com.slack.circuit.runtime.screen.Screen

/**
 * The desktop window around the app (ui/desktop-window), which `desktopApp` creates and provides ([LocalDesktopWindow]): what the shell
 * needs of the window, and what the menu bar needs of the shell.
 */
@Stable
class DesktopWindow(
    /** Whether shortcuts are written with ⌘ (macOS) rather than Ctrl. */
    val mac: Boolean = false,
    /** Whether the content runs under a transparent title bar (macOS), so the panel's top leaves the traffic lights their room. */
    val fullWindowContent: Boolean = false,
    sidebarHidden: Boolean = false,
) {
    /** Whether the athlete hid the sidebar (⌃⌘S, its toolbar button, View › Hide sidebar); the window remembers it. */
    var sidebarHidden: Boolean by mutableStateOf(sidebarHidden)

    /** What the menu bar and its shortcuts run, kept by the signed-in shell; null while signed out. */
    var commands: DesktopCommands? by mutableStateOf(null)

    /** Whether the window fills the screen, which the View menu's item names. */
    var fullScreen: Boolean by mutableStateOf(false)

    /**
     * Whether the shell's toolbar shows, so on macOS the traffic lights move into its row, inside the panel; a full-screen flow or sign-in
     * keeps them in the title bar's row. `desktopApp` follows it.
     */
    var toolbarShown: Boolean by mutableStateOf(false)

    /** Focuses the toolbar's search field (⌘F). */
    val searchFocus: FocusRequester = FocusRequester()

    /**
     * What the toolbar's empty space does on the window: on macOS it moves the window when dragged and zooms it on a double click, as a
     * title bar does. Set by `desktopApp`, which has the window; nothing elsewhere.
     */
    var titleBarArea: Modifier by mutableStateOf(Modifier)

    /** A shortcut as this OS writes it: "⌘[" on macOS, "Ctrl+[" elsewhere; with [alt], "⌃⌘S" and "Ctrl+Alt+S". */
    fun shortcut(key: String, alt: Boolean = false): String =
        when {
            mac && alt -> "⌃⌘$key"
            mac -> "⌘$key"
            alt -> "Ctrl+Alt+$key"
            else -> "Ctrl+$key"
        }
}

/** The desktop window while the app runs in one; null on Android and the web, and in tests and previews that give none. */
val LocalDesktopWindow = staticCompositionLocalOf<DesktopWindow?> { null }

/** Something the menu bar, a shortcut or the toolbar does in the signed-in shell. */
enum class DesktopCommand {
    NewActivity,
    ImportFile,
    ExportData,
    Settings,
    Feed,
    Explore,
    Clubs,
    You,
    Back,
    Forward,
    ToggleSidebar,
    FocusSearch,
    Help,
}

/**
 * The signed-in shell's commands as the menu bar shows them: each runs only while [isEnabled], which follows what the shell shows. A
 * full-screen flow (adding or importing an activity, editing the profile) disables them all: its own page has its way out, and may ask
 * first.
 */
@Stable
class DesktopCommands(private val enabled: Set<DesktopCommand>, private val run: (DesktopCommand) -> Unit) {
    fun isEnabled(command: DesktopCommand): Boolean = command in enabled

    /** Runs [command] if it is enabled now. */
    fun run(command: DesktopCommand) {
        if (isEnabled(command)) run.invoke(command)
    }

    companion object {
        /**
         * The commands for a shell that [showsNavigation] (no full-screen flow on top), whose tab can go back ([canGoBack]: a page above
         * its root) and forward ([canGoForward]: a page it went back from).
         */
        fun of(showsNavigation: Boolean, canGoBack: Boolean, canGoForward: Boolean, run: (DesktopCommand) -> Unit): DesktopCommands {
            val enabled =
                DesktopCommand.entries.filterTo(mutableSetOf()) { command ->
                    when (command) {
                        DesktopCommand.Back -> canGoBack && showsNavigation
                        DesktopCommand.Forward -> canGoForward && showsNavigation
                        else -> showsNavigation
                    }
                }
            return DesktopCommands(enabled, run)
        }
    }
}

/** The tab a View command selects, or null for another command. */
internal val DesktopCommand.destination: TopLevelDestination?
    get() =
        when (this) {
            DesktopCommand.Feed -> TopLevelDestination.Feed
            DesktopCommand.Explore -> TopLevelDestination.Explore
            DesktopCommand.Clubs -> TopLevelDestination.Clubs
            DesktopCommand.You -> TopLevelDestination.You
            else -> null
        }

/**
 * Forward for desktop's toolbar and Go menu (ui/desktop-window), which Circuit's stacks lack: per tab, the pages Back left, as a browser
 * keeps them. It watches each tab's stack ([observe]): pages popped are kept to go forward to, the page Forward opens leaves the list, and
 * any other page opened clears it. Switching tabs keeps each tab's list. Not saved across restarts.
 */
@Stable
class ForwardHistory {
    /** Each tab's stack as last seen, bottom first. */
    private val seen = mutableMapOf<TopLevelDestination, List<Screen>>()

    /** Each tab's pages ahead, the next last. */
    private val ahead = mutableStateMapOf<TopLevelDestination, List<Screen>>()

    /** The page Forward opens on [tab], or null when there is none. */
    fun next(tab: TopLevelDestination): Screen? = ahead[tab]?.lastOrNull()

    /** Takes [stack], [tab]'s stack bottom first, as it is now. */
    fun observe(tab: TopLevelDestination, stack: List<Screen>) {
        val before = seen.put(tab, stack) ?: return
        val list = ahead[tab].orEmpty()
        ahead[tab] =
            when {
                stack == before -> list
                // Back: what was popped is ahead, the nearest last.
                stack.size < before.size && before.take(stack.size) == stack -> list + before.drop(stack.size).asReversed()
                // Opened: Forward's own page leaves the list; any other clears it.
                stack.size > before.size && stack.take(before.size) == before ->
                    stack.drop(before.size).fold(list) { left, page -> if (left.lastOrNull() == page) left.dropLast(1) else emptyList() }
                else -> emptyList()
            }
    }
}
