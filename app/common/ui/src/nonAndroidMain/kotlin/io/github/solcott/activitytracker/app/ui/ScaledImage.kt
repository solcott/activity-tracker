package io.github.solcott.activitytracker.app.ui

import kotlin.math.max
import kotlin.math.roundToInt
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

/**
 * [image] decoded and scaled to at most [maxPixels] on its long edge, never enlarged. Skia, which Compose ships on desktop and web, decodes
 * it upright, turned as the camera's EXIF orientation says.
 */
internal fun scaledImage(image: ByteArray, maxPixels: Int): Image {
    val source = Image.makeFromEncoded(image)
    val scale = minOf(1f, maxPixels.toFloat() / max(source.width, source.height))
    val width = (source.width * scale).roundToInt().coerceAtLeast(1)
    val height = (source.height * scale).roundToInt().coerceAtLeast(1)
    val surface = Surface.makeRasterN32Premul(width, height)
    surface.canvas.drawImageRect(source, Rect.makeWH(width.toFloat(), height.toFloat()))
    return surface.makeImageSnapshot()
}
