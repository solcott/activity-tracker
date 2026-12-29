package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.PhotoThumbnails
import io.github.solcott.activitytracker.appview.api.Resize
import io.github.solcott.activitytracker.appview.api.resize
import io.github.solcott.activitytracker.lexicon.ImageSizes
import io.ktor.http.ContentType
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield

/** Resizing and its cache (feed/photo-thumbnails). */
class PhotoThumbnailsTest {
    private fun fixture(name: String): ByteArray =
        checkNotNull(javaClass.getResourceAsStream("/thumbnails/$name")) { "missing fixture $name" }.use { it.readBytes() }

    private fun decode(bytes: ByteArray): BufferedImage = checkNotNull(ImageIO.read(ByteArrayInputStream(bytes)))

    private fun jpeg(width: Int, height: Int, color: Color = Color.GRAY): ByteArray {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        image.createGraphics().apply {
            this.color = color
            fillRect(0, 0, width, height)
            dispose()
        }
        return ByteArrayOutputStream().also { ImageIO.write(image, "jpeg", it) }.toByteArray()
    }

    @Test
    fun sizesSnapUpToABucket() {
        assertEquals(160, ImageSizes.parse("1"))
        assertEquals(480, ImageSizes.parse("420"))
        assertEquals(480, ImageSizes.parse("480"))
        assertEquals(1080, ImageSizes.parse("5000"))
        assertNull(ImageSizes.parse("0"))
        assertNull(ImageSizes.parse("-3"))
        assertNull(ImageSizes.parse("large"))
        assertNull(ImageSizes.parse(null))
    }

    @Test
    fun aWebpPhotoIsScaledToTheBucketsShorterEdgeAsJpeg() {
        val resized = assertIs<Resize.Resized>(resize(fixture("photo-400x300.webp"), 160))
        assertEquals(ContentType.Image.JPEG, resized.contentType)
        val image = decode(resized.bytes)
        assertEquals(213 to 160, image.width to image.height)
    }

    @Test
    fun aLargeJpegIsScaledToEachBucket() {
        val photo = jpeg(2048, 1536)
        for (bucket in ImageSizes.BUCKETS) {
            val resized = assertIs<Resize.Resized>(resize(photo, bucket))
            val image = decode(resized.bytes)
            assertEquals(bucket, minOf(image.width, image.height), "bucket $bucket")
            assertEquals(4.0 / 3, image.width.toDouble() / image.height, 0.01)
        }
    }

    @Test
    fun aPortraitPhotoKeepsItsShape() {
        val image = decode(assertIs<Resize.Resized>(resize(jpeg(1000, 2000), 320)).bytes)
        assertEquals(320 to 640, image.width to image.height)
    }

    @Test
    fun aPhotoIsNeverScaledUp() {
        assertSame(Resize.Unchanged, resize(fixture("photo-400x300.webp"), 320))
        assertSame(Resize.Unchanged, resize(jpeg(300, 300), 320))
    }

    @Test
    fun theResultCarriesNoMetadata() {
        val bytes = assertIs<Resize.Resized>(resize(jpeg(800, 600), 160)).bytes
        assertFalse(String(bytes, Charsets.ISO_8859_1).contains("Exif"))
    }

    @Test
    fun aTransparentImageStaysTransparentAsPng() {
        val resized = assertIs<Resize.Resized>(resize(fixture("alpha-300x300.webp"), 160))
        assertEquals(ContentType.Image.PNG, resized.contentType)
        val image = decode(resized.bytes)
        assertTrue(image.colorModel.hasAlpha())
        assertEquals(0, image.getRGB(0, 0) ushr 24, "the corner, outside the circle, is clear")
    }

    @Test
    fun anAnimatedImageGivesItsFirstFrame() {
        val image = decode(assertIs<Resize.Resized>(resize(fixture("animated-400x300.webp"), 160)).bytes)
        val color = Color(image.getRGB(image.width / 2, image.height / 2))
        assertTrue(color.red > 200 && color.blue < 80, "orange, the first frame, not purple: $color")
    }

