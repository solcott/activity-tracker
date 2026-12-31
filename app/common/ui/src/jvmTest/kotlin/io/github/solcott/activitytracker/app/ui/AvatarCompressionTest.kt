package io.github.solcott.activitytracker.app.ui

import io.github.solcott.activitytracker.app.profile.EditProfileLimits
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

/** A picked profile photo as it is saved (profile/private-details). */
class AvatarCompressionTest {
    /** A PNG of small random squares, which a JPEG can't make small. */
    private fun noisyPhoto(width: Int, height: Int): ByteArray {
        val surface = Surface.makeRasterN32Premul(width, height)
        val paint = Paint()
        val random = Random(1)
        for (x in 0 until width step 2) for (y in 0 until height step 2) {
            paint.color = random.nextInt() or OPAQUE
            surface.canvas.drawRect(Rect.makeXYWH(x.toFloat(), y.toFloat(), 2f, 2f), paint)
        }
        return requireNotNull(surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)).bytes
    }

    private suspend fun saved(image: ByteArray, maxBytes: Int = EditProfileLimits.avatarBytes) =
        compressAvatarWithin(image, EditProfileLimits.avatarPixels, EditProfileLimits.avatarQuality, maxBytes)

    private fun size(jpeg: ByteArray): Pair<Int, Int> = Image.makeFromEncoded(jpeg).let { it.width to it.height }

    @Test
    fun aLargePhotoIsScaledToThePortraitsSizeWithinTheRecordsLimit() = runTest {
        val jpeg = saved(noisyPhoto(2160, 1620))

        assertEquals(1080 to 810, size(jpeg))
        assertTrue(jpeg.size <= EditProfileLimits.avatarBytes, "${jpeg.size} bytes")
    }

    @Test
    fun aPhotoOverTheByteLimitIsSavedAtALowerQuality() = runTest {
        val photo = noisyPhoto(1080, 1080)
        val best = compressAvatar(photo, EditProfileLimits.avatarPixels, EditProfileLimits.avatarQuality)

        val jpeg = saved(photo, maxBytes = best.size - 1)

        assertTrue(jpeg.size < best.size, "${jpeg.size} of ${best.size} bytes")
        assertEquals(1080 to 1080, size(jpeg))
    }

    @Test fun aSmallPhotoIsNeverEnlarged() = runTest { assertEquals(400 to 300, size(saved(noisyPhoto(400, 300)))) }

    @Test
    fun aPhotoIsSavedWithoutItsLocation() = runTest {
        val plain = requireNotNull(Surface.makeRasterN32Premul(64, 48).makeImageSnapshot().encodeToData(EncodedImageFormat.JPEG)).bytes
        val exif = "Exif\u0000\u0000GPSLatitude 45.5 GPSLongitude 7.2".encodeToByteArray()
        val app1 = byteArrayOf(0xFF.toByte(), 0xE1.toByte(), 0, (exif.size + 2).toByte()) + exif
        val tagged = plain.copyOfRange(0, 2) + app1 + plain.copyOfRange(2, plain.size)
        assertTrue("GPSLatitude" in tagged.decodeToString())

        val text = saved(tagged).decodeToString()

        assertTrue("Exif" !in text && "GPS" !in text, "the saved photo says nothing of where")
    }

    private companion object {
        const val OPAQUE = -0x1000000
    }
}
