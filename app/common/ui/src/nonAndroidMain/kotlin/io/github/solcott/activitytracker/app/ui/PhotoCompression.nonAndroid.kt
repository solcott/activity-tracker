package io.github.solcott.activitytracker.app.ui

import org.jetbrains.skia.EncodedImageFormat

internal actual fun encodePhoto(image: ByteArray, maxPixels: Int, quality: Int): CompressedPhoto {
    val scaled = scaledImage(image, maxPixels)
    scaled.encodeToData(EncodedImageFormat.WEBP, quality)?.let {
        return CompressedPhoto(it.bytes, WEBP, scaled.width, scaled.height)
    }
    val jpeg = scaled.encodeToData(EncodedImageFormat.JPEG, JPEG_QUALITY) ?: error("Couldn't encode the photo")
    return CompressedPhoto(jpeg.bytes, JPEG, scaled.width, scaled.height)
}
