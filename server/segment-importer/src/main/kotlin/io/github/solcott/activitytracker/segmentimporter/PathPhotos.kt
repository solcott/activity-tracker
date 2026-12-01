package io.github.solcott.activitytracker.segmentimporter

import com.drew.imaging.ImageMetadataReader
import com.drew.metadata.exif.ExifIFD0Directory
import io.github.solcott.activitytracker.atproto.crypto.base32
import io.github.solcott.activitytracker.lexicon.app.OfficialPhoto
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.isSuccess
import io.ktor.utils.io.readBuffer
import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.readByteArray

/** A path's photo as `publish-paths` hosts it (segments/path-media): a metadata-free JPEG, its size in pixels and its blob CID. */
internal class EncodedPhoto(val bytes: ByteArray, val width: Int, val height: Int) {
    /** The CID a PDS gives these bytes as a blob: CIDv1, raw codec, sha2-256, base32 with the `b` prefix. */
    val cid: String = "b" + (byteArrayOf(0x01, 0x55, 0x12, 0x20) + MessageDigest.getInstance("SHA-256").digest(bytes)).base32()
}

/** What fetching a path's photo gave: the [EncodedPhoto], or why there is none. */
internal sealed interface PhotoFetch {
    data class Got(val photo: EncodedPhoto) : PhotoFetch

    data class Failed(val reason: String) : PhotoFetch
}

/**
 * Downloads a path's photo from the URL its dataset publishes and re-encodes it ([PhotoEncoder]), each URL once per run, so a feature's
 * photo shared by several paths is fetched once. Only http(s), at most [MAX_DOWNLOAD] bytes, within [timeout].
 */
