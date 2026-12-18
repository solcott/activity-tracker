package io.github.solcott.activitytracker.desktop

import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** View > Zoom In, Zoom Out and Actual Size: the window's text size, stepped and kept between launches. */
class TextZoomTest {
    private val file = createTempDirectory("text-zoom").resolve("text-zoom.properties")

    @Test
    fun opensAtActualSizeWithNothingSaved() {
        val zoom = TextZoom(file)
        assertEquals(1f, zoom.scale)
        assertTrue(zoom.isActualSize)
    }

    @Test
    fun stepsThroughTheSizesAndStopsAtEachEnd() {
        val zoom = TextZoom(file)
        zoom.zoomIn()
        assertEquals(1.15f, zoom.scale)
        repeat(TextZoom.STEPS.size) { zoom.zoomIn() }
        assertEquals(TextZoom.STEPS.last(), zoom.scale)
        assertFalse(zoom.canZoomIn)
        repeat(TextZoom.STEPS.size) { zoom.zoomOut() }
        assertEquals(TextZoom.STEPS.first(), zoom.scale)
        assertFalse(zoom.canZoomOut)
        zoom.actualSize()
        assertEquals(1f, zoom.scale)
    }

    @Test
    fun reopensAtTheSizeChosen() {
        TextZoom(file).apply {
            zoomIn()
            zoomIn()
        }
        assertEquals(1.3f, TextZoom(file).scale)
    }

    @Test
    fun aValueOffTheStepsSnapsToTheNearest() {
        file.writeText("scale=1.2\n")
        assertEquals(1.15f, TextZoom(file).scale)
    }

    @Test
    fun anUnreadableFileOpensAtActualSize() {
        file.writeText("scale=big\n")
        assertEquals(1f, TextZoom(file).scale)
    }
}
