package io.github.solcott.activitytracker.app.ui

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.roundToInt

internal actual fun encodePhoto(image: ByteArray, maxPixels: Int, quality: Int): CompressedPhoto {
    // Decoded at the size kept, so a 50 MP photo doesn't take hundreds of megabytes, and upright, turned as its EXIF orientation says.
    val upright =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(image))) { decoder, info, _ ->
            val scale = minOf(1f, maxPixels.toFloat() / max(info.size.width, info.size.height))
            decoder.setTargetSize(
                (info.size.width * scale).roundToInt().coerceAtLeast(1),
                (info.size.height * scale).roundToInt().coerceAtLeast(1),
            )
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            // A photo cut short keeps what it has.
            decoder.setOnPartialImageListener { true }
        }
    val out = ByteArrayOutputStream()
    @Suppress("DEPRECATION") // WEBP_LOSSY needs API 30; before it, WEBP below quality 100 is lossy.
    val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
    upright.compress(format, quality.coerceAtMost(MAX_LOSSY_QUALITY), out)
    return CompressedPhoto(out.toByteArray(), WEBP, upright.width, upright.height).also { upright.recycle() }
}

private const val MAX_LOSSY_QUALITY = 99