internal class PathPhotos(
    private val http: HttpClient,
    private val timeout: Duration = 20.seconds,
    /** Where downloads run, so the timeout runs on the wall clock even under a test's virtual time. */
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {
    private val fetched = mutableMapOf<String, PhotoFetch>()

    suspend fun fetch(url: String): PhotoFetch = fetched.getOrPut(url) { download(url) }

    @Suppress("ReturnCount") // A URL that isn't http(s), and a download that fails.
    private suspend fun download(url: String): PhotoFetch {
        if (!url.startsWith("https://", ignoreCase = true) && !url.startsWith("http://", ignoreCase = true)) {
            return PhotoFetch.Failed("not an http(s) URL")
        }
        val bytes: Any? =
            try {
                withContext(io) {
                    withTimeoutOrNull(timeout) {
                        val response = http.get(url)
                        if (!response.status.isSuccess()) PhotoFetch.Failed("HTTP ${response.status.value}")
                        else response.bodyAsChannel().readBuffer(MAX_DOWNLOAD + 1).readByteArray()
                    } ?: PhotoFetch.Failed("timed out after $timeout")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) { // Any failure to download is reported, never fatal.
                return PhotoFetch.Failed(e.message ?: e::class.simpleName.orEmpty())
            }
        return when {
            bytes is PhotoFetch -> bytes
            bytes !is ByteArray -> PhotoFetch.Failed("no body")
            bytes.size > MAX_DOWNLOAD -> PhotoFetch.Failed("larger than ${MAX_DOWNLOAD / BYTES_PER_MB} MB")
            else -> PhotoEncoder.encode(bytes)?.let(PhotoFetch::Got) ?: PhotoFetch.Failed("not an image")
        }
    }

    companion object {
        /** The largest source photo downloaded, in bytes. */
        const val MAX_DOWNLOAD = 20L * 1024 * 1024
        private const val BYTES_PER_MB = 1024 * 1024
    }
}

/**
 * Re-encodes a photo for a path record (segments/path-media): its EXIF orientation applied, scaled to at most [OfficialPhoto.MAX_SIDE] px
 * on its long side, drawn onto a fresh RGB image (so no EXIF, GPS or colour profile survives) and written as JPEG at the highest of
 * [QUALITIES] that fits [OfficialPhoto.MAX_BYTES]. The same bytes in always give the same bytes out.
 */
internal object PhotoEncoder {
    private val QUALITIES = listOf(0.85f, 0.75f, 0.65f, 0.6f)

    /** [bytes] re-encoded; null when they aren't an image ImageIO reads, or don't fit even at the lowest quality. */
    fun encode(bytes: ByteArray): EncodedPhoto? {
        val image = runCatching { ImageIO.read(ByteArrayInputStream(bytes)) }.getOrNull() ?: return null
        val oriented = oriented(image, orientationOf(bytes))
        val scale = minOf(1.0, OfficialPhoto.MAX_SIDE.toDouble() / max(oriented.width, oriented.height))
        val width = max(1, (oriented.width * scale).roundToInt())
        val height = max(1, (oriented.height * scale).roundToInt())
        val rgb = BufferedImage(width, height, BufferedImage.TYPE_INT_RGB)
        rgb.createGraphics().apply {
            setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
            color = Color.WHITE
            fillRect(0, 0, width, height)
            drawImage(oriented, 0, 0, width, height, null)
            dispose()
        }
        return QUALITIES.firstNotNullOfOrNull { quality ->
            jpeg(rgb, quality).takeIf { it.size <= OfficialPhoto.MAX_BYTES }?.let { EncodedPhoto(it, width, height) }
        }
    }

    private fun jpeg(image: BufferedImage, quality: Float): ByteArray {
        val writer = ImageIO.getImageWritersByFormatName("jpeg").next()
        val out = ByteArrayOutputStream()
        ImageIO.createImageOutputStream(out).use { stream ->
            writer.output = stream
            val param =
                writer.defaultWriteParam.apply {
                    compressionMode = ImageWriteParam.MODE_EXPLICIT
                    compressionQuality = quality
                }
            writer.write(null, IIOImage(image, null, null), param)
            writer.dispose()
        }
        return out.toByteArray()
    }

    /** The photo's EXIF orientation, 1 to 8; 1 (as stored) when it has none or it can't be read. */
    private fun orientationOf(bytes: ByteArray): Int =
        runCatching {
            ImageMetadataReader.readMetadata(ByteArrayInputStream(bytes))
                .getFirstDirectoryOfType(ExifIFD0Directory::class.java)
                ?.takeIf { it.containsTag(ExifIFD0Directory.TAG_ORIENTATION) }
                ?.getInt(ExifIFD0Directory.TAG_ORIENTATION)
        }
            .getOrNull()
            ?.takeIf { it in 1..ORIENTATIONS } ?: 1

    /** [image] turned upright for EXIF [orientation]: mirrored and rotated as that value says. */
    @Suppress("MagicNumber") // The EXIF orientation values.
    private fun oriented(image: BufferedImage, orientation: Int): BufferedImage {
        if (orientation == 1) return image
        val w = image.width.toDouble()
        val h = image.height.toDouble()
        val swap = orientation >= 5
        val transform =
            AffineTransform().apply {
                when (orientation) {
                    2 -> {
                        translate(w, 0.0)
                        scale(-1.0, 1.0)
                    }
                    3 -> {
                        translate(w, h)
                        rotate(Math.PI)
                    }
                    4 -> {
                        translate(0.0, h)
                        scale(1.0, -1.0)
                    }
                    5 -> {
                        rotate(Math.PI / 2)
                        scale(1.0, -1.0)
                    }
                    6 -> {
                        translate(h, 0.0)
                        rotate(Math.PI / 2)
                    }
                    7 -> {
                        translate(h, w)
                        rotate(3 * Math.PI / 2)
                        scale(1.0, -1.0)
                    }
                    8 -> {
                        translate(0.0, w)
                        rotate(3 * Math.PI / 2)
                    }
                }
            }
        val out =
            BufferedImage(if (swap) image.height else image.width, if (swap) image.width else image.height, BufferedImage.TYPE_INT_RGB)
        out.createGraphics().apply {
            color = Color.WHITE
            fillRect(0, 0, out.width, out.height)
            drawImage(image, transform, null)
            dispose()
        }
        return out
    }

    private const val ORIENTATIONS = 8
}
