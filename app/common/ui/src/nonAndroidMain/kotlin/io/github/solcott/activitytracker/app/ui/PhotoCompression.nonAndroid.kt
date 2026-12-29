package io.github.solcott.activitytracker.app.ui

import kotlin.math.max
import kotlin.math.roundToInt
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

// Skia, which Compose ships on desktop and web, decodes and encodes WebP alike. Its decoded image is already upright, turned as the
// camera's EXIF orientation says.
internal actual fun encodePhoto(image: ByteArray, maxPixels: Int, quality: Int): CompressedPhoto {
    val source = Image.makeFromEncoded(image)
    val scale = minOf(1f, maxPixels.toFloat() / max(source.width, source.height))
    val width = (source.width * scale).roundToInt().coerceAtLeast(1)
    val height = (source.height * scale).roundToInt().coerceAtLeast(1)
    val surface = Surface.makeRasterN32Premul(width, height)
    surface.canvas.apply {
        scale(scale, scale)
        drawImageRect(source, Rect.makeWH(source.width.toFloat(), source.height.toFloat()))
    }
    val snapshot = surface.makeImageSnapshot()
    snapshot.encodeToData(EncodedImageFormat.WEBP, quality)?.let {
        return CompressedPhoto(it.bytes, WEBP, width, height)
    }
    val jpeg = snapshot.encodeToData(EncodedImageFormat.JPEG, JPEG_QUALITY) ?: error("Couldn't encode the photo")
    return CompressedPhoto(jpeg.bytes, JPEG, width, height)
}
