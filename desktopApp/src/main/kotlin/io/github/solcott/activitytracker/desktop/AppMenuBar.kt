package io.github.solcott.activitytracker.desktop

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.MenuScope
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import io.github.solcott.activitytracker.app.nav.DesktopCommand
import io.github.solcott.activitytracker.app.nav.DesktopWindow
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_back
import io.github.solcott.activitytracker.composeApp.resources.desktop_about
import io.github.solcott.activitytracker.composeApp.resources.desktop_actual_size
import io.github.solcott.activitytracker.composeApp.resources.desktop_close_window
import io.github.solcott.activitytracker.composeApp.resources.desktop_copy
import io.github.solcott.activitytracker.composeApp.resources.desktop_cut
import io.github.solcott.activitytracker.composeApp.resources.desktop_enter_full_screen
import io.github.solcott.activitytracker.composeApp.resources.desktop_exit_full_screen
import io.github.solcott.activitytracker.composeApp.resources.desktop_export_data
import io.github.solcott.activitytracker.composeApp.resources.desktop_find
import io.github.solcott.activitytracker.composeApp.resources.desktop_forward
import io.github.solcott.activitytracker.composeApp.resources.desktop_help
import io.github.solcott.activitytracker.composeApp.resources.desktop_hide_sidebar
import io.github.solcott.activitytracker.composeApp.resources.desktop_import_file
import io.github.solcott.activitytracker.composeApp.resources.desktop_menu_edit
import io.github.solcott.activitytracker.composeApp.resources.desktop_menu_file
import io.github.solcott.activitytracker.composeApp.resources.desktop_menu_go
import io.github.solcott.activitytracker.composeApp.resources.desktop_menu_help
import io.github.solcott.activitytracker.composeApp.resources.desktop_menu_view
import io.github.solcott.activitytracker.composeApp.resources.desktop_menu_window
import io.github.solcott.activitytracker.composeApp.resources.desktop_minimize
import io.github.solcott.activitytracker.composeApp.resources.desktop_new_activity
import io.github.solcott.activitytracker.composeApp.resources.desktop_paste
import io.github.solcott.activitytracker.composeApp.resources.desktop_redo
import io.github.solcott.activitytracker.composeApp.resources.desktop_select_all
import io.github.solcott.activitytracker.composeApp.resources.desktop_settings
import io.github.solcott.activitytracker.composeApp.resources.desktop_show_sidebar
import io.github.solcott.activitytracker.composeApp.resources.desktop_undo
import io.github.solcott.activitytracker.composeApp.resources.desktop_zoom
import io.github.solcott.activitytracker.composeApp.resources.desktop_zoom_in
import io.github.solcott.activitytracker.composeApp.resources.desktop_zoom_out
import io.github.solcott.activitytracker.composeApp.resources.nav_clubs
import io.github.solcott.activitytracker.composeApp.resources.nav_explore
import io.github.solcott.activitytracker.composeApp.resources.nav_feed
import io.github.solcott.activitytracker.composeApp.resources.nav_you
import java.awt.Window as AwtWindow
import java.awt.event.KeyEvent
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The window's menu bar (ui/desktop-window): File, Edit, View, Go, Window and Help, each item showing its shortcut, which the menu bar
 * fires on every OS (⌘ on macOS, Ctrl elsewhere). The shell's commands come from [desktop]'s [DesktopWindow.commands] and are disabled
 * while the shell can't run them (signed out, a full-screen flow). On macOS these are the system menu bar's menus, and Settings… and About
 * are the app menu's ([installMacAppMenu]); elsewhere Settings… is under File and About under Help.
 */
