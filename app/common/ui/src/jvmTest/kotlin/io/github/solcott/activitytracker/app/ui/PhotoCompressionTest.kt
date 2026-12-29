package io.github.solcott.activitytracker.app.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Color
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

class PhotoCompressionTest {
    /** A noisy 4000×3000 PNG, like a phone camera's full-size photo. */
    private fun cameraPhoto(): ByteArray {
        val surface = Surface.makeRasterN32Premul(4000, 3000)
        val paint = Paint()
        var seed = 1
        for (x in 0 until 4000 step 20) for (y in 0 until 3000 step 20) {
            seed = seed * 1103515245 + 12345
            paint.color = Color.makeRGB(seed ushr 16 and 0xff, seed ushr 8 and 0xff, seed and 0xff)
            surface.canvas.drawRect(Rect.makeXYWH(x.toFloat(), y.toFloat(), 20f, 20f), paint)
        }
        return requireNotNull(surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)).bytes
    }

    @Test
    fun scalesALargePhotoDownToWebpUnderTheTarget() = runTest {
        val photo = compressPhoto(cameraPhoto())

        assertEquals("image/webp", photo.mimeType)
        assertEquals(2048 to 1536, photo.width to photo.height)
        assertTrue(photo.bytes.size <= 1_500_000, "${photo.bytes.size} bytes")
        val decoded = Image.makeFromEncoded(photo.bytes)
        assertEquals(2048 to 1536, decoded.width to decoded.height)
    }

    @Test
    fun keepsASmallPhotosSize() {
        val small = requireNotNull(Surface.makeRasterN32Premul(300, 400).makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)).bytes
        val photo = encodePhoto(small, maxPixels = 2048, quality = 80)
        assertEquals(300 to 400, photo.width to photo.height)
    }

    /** A 40×20 JPEG, red on its left half and blue on its right, tagged with the EXIF [orientation]. */
    private fun turnedPhoto(orientation: Int): ByteArray {
        val surface = Surface.makeRasterN32Premul(40, 20)
        surface.canvas.drawRect(Rect.makeXYWH(0f, 0f, 20f, 20f), Paint().apply { color = Color.RED })
        surface.canvas.drawRect(Rect.makeXYWH(20f, 0f, 20f, 20f), Paint().apply { color = Color.BLUE })
        val jpeg = requireNotNull(surface.makeImageSnapshot().encodeToData(EncodedImageFormat.JPEG)).bytes
        // A big-endian TIFF header and one directory entry: Orientation (0x0112), a short.
        val exif =
            "Exif\u0000\u0000MM\u0000*".encodeToByteArray() +
                byteArrayOf(0, 0, 0, 8, 0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, orientation.toByte(), 0, 0, 0, 0, 0, 0)
        val app1 = byteArrayOf(0xFF.toByte(), 0xE1.toByte(), 0, (exif.size + 2).toByte()) + exif
        return jpeg.copyOfRange(0, 2) + app1 + jpeg.copyOfRange(2, jpeg.size)
    }

    /** Whether the pixel of [photo] at [x], [y] is more red than blue. */
    private fun isRed(photo: CompressedPhoto, x: Int, y: Int): Boolean {
        val color = Bitmap.makeFromImage(Image.makeFromEncoded(photo.bytes)).getColor(x, y)
        return Color.getR(color) > Color.getB(color)
    }

    @Test
    fun aPhotoTakenOnItsSideIsSavedUprightOnce() {
        val clockwise = encodePhoto(turnedPhoto(orientation = 6), maxPixels = 2048, quality = 80)
        assertEquals(20 to 40, clockwise.width to clockwise.height)
        assertTrue(isRed(clockwise, 10, 5) && !isRed(clockwise, 10, 35), "turned clockwise, its left side is on top")

        val upsideDown = encodePhoto(turnedPhoto(orientation = 3), maxPixels = 2048, quality = 80)
        assertEquals(40 to 20, upsideDown.width to upsideDown.height)
        assertTrue(!isRed(upsideDown, 5, 10) && isRed(upsideDown, 35, 10), "turned half round, its left side is on the right")
    }

    /**
     * record/record-screen-layout, Photo at the summit: a photo taken while recording is kept as compressed here, so whatever the camera
     * wrote about where it was taken (EXIF, its GPS tags) is gone; only the device's map knows where.
     */
    @Test
    fun aCompressedPhotoCarriesNoLocation() = runTest {
        val jpeg = requireNotNull(Surface.makeRasterN32Premul(64, 48).makeImageSnapshot().encodeToData(EncodedImageFormat.JPEG)).bytes
        val exif = "Exif\u0000\u0000GPSLatitude 45.5 GPSLongitude 7.2".encodeToByteArray()
        val length = exif.size + 2
        val app1 = byteArrayOf(0xFF.toByte(), 0xE1.toByte(), (length shr 8).toByte(), length.toByte()) + exif
        val tagged = jpeg.copyOfRange(0, 2) + app1 + jpeg.copyOfRange(2, jpeg.size)
        assertTrue(tagged.decodeToString().contains("GPSLatitude"), "the camera's photo says where it was taken")

        val photo = compressPhoto(tagged)

        val text = photo.bytes.decodeToString()
        assertTrue("Exif" !in text && "GPS" !in text, "the kept photo says nothing of where")
    }
}
