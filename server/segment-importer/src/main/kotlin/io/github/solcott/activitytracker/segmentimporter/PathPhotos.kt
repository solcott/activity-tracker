package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.atproto.crypto.base32
import io.github.solcott.activitytracker.lexicon.app.MAX_SIDE
import io.github.solcott.activitytracker.lexicon.app.OfficialPhoto
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsChannel
import io.ktor.http.isSuccess
import io.ktor.utils.io.readBuffer
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import kotlin.math.max
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.readByteArray
import net.coobird.thumbnailator.Thumbnails
import net.coobird.thumbnailator.filters.ImageFilter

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
 * Re-encodes a photo for a path record (segments/path-media) with Thumbnailator: its EXIF orientation applied, scaled down to at most
 * [OfficialPhoto.MAX_SIDE] px on its long side (never up), drawn over white onto a fresh RGB image (so no EXIF, GPS or colour profile
 * survives, and transparency isn't black) and written as JPEG at the highest of [QUALITIES] that fits [OfficialPhoto.MAX_IMAGE_SIZE]. The
 * same bytes in always give the same bytes out.
 */
internal object PhotoEncoder {
    private val QUALITIES = listOf(0.85f, 0.75f, 0.65f, 0.6f)

    /** [bytes] re-encoded; null when they aren't an image ImageIO reads, or don't fit even at the lowest quality. */
    fun encode(bytes: ByteArray): EncodedPhoto? {
        val oriented =
            runCatching { Thumbnails.of(ByteArrayInputStream(bytes)).scale(1.0).useExifOrientation(true).asBufferedImage() }.getOrNull()
                ?: return null
        val longSide = max(oriented.width, oriented.height)
        val sized =
            Thumbnails.of(oriented)
                .apply { if (longSide > OfficialPhoto.MAX_SIDE) size(OfficialPhoto.MAX_SIDE, OfficialPhoto.MAX_SIDE) else scale(1.0) }
                .imageType(BufferedImage.TYPE_INT_ARGB)
                .addFilter(OverWhite)
                .asBufferedImage()
        return QUALITIES.firstNotNullOfOrNull { quality ->
            jpeg(sized, quality).takeIf { it.size <= OfficialPhoto.MAX_IMAGE_SIZE }?.let { EncodedPhoto(it, sized.width, sized.height) }
        }
    }

    private fun jpeg(image: BufferedImage, quality: Float): ByteArray =
        ByteArrayOutputStream()
            .also { out -> Thumbnails.of(image).scale(1.0).outputFormat("jpg").outputQuality(quality).toOutputStream(out) }
            .toByteArray()

    /** The image drawn over white onto a new RGB image, so a transparent part is white and no metadata comes along. */
    private object OverWhite : ImageFilter {
        override fun apply(img: BufferedImage): BufferedImage {
            val out = BufferedImage(img.width, img.height, BufferedImage.TYPE_INT_RGB)
            out.createGraphics().apply {
                color = Color.WHITE
                fillRect(0, 0, img.width, img.height)
                drawImage(img, 0, 0, null)
                dispose()
            }
            return out
        }
    }
}