@Composable
fun FrameWindowScope.AppMenuBar(desktop: DesktopWindow, state: WindowState, zoom: TextZoom, onClose: () -> Unit, onAbout: () -> Unit) {
    val commands = desktop.commands
    val mac = desktop.mac

    /** An item running a shell [command], enabled while it can run. */
    @Composable
    fun MenuScope.Command(name: StringResource, command: DesktopCommand, shortcut: KeyShortcut?) {
        Item(
            stringResource(name),
            enabled = commands?.isEnabled(command) == true,
            shortcut = shortcut,
            onClick = { commands?.run(command) },
        )
    }

    MenuBar {
        Menu(stringResource(Res.string.desktop_menu_file)) {
            Command(Res.string.desktop_new_activity, DesktopCommand.NewActivity, shortcut(Key.N, mac))
            Command(Res.string.desktop_import_file, DesktopCommand.ImportFile, shortcut(Key.O, mac))
            Command(Res.string.desktop_export_data, DesktopCommand.ExportData, null)
            if (!mac) {
                Separator()
                Command(Res.string.desktop_settings, DesktopCommand.Settings, shortcut(Key.Comma, mac))
            }
            Separator()
            Item(stringResource(Res.string.desktop_close_window), shortcut = shortcut(Key.W, mac), onClick = onClose)
        }
        Menu(stringResource(Res.string.desktop_menu_edit)) {
            TextCommand(window, Res.string.desktop_undo, KeyEvent.VK_Z, shift = false, mac)
            TextCommand(window, Res.string.desktop_redo, KeyEvent.VK_Z, shift = true, mac)
            Separator()
            TextCommand(window, Res.string.desktop_cut, KeyEvent.VK_X, shift = false, mac)
            TextCommand(window, Res.string.desktop_copy, KeyEvent.VK_C, shift = false, mac)
            TextCommand(window, Res.string.desktop_paste, KeyEvent.VK_V, shift = false, mac)
            TextCommand(window, Res.string.desktop_select_all, KeyEvent.VK_A, shift = false, mac)
            Separator()
            Command(Res.string.desktop_find, DesktopCommand.FocusSearch, shortcut(Key.F, mac))
        }
        Menu(stringResource(Res.string.desktop_menu_view)) {
            Command(Res.string.nav_feed, DesktopCommand.Feed, shortcut(Key.One, mac))
            Command(Res.string.nav_explore, DesktopCommand.Explore, shortcut(Key.Two, mac))
            Command(Res.string.nav_clubs, DesktopCommand.Clubs, shortcut(Key.Three, mac))
            Command(Res.string.nav_you, DesktopCommand.You, shortcut(Key.Four, mac))
            Separator()
            Command(
                if (desktop.sidebarHidden) Res.string.desktop_show_sidebar else Res.string.desktop_hide_sidebar,
                DesktopCommand.ToggleSidebar,
                // ⌃⌘S on macOS, Ctrl+Alt+S elsewhere.
                if (mac) KeyShortcut(Key.S, ctrl = true, meta = true) else KeyShortcut(Key.S, ctrl = true, alt = true),
            )
            Separator()
            // Text size, as a browser's zoom: ⌘+ (the = key, + unshifted), ⌘− and ⌘0.
            Item(
                stringResource(Res.string.desktop_zoom_in),
                enabled = zoom.canZoomIn,
                shortcut = shortcut(Key.Equals, mac),
                onClick = zoom::zoomIn,
            )
            Item(
                stringResource(Res.string.desktop_zoom_out),
                enabled = zoom.canZoomOut,
                shortcut = shortcut(Key.Minus, mac),
                onClick = zoom::zoomOut,
            )
            Item(
                stringResource(Res.string.desktop_actual_size),
                enabled = !zoom.isActualSize,
                shortcut = shortcut(Key.Zero, mac),
                onClick = zoom::actualSize,
            )
        }
        Menu(stringResource(Res.string.desktop_menu_go)) {
            Command(Res.string.action_back, DesktopCommand.Back, shortcut(Key.LeftBracket, mac))
            Command(Res.string.desktop_forward, DesktopCommand.Forward, shortcut(Key.RightBracket, mac))
        }
        Menu(stringResource(Res.string.desktop_menu_window)) {
            Item(stringResource(Res.string.desktop_minimize), shortcut = shortcut(Key.M, mac), onClick = { state.isMinimized = true })
            Item(
                stringResource(Res.string.desktop_zoom),
                onClick = {
                    state.placement =
                        if (state.placement == WindowPlacement.Maximized) WindowPlacement.Floating else WindowPlacement.Maximized
                },
            )
            val fullScreen = state.placement == WindowPlacement.Fullscreen
            Item(
                stringResource(if (fullScreen) Res.string.desktop_exit_full_screen else Res.string.desktop_enter_full_screen),
                // ⌃⌘F on macOS, F11 elsewhere.
                shortcut = if (mac) KeyShortcut(Key.F, ctrl = true, meta = true) else KeyShortcut(Key.F11),
                onClick = { state.placement = if (fullScreen) WindowPlacement.Floating else WindowPlacement.Fullscreen },
            )
        }
        Menu(stringResource(Res.string.desktop_menu_help)) {
            Command(Res.string.desktop_help, DesktopCommand.Help, shortcut = null)
            Separator()
            Item(stringResource(Res.string.desktop_about), onClick = onAbout)
        }
    }
}

/** ⌘[key] on macOS, Ctrl+[key] elsewhere. */
private fun shortcut(key: Key, mac: Boolean): KeyShortcut = if (mac) KeyShortcut(key, meta = true) else KeyShortcut(key, ctrl = true)

/**
 * An Edit item for the system's text commands: it hands its keys to whatever holds the focus, so a focused text field cuts, copies or
 * pastes as it would from the keyboard. A text field that takes the keys first answers them itself; nothing happens with none focused.
 */
@Composable
private fun MenuScope.TextCommand(window: AwtWindow, name: StringResource, keyCode: Int, shift: Boolean, mac: Boolean) {
    val key = Key(keyCode)
    Item(
        stringResource(name),
        shortcut = if (mac) KeyShortcut(key, meta = true, shift = shift) else KeyShortcut(key, ctrl = true, shift = shift),
        onClick = { TextKeys.send(window, keyCode, shift, mac) },
    )
}

/** Sends a text command's keys to the window's focus owner, once: the keys reaching the menu again while it does are ignored. */
private object TextKeys {
    private var sending = false

    fun send(window: AwtWindow, keyCode: Int, shift: Boolean, mac: Boolean) {
        if (sending) return
        val target = window.mostRecentFocusOwner ?: return
        val modifiers = (if (mac) KeyEvent.META_DOWN_MASK else KeyEvent.CTRL_DOWN_MASK) or (if (shift) KeyEvent.SHIFT_DOWN_MASK else 0)
        sending = true
        try {
            val now = System.currentTimeMillis()
            target.dispatchEvent(KeyEvent(target, KeyEvent.KEY_PRESSED, now, modifiers, keyCode, KeyEvent.CHAR_UNDEFINED))
            target.dispatchEvent(KeyEvent(target, KeyEvent.KEY_RELEASED, now, modifiers, keyCode, KeyEvent.CHAR_UNDEFINED))
        } finally {
            sending = false
        }
    }
}
