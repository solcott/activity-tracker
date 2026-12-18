package io.github.solcott.activitytracker.desktop

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import io.github.solcott.activitytracker.app.App
import io.github.solcott.activitytracker.app.NetworkConfigs
import io.github.solcott.activitytracker.app.di.AppGraph
import io.github.solcott.activitytracker.app.nav.DesktopCommand
import io.github.solcott.activitytracker.app.nav.DesktopWindow
import io.github.solcott.activitytracker.app.nav.LocalDesktopWindow
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.app_name
import io.github.solcott.activitytracker.composeApp.resources.close_while_importing_message
import io.github.solcott.activitytracker.composeApp.resources.close_while_importing_title
import io.github.solcott.activitytracker.data.auth.AuthBrowser
import io.github.solcott.activitytracker.data.di.DesktopAppDirs
import java.awt.Desktop
import java.awt.Dimension
import java.awt.event.WindowEvent
import java.net.URI
import javax.swing.JOptionPane
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource
import org.maplibre.compose.map.ProvideDesktopMapPresentationHost
import org.maplibre.compose.map.rememberDesktopAwtMapPresentationHost

fun main() {
    // The menus in the system menu bar, under the app's name (ui/desktop-window); read when AWT starts, so before the window.
    if (isMac) {
        System.setProperty("apple.laf.useScreenMenuBar", "true")
        System.setProperty("apple.awt.application.name", APP_NAME)
    }
    val port = System.getProperty("activitytracker.oauthPort")?.toInt() ?: NetworkConfigs.DESKTOP_OAUTH_PORT
    val dirs = DesktopAppDirs.forCurrentOs()
    val graph = createGraphFactory<DesktopAppGraph.Factory>().create(dirs, NetworkConfigs.desktop(port))
    val redirects = LoopbackRedirectServer(port, graph.authCoordinator).apply { start() }
    val prefs = DesktopWindowPrefs(dirs.data.resolve("window.properties"))
    val saved = prefs.load()
    val opening = DesktopWindowPrefs.opening(saved, DesktopWindowPrefs.displays())
    val desktop = DesktopWindow(mac = isMac, fullWindowContent = isMac, sidebarHidden = saved?.sidebarHidden ?: false)
    val zoom = TextZoom(dirs.data.resolve("text-zoom.properties"))

    application {
        // Uploads go on only while the app is open: closing mid-import asks first, unless the athlete paused imports (data/upload-queue).
        var importsActive by remember { mutableStateOf(false) }
        val closeTitle = stringResource(Res.string.close_while_importing_title)
        val closeMessage = stringResource(Res.string.close_while_importing_message)
        val appName = stringResource(Res.string.app_name)
        val state = rememberOpeningState(opening)
        // The AWT window, once it exists, for saving its place on close.
        var awtWindow: ComposeWindow? by remember { mutableStateOf(null) }
        Window(
            title = appName,
            state = state,
            onCloseRequest = {
                val close =
                    !importsActive ||
                        JOptionPane.showConfirmDialog(null, closeMessage, closeTitle, JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION
                if (close) {
                    awtWindow?.let { prefs.save(placeOf(it, desktop, saved)) }
                    redirects.stop()
                    MacTrafficLights.beforeClose(appName) { exitApplication() }
                }
            },
        ) {
            redirects.window = window
            awtWindow = window
            SetUpWindow(state, desktop, appName)
            KeepWindowPlace(state, desktop, prefs, saved)
            AppMenuBar(desktop, state, zoom, onClose = { window.dispatchEvent(WindowEvent(window, WindowEvent.WINDOW_CLOSING)) }) {
                showAbout(appName)
            }
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDesktopWindow provides desktop,
                // View > Zoom scales text over the system's own font scale.
                LocalDensity provides Density(density.density, density.fontScale * zoom.scale),
            ) {
                // MapLibre draws into this window's graphics context.
                ProvideDesktopMapPresentationHost(host = rememberDesktopAwtMapPresentationHost(window)) {
                    App(graph, onImportsActive = { importsActive = it })
                }
            }
        }
    }
}

/** The window's state as it opens: where it closed, centred on the main display when that place is gone (ui/desktop-window). */
@Composable
private fun rememberOpeningState(opening: WindowOpening): WindowState =
    rememberWindowState(
        position =
            if (opening.x != null && opening.y != null) WindowPosition(opening.x.dp, opening.y.dp) else WindowPosition(Alignment.Center),
        size = DpSize(opening.width.dp, opening.height.dp),
    )

