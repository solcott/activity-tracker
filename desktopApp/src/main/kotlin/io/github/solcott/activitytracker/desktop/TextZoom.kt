package io.github.solcott.activitytracker.desktop

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import java.nio.file.Path
import java.util.Properties
import kotlin.io.path.exists
import kotlin.io.path.inputStream
import kotlin.io.path.outputStream

/**
 * The window's text size (View > Zoom In, Zoom Out, Actual Size: ⌘+, ⌘− and ⌘0, Ctrl elsewhere), a step from [STEPS] that multiplies the
 * system's font scale, so text grows and the layout around it, sized in dp, reflows instead of growing off the window. It is kept in a
 * properties file beside the window's place, so the app reopens at the size the athlete chose.
 */
@Stable
class TextZoom(private val file: Path) {
    /** The scale text is drawn at now: 1 at Actual Size. */
    var scale: Float by mutableFloatStateOf(load())
        private set

    val canZoomIn: Boolean
        get() = scale < STEPS.last()

    val canZoomOut: Boolean
        get() = scale > STEPS.first()

    val isActualSize: Boolean
        get() = scale == 1f

    fun zoomIn() = set(STEPS.firstOrNull { it > scale } ?: STEPS.last())

    fun zoomOut() = set(STEPS.lastOrNull { it < scale } ?: STEPS.first())

    fun actualSize() = set(1f)

    private fun set(value: Float) {
        if (value == scale) return
        scale = value
        val _ = runCatching {
            file.outputStream().use {
                Properties().apply { setProperty(SCALE, value.toString()) }.store(it, "Activity Tracker's text size")
            }
        }
    }

    private fun load(): Float = runCatching {
        if (!file.exists()) return 1f
        val saved = Properties().apply { file.inputStream().use(::load) }.getProperty(SCALE).toFloat()
        // Only a step: a hand-edited or older value snaps to the nearest one.
        STEPS.minBy { kotlin.math.abs(it - saved) }
    }
        .getOrDefault(1f)

    companion object {
        private const val SCALE = "scale"

        /** The sizes text steps through, as a browser's zoom does, from a little smaller to twice the size. */
        val STEPS = listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 1.75f, 2f)
    }
}
