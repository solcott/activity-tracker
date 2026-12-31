package io.github.solcott.activitytracker.app.ui

import org.jetbrains.skia.EncodedImageFormat

// FileKit has no image compression on the web, so scale and encode with Skia, which Compose already ships there.
actual suspend fun compressAvatar(image: ByteArray, maxPixels: Int, quality: Int): ByteArray =
    (scaledImage(image, maxPixels).encodeToData(EncodedImageFormat.JPEG, quality) ?: error("Couldn't encode the picture as JPEG")).bytes
