package io.github.solcott.activitytracker.segmentimporter

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** A path's photo re-hosted (segments/path-media, "A path's photo is hosted by the importer"). */
class PathPhotosTest {
    @Test
    fun draperPhoto() {
        val photo = PhotoEncoder.encode(withExif(jpeg(4032, 3024), orientation = 1))!!
        assertEquals(2000 to 1500, photo.width to photo.height)
        val decoded = ImageIO.read(ByteArrayInputStream(photo.bytes))
        assertEquals(2000 to 1500, decoded.width to decoded.height)
        assertTrue(photo.bytes.size <= 2_000_000)
        assertNoMetadata(photo.bytes)
    }

    @Test
    fun orientationIsAppliedBeforeMetadataGoes() {
        // A sideways phone photo: stored 400x300, its EXIF says to turn it a quarter clockwise.
        val photo = PhotoEncoder.encode(withExif(jpeg(400, 300), orientation = 6))!!
        assertEquals(300 to 400, photo.width to photo.height)
        val image = ImageIO.read(ByteArrayInputStream(photo.bytes))
        // The stored image's left half is red: turned clockwise, red is on top.
        assertTrue(Color(image.getRGB(150, 20)).red > 200, "red on top")
        assertTrue(Color(image.getRGB(150, 380)).blue > 200, "blue at the bottom")
        assertNoMetadata(photo.bytes)
    }

    @Test
    fun theSameBytesGiveTheSameBlob() {
        val source = jpeg(800, 600)
        val a = PhotoEncoder.encode(source)!!
        val b = PhotoEncoder.encode(source)!!
        assertContentEquals(a.bytes, b.bytes)
        assertEquals(a.cid, b.cid)
        assertTrue(a.cid.startsWith("bafkrei"), a.cid)
    }

    @Test
    fun notAnImage() {
        assertNull(PhotoEncoder.encode("<html><body>Not found</body></html>".toByteArray()))
    }

    @Test
    fun fetchReportsWhatWentWrong() = runTest {
        val image = jpeg(400, 300)
        var requests = 0
        val http =
            HttpClient(
                MockEngine { request ->
                    requests++
                    when (request.url.encodedPath) {
                        "/oak.jpg" -> respond(image, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "image/jpeg"))
                        "/page" -> respond("<html></html>", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "text/html"))
                        else -> respond("", HttpStatusCode.NotFound)
                    }
                },
            )
        val photos = PathPhotos(http)
        assertIs<PhotoFetch.Got>(photos.fetch("https://gisdata.example/oak.jpg"))
        assertIs<PhotoFetch.Got>(photos.fetch("https://gisdata.example/oak.jpg"))
        assertEquals(1, requests, "each URL fetched once a run")
        assertEquals(PhotoFetch.Failed("HTTP 404"), photos.fetch("https://gisdata.example/gone.jpg"))
        assertEquals(PhotoFetch.Failed("not an image"), photos.fetch("https://gisdata.example/page"))
        assertEquals(PhotoFetch.Failed("not an http(s) URL"), photos.fetch("file:///etc/passwd"))
    }

    private fun assertNoMetadata(bytes: ByteArray) {
        val text = String(bytes, Charsets.ISO_8859_1)
        assertTrue("Exif" !in text, "no EXIF segment")
        assertTrue(bytes.indices.none { bytes[it] == 0xFF.toByte() && bytes.getOrNull(it + 1) == 0xE1.toByte() }, "no APP1")
    }
}

/** A [width] x [height] JPEG, its left half red and its right half blue. */
internal fun jpeg(width: Int, height: Int): ByteArray {
    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
    image.createGraphics().apply {
        color = Color.RED
        fillRect(0, 0, width / 2, height)
        color = Color.BLUE
        fillRect(width / 2, 0, width - width / 2, height)
        dispose()
    }
    return ByteArrayOutputStream().also { ImageIO.write(image, "jpeg", it) }.toByteArray()
}

/** [jpeg] with an EXIF segment holding [orientation] and a GPS latitude reference, as a phone writes. */
internal fun withExif(jpeg: ByteArray, orientation: Int): ByteArray {
    val gpsIfd = 8 + 2 + 12 * 2 + 4
    val tiff =
        ByteBuffer.allocate(gpsIfd + 2 + 12 + 4)
            .put("MM".toByteArray())
            .putShort(42)
            .putInt(8)
            // IFD0: Orientation, and a pointer to the GPS IFD.
            .putShort(2)
            .putShort(0x0112)
            .putShort(3)
            .putInt(1)
            .putShort(orientation.toShort())
            .putShort(0)
            .putShort(0x8825.toShort())
            .putShort(4)
            .putInt(1)
            .putInt(gpsIfd)
            .putInt(0)
            // GPS IFD: GPSLatitudeRef "N".
            .putShort(1)
            .putShort(0x0001)
            .putShort(2)
            .putInt(2)
            .put("N".toByteArray())
            .put(0)
            .putShort(0)
            .putInt(0)
            .array()
    val payload = "Exif".toByteArray() + byteArrayOf(0, 0) + tiff
    val length = payload.size + 2
    val app1 = byteArrayOf(0xFF.toByte(), 0xE1.toByte(), (length shr 8).toByte(), length.toByte()) + payload
    return jpeg.copyOfRange(0, 2) + app1 + jpeg.copyOfRange(2, jpeg.size)
}