    @Test
    fun anImageTooLargeToDecodeIsRefused() {
        assertEquals("too-large", assertIs<Resize.Refused>(resize(fixture("huge-8000x6000.png"), 160)).reason, "48 megapixels")
        val wide = BufferedImage(9000, 10, BufferedImage.TYPE_BYTE_BINARY)
        val bytes = ByteArrayOutputStream().also { ImageIO.write(wide, "png", it) }.toByteArray()
        assertEquals("too-large", assertIs<Resize.Refused>(resize(bytes, 160)).reason, "an edge over 8192 px")
    }

    @Test
    fun bytesThatArentAnImageAreRefused() {
        assertEquals("undecodable", assertIs<Resize.Refused>(resize("<script>".encodeToByteArray(), 160)).reason)
    }

    @Test
    fun manyRequestsForOneImageShareOneResize(): Unit = runBlocking {
        val thumbnails = PhotoThumbnails()
        val fetches = AtomicInteger()
        val photo = jpeg(800, 600)
        val results =
            (1..50)
                .map {
                    async {
                        thumbnails.thumbnail("did:plc:alice", "bafyphoto", 160) {
                            fetches.incrementAndGet()
                            delay(50.milliseconds)
                            photo
                        }
                    }
                }
                .awaitAll()
        assertEquals(1, fetches.get())
        assertTrue(results.all { it != null && decode(it.bytes).height == 160 })
        // Cached: no fetch for the next request.
        assertNotNull(thumbnails.thumbnail("did:plc:alice", "bafyphoto", 160) { error("fetched again") })
    }

    @Test
    fun aResizeOutlivesTheRequestThatStartedIt(): Unit = runBlocking {
        val thumbnails = PhotoThumbnails()
        val gate = CompletableDeferred<Unit>()
        val source: suspend () -> ByteArray? = {
            gate.await()
            jpeg(800, 600)
        }
        val first = async(start = CoroutineStart.UNDISPATCHED) { thumbnails.thumbnail("did:plc:alice", "bafyphoto", 160, source) }
        val second =
            async(start = CoroutineStart.UNDISPATCHED) {
                thumbnails.thumbnail("did:plc:alice", "bafyphoto", 160) { error("fetched again") }
            }
        yield()
        first.cancelAndJoin()
        gate.complete(Unit)
        assertNotNull(second.await())
    }

    @Test
    fun aResizeThatThrowsGivesEveryWaiterNothingAndIsTriedAgain(): Unit = runBlocking {
        val failures = mutableListOf<String>()
        val gate = CompletableDeferred<Unit>()
        var broken = true
        val thumbnails =
            PhotoThumbnails(
                permits = 1,
                failures = { failures += it },
                scale = { bytes, bucket -> if (broken) error("can't scale") else resize(bytes, bucket) },
            )
        val source: suspend () -> ByteArray? = {
            gate.await()
            jpeg(800, 600)
        }
        val waiting =
            (1..3).map { async(start = CoroutineStart.UNDISPATCHED) { thumbnails.thumbnail("did:plc:alice", "bafyphoto", 160, source) } }
        gate.complete(Unit)
        assertEquals(listOf(null, null, null), waiting.awaitAll())
        assertEquals(listOf(PhotoThumbnails.ERROR), failures)
        assertEquals(1, thumbnails.resizing.availablePermits)

        broken = false
        assertNotNull(thumbnails.thumbnail("did:plc:alice", "bafyphoto", 160, source))
    }

    @Test
    fun aResizeThatCantStartInTimeGivesUp(): Unit = runBlocking {
        val failures = mutableListOf<String>()
        val thumbnails = PhotoThumbnails(permits = 1, wait = 50.milliseconds, failures = { failures += it })
        thumbnails.resizing.acquire()
        assertNull(thumbnails.thumbnail("did:plc:alice", "bafyphoto", 160) { jpeg(800, 600) })
        assertEquals(listOf(PhotoThumbnails.BUSY), failures)
        thumbnails.resizing.release()
        assertNotNull(thumbnails.thumbnail("did:plc:alice", "bafyphoto", 160) { jpeg(800, 600) }, "not remembered as a failure")
    }

    @Test
    fun noBytesMeansNoThumbnail(): Unit = runBlocking {
        val failures = mutableListOf<String>()
        val thumbnails = PhotoThumbnails(failures = { failures += it })
        assertNull(thumbnails.thumbnail("did:plc:alice", "bafyphoto", 160) { null })
        assertEquals(listOf(PhotoThumbnails.FETCH), failures)
    }
}
