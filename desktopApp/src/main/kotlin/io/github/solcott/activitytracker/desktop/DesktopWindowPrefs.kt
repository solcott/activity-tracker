package io.github.solcott.activitytracker.desktop

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import java.awt.GraphicsEnvironment
import java.nio.file.Path
import java.util.Properties
import kotlin.io.path.exists
import kotlin.io.path.inputStream
import kotlin.io.path.outputStream

/** Where and how big the window was, in the window system's units (dp), on which display, and whether its sidebar was hidden. */
@Immutable
data class WindowPlace(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    /** The display it was on (`GraphicsDevice.getIDstring`), or null when unknown. */
    val display: String?,
    val sidebarHidden: Boolean,
)

/** A connected display: its id and its bounds on the virtual screen. */
data class DisplayBounds(val id: String, val x: Int, val y: Int, val width: Int, val height: Int) {
    fun contains(px: Int, py: Int): Boolean = px >= x && py >= y && px < x + width && py < y + height
}

/** Where the window opens: its top-left, or null to centre it on the main display, and its size. */
data class WindowOpening(val x: Int?, val y: Int?, val width: Int, val height: Int)

/**
 * The window's remembered state (ui/desktop-window): its size, position, display and sidebar, kept in a properties file in the app's data
 * directory, and the rules it reopens by ([opening]).
 */
@Stable // Only reads and writes its file; its one field never changes.
class DesktopWindowPrefs(private val file: Path) {
    /** What was saved last, or null the first time (or when the file can't be read). */
    fun load(): WindowPlace? = runCatching {
        if (!file.exists()) return null
        val props = Properties().apply { file.inputStream().use(::load) }
        WindowPlace(
            x = props.getProperty(X).toInt(),
            y = props.getProperty(Y).toInt(),
            width = props.getProperty(WIDTH).toInt(),
            height = props.getProperty(HEIGHT).toInt(),
            display = props.getProperty(DISPLAY),
            sidebarHidden = props.getProperty(SIDEBAR_HIDDEN).toBoolean(),
        )
    }
        .getOrNull()

    fun save(place: WindowPlace) {
        val props = Properties()
        props.setProperty(X, place.x.toString())
        props.setProperty(Y, place.y.toString())
        props.setProperty(WIDTH, place.width.toString())
        props.setProperty(HEIGHT, place.height.toString())
        place.display?.let { props.setProperty(DISPLAY, it) }
        props.setProperty(SIDEBAR_HIDDEN, place.sidebarHidden.toString())
        val _ = runCatching { file.outputStream().use { props.store(it, "Activity Tracker's window") } }
    }

    companion object {
        private const val X = "x"
        private const val Y = "y"
        private const val WIDTH = "width"
        private const val HEIGHT = "height"
        private const val DISPLAY = "display"
        private const val SIDEBAR_HIDDEN = "sidebarHidden"

        /** The smallest window, about a phone's size, below which the layout stops working. */
        const val MIN_WIDTH = 400
        const val MIN_HEIGHT = 600

        /** The first window: room for the expanded panel. */
        const val DEFAULT_WIDTH = 1200
        const val DEFAULT_HEIGHT = 800

        /** How much of the window's top must be on its display for the place to be kept: enough to grab it. */
        private const val GRAB = 40

        /**
         * Where the window opens from [saved] on [displays] (the first is the main one): the saved place when the display it was on is
         * still connected and holds the window's top, else centred on the main display. The size is never under the minimum, and never over
         * the display it opens on.
         */
        fun opening(saved: WindowPlace?, displays: List<DisplayBounds>): WindowOpening {
            val main = displays.first()
            val on = saved?.let { place -> displays.firstOrNull { it.id == place.display } }
            val kept = saved != null && on != null && on.contains(saved.x + GRAB, saved.y + GRAB / 2)
            val display = if (kept) checkNotNull(on) else main
            val width = (saved?.width ?: DEFAULT_WIDTH).coerceAtLeast(MIN_WIDTH).coerceAtMost(display.width.coerceAtLeast(MIN_WIDTH))
            val height = (saved?.height ?: DEFAULT_HEIGHT).coerceAtLeast(MIN_HEIGHT).coerceAtMost(display.height.coerceAtLeast(MIN_HEIGHT))
            return if (kept) WindowOpening(checkNotNull(saved).x, saved.y, width, height) else WindowOpening(null, null, width, height)
        }

        /** The connected displays, the main one first. */
        fun displays(): List<DisplayBounds> {
            val env = GraphicsEnvironment.getLocalGraphicsEnvironment()
            val main = env.defaultScreenDevice
            return (listOf(main) + env.screenDevices.filter { it != main }).map { device ->
                val bounds = device.defaultConfiguration.bounds
                DisplayBounds(device.iDstring, bounds.x, bounds.y, bounds.width, bounds.height)
            }
        }
    }
}