/** The window's least size and, on macOS, its content under the title bar, the toolbar's drag and zoom, and the app menu's handlers. */
@Composable
private fun FrameWindowScope.SetUpWindow(state: WindowState, desktop: DesktopWindow, appName: String) {
    remember {
        window.minimumSize = Dimension(DesktopWindowPrefs.MIN_WIDTH, DesktopWindowPrefs.MIN_HEIGHT)
        if (isMac) {
            window.drawIntoTitleBar()
            desktop.titleBarArea = Modifier.macTitleBar(window, state, TitleBarDoubleClick.current())
            installMacAppMenu(desktop, onAbout = { showAbout(appName) })
        }
    }
    if (isMac) {
        // Not in full screen, where macOS would draw the toolbar as an opaque bar over the content, and the lights only show with the
        // menu bar anyway.
        val inset = desktop.toolbarShown && !desktop.fullScreen
        SideEffect(inset) { MacTrafficLights.place(appName, inset) }
    }
    desktop.fullScreen = state.placement == WindowPlacement.Fullscreen
}

/** Saves the window's place as the athlete moves, resizes or hides the sidebar, a moment after they stop. */
@OptIn(FlowPreview::class) // debounce
@Composable
private fun FrameWindowScope.KeepWindowPlace(state: WindowState, desktop: DesktopWindow, prefs: DesktopWindowPrefs, saved: WindowPlace?) {
    LaunchedEffect(state) {
        snapshotFlow { Triple(state.position, state.size, desktop.sidebarHidden) }
            .drop(1)
            .debounce(SAVE_AFTER_MS.milliseconds)
            .collect { if (state.placement == WindowPlacement.Floating) prefs.save(placeOf(window, desktop, saved)) }
    }
}

private const val APP_NAME = "Activity Tracker"

/** How long after the window stops moving or resizing its place is saved. */
private const val SAVE_AFTER_MS = 500L

/**
 * The window's place to save: its floating bounds and display, and whether the sidebar is hidden. A window that isn't floating (zoomed or
 * full screen) keeps the place [saved] had, so it reopens at the size it was before.
 */
private fun placeOf(window: ComposeWindow, desktop: DesktopWindow, saved: WindowPlace?): WindowPlace {
    val floating = window.placement == WindowPlacement.Floating
    return if (!floating && saved != null) {
        saved.copy(sidebarHidden = desktop.sidebarHidden)
    } else {
        WindowPlace(
            x = window.x,
            y = window.y,
            width = window.width,
            height = window.height,
            display = window.graphicsConfiguration?.device?.iDstring,
            sidebarHidden = desktop.sidebarHidden,
        )
    }
}

/**
 * macOS's app menu: Settings… (⌘,) opens Settings, and About shows the app's name and version (ui/desktop-window). The rest of the menus
 * are [AppMenuBar]'s.
 */
private fun installMacAppMenu(desktop: DesktopWindow, onAbout: () -> Unit) {
    if (!Desktop.isDesktopSupported()) return
    val system = Desktop.getDesktop()
    if (system.isSupported(Desktop.Action.APP_PREFERENCES)) {
        system.setPreferencesHandler { desktop.commands?.run(DesktopCommand.Settings) }
    }
    if (system.isSupported(Desktop.Action.APP_ABOUT)) system.setAboutHandler { onAbout() }
}

/** The About box: the app's name and its version, as the build says it. */
private fun showAbout(appName: String) {
    val version = DesktopAppGraph::class.java.`package`?.implementationVersion
    JOptionPane.showMessageDialog(null, listOfNotNull(appName, version).joinToString("\n"), appName, JOptionPane.INFORMATION_MESSAGE)
}

@DependencyGraph(AppScope::class)
interface DesktopAppGraph : AppGraph {
    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides dirs: DesktopAppDirs, @Provides atprotoConfig: AtprotoConfig): DesktopAppGraph
    }
}

/** Opens OAuth in the system browser; the redirect comes back to [LoopbackRedirectServer]. */
@ContributesBinding(AppScope::class)
@Inject
class DesktopAuthBrowser : AuthBrowser {
    override fun open(url: String) = Desktop.getDesktop().browse(URI(url))
}
