package io.github.solcott.activitytracker.desktop

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowState
import java.awt.MouseInfo
import kotlin.math.abs

/** Whether this is macOS, where the window draws into its title bar and the menus are the system menu bar's (ui/desktop-window). */
val isMac: Boolean = System.getProperty("os.name").lowercase().startsWith("mac")

/**
 * Runs the window's content under a transparent title bar on macOS: a full-size content view with the title hidden, so the traffic lights
 * sit over the shell's panel and its toolbar takes the title bar's row. These are OpenJDK's own (Corretto's) root pane properties; a JDK
 * without them keeps the normal title bar.
 */
fun ComposeWindow.drawIntoTitleBar() {
    rootPane.putClientProperty("apple.awt.fullWindowContent", true)
    rootPane.putClientProperty("apple.awt.transparentTitleBar", true)
    rootPane.putClientProperty("apple.awt.windowTitleVisible", false)
}

/** What a double click on the title bar does, as System Settings › Desktop & Dock says ("Double-click a window's title bar to"). */
enum class TitleBarDoubleClick {
    Zoom,
    Minimize,
    Nothing;

    companion object {
        /** The athlete's setting, read from `AppleActionOnDoubleClick`; Zoom, macOS's default, when unset or unreadable. */
        fun current(): TitleBarDoubleClick =
            when (
                runCatching {
                    ProcessBuilder("defaults", "read", "-g", "AppleActionOnDoubleClick")
                        .redirectErrorStream(true)
                        .start()
                        .inputStream
                        .bufferedReader()
                        .readText()
                        .trim()
                }
                    .getOrNull()
            ) {
                "Minimize" -> Minimize
                "None" -> Nothing
                else -> Zoom
            }
    }
}

/**
 * The toolbar's empty space as macOS's title bar: a drag moves [window], and a double click zooms or minimizes it as [doubleClick] says
 * (read when the window opens).
 */
fun Modifier.macTitleBar(window: ComposeWindow, state: WindowState, doubleClick: TitleBarDoubleClick): Modifier =
    pointerInput(window, state, doubleClick) {
        var lastUp = 0L
        awaitEachGesture {
            if (dragWindow(window, state)) return@awaitEachGesture
            val upAt = System.currentTimeMillis()
            if (upAt - lastUp <= viewConfiguration.doubleTapTimeoutMillis) {
                lastUp = 0L
                doubleClick.apply(state)
            } else {
                lastUp = upAt
            }
        }
    }

/** Follows one press: past the touch slop it moves [window] with the pointer (while floating). Says whether it dragged. */
private suspend fun AwaitPointerEventScope.dragWindow(window: ComposeWindow, state: WindowState): Boolean {
    val down = awaitFirstDown(requireUnconsumed = false)
    val start = MouseInfo.getPointerInfo()?.location ?: return true
    val origin = window.location
    var dragged = false
    var change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
    while (change != null && change.pressed) {
        val moved = abs(change.position.x - down.position.x) + abs(change.position.y - down.position.y)
        if (moved > viewConfiguration.touchSlop) dragged = true
        val now = MouseInfo.getPointerInfo()?.location
        if (dragged && state.placement == WindowPlacement.Floating && now != null) {
            window.setLocation(origin.x + now.x - start.x, origin.y + now.y - start.y)
            change.consume()
        }
        change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
    }
    return dragged
}

/** What a double click on the title bar does to the window in [state]. */
private fun TitleBarDoubleClick.apply(state: WindowState) {
    when (this) {
        TitleBarDoubleClick.Zoom ->
            state.placement = if (state.placement == WindowPlacement.Maximized) WindowPlacement.Floating else WindowPlacement.Maximized
        TitleBarDoubleClick.Minimize -> state.isMinimized = true
        TitleBarDoubleClick.Nothing -> Unit
    }
}
