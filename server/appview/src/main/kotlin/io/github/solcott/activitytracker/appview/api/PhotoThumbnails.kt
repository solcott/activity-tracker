package io.github.solcott.activitytracker.appview.api

import com.github.benmanes.caffeine.cache.Caffeine
import io.github.solcott.activitytracker.appview.getOrFetchNullable
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.http.ContentType
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageReader
import javax.imageio.ImageWriteParam
import javax.imageio.stream.MemoryCacheImageInputStream
import javax.imageio.stream.MemoryCacheImageOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withTimeoutOrNull
import net.coobird.thumbnailator.Thumbnails
import org.slf4j.LoggerFactory

/** A public blob from the athlete's PDS, checked against its CID; null when it can't be had or isn't the blob the CID names. */
fun interface PublicBlobs {
    suspend fun fetch(did: Did, cid: String): ByteArray?
}

/**
 * [PublicBlobs] through `com.atproto.sync.getBlob` on the athlete's PDS, fetched with [http] (the guarded client: the PDS is a host from a
 * DID document). The PDS is untrusted, so only bytes matching the CID are returned, and none over [maxBytes].
 */
class PdsPublicBlobs(private val http: HttpClient, private val pds: PdsLookup, private val maxBytes: Int = MAX_BYTES) : PublicBlobs {
    override suspend fun fetch(did: Did, cid: String): ByteArray? =
        http.pdsBlob(pds, did, cid, maxBytes)?.takeIf { it.size <= maxBytes && blobMatchesCid(Cid(cid), it) }

    private companion object {
        /** As `MemberSpaceBlobs`: above the largest photo the lexicons allow. */
        const val MAX_BYTES = 16 * 1024 * 1024
    }
}

/** An image resized for a `size` (feed/photo-thumbnails): its bytes and what they are. */
class Thumbnail(val bytes: ByteArray, val contentType: ContentType)

/**
 * Photos and avatars resized to an [ImageSizes][io.github.solcott.activitytracker.lexicon.ImageSizes] bucket (feed/photo-thumbnails).
 * Callers decide who may see an image before asking: nothing here checks access, and a cached result is read only after the route's check
 * passed. Results are kept in memory only, up to [cacheBytes], keyed by the image's DID, CID and bucket (content-addressed, so never
 * stale), and never written to disk: ImageIO's streams here are memory-backed. One resize per key runs at a time, shared by every request
 * for it and finished even if the first one leaves ([getOrFetchNullable]), and at most [permits] run at once; one that can't start within
 * [wait] gives up. [failures] hears each reason a resize didn't happen, for the metrics.
 */
class PhotoThumbnails
internal constructor(
    cacheBytes: Long = DEFAULT_CACHE_BYTES,
    permits: Int = Runtime.getRuntime().availableProcessors(),
    private val wait: Duration = 5.seconds,
    private val failures: (reason: String) -> Unit = {},
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val scale: (bytes: ByteArray, bucket: Int) -> Resize = ::resize,
) {
    private data class Key(val did: String, val cid: String, val bucket: Int)

    private val log = LoggerFactory.getLogger(PhotoThumbnails::class.java)

    private val cache =
        Caffeine.newBuilder()
            .maximumWeight(cacheBytes)
            .weigher<Key, Resize> { _, result -> (result as? Resize.Resized)?.bytes?.size ?: 1 }
            .executor(Runnable::run)
            .buildAsync<Key, Resize>()

    internal val resizing = Semaphore(permits)

    /**
     * [did]'s image [cid] at [bucket], from [source] (the blob's bytes, already checked against the CID) when it isn't cached. Null when
     * the image isn't to be resized (already that small, too large or not decodable) or it couldn't be (no bytes, too busy, or scaling it
     * threw): the caller then answers as without a size.
     */
    suspend fun thumbnail(did: String, cid: String, bucket: Int, source: suspend () -> ByteArray?): Thumbnail? {
        // Undecodable, too large and already small are facts about the content, so they're kept like a result; a null load (no bytes, too
        // busy, an error) is not, and the next request tries again.
        val result = cache.getOrFetchNullable(Key(did, cid, bucket)) { load(it, source) }
        return (result as? Resize.Resized)?.let { Thumbnail(it.bytes, it.contentType) }
    }

    private suspend fun load(key: Key, source: suspend () -> ByteArray?): Resize? {
        val bytes = runSuspendCatching { source() }.getOrNull()
        if (bytes == null) {
            failures(FETCH)
            return null
        }
        // The wait can run out, or the load be cancelled, just after the permit was taken, so what says it's held is this flag and not
        // withTimeoutOrNull's answer.
        var held = false
        return try {
            withTimeoutOrNull(wait) {
                resizing.acquire()
                held = true
            }
            if (held) {
                // Every request sharing this load would get what it throws, so a scaling that throws is a failure like the others.
                runSuspendCatching { runInterruptible(dispatcher) { scale(bytes, key.bucket) } }
                    .onSuccess { if (it is Resize.Refused) failures(it.reason) }
                    .onFailure {
                        log.warn("Couldn't resize {} of {}", key.cid, key.did, it)
                        failures(ERROR)
                    }
                    .getOrNull()
            } else {
                failures(BUSY)
                null
            }
        } finally {
            if (held) resizing.release()
        }
    }

    companion object {
        const val DEFAULT_CACHE_BYTES = 64L * 1024 * 1024
        const val FETCH = "fetch"
        const val BUSY = "busy"

        /** The scaling threw. It isn't kept, so the next request tries again. */
        const val ERROR = "error"
    }
}

/** What [resize] made of an image. */
internal sealed interface Resize {
    class Resized(val bytes: ByteArray, val contentType: ContentType, val width: Int, val height: Int) : Resize

    /** Its shorter edge is already at or below the bucket. */
    data object Unchanged : Resize

    /** Not resized, for [reason]: `undecodable`, `too-large` or `encode`. */
    class Refused(val reason: String) : Resize
}

/** The most pixels an image may have to be decoded, so a small file can't claim a huge canvas. */
internal const val MAX_PIXELS = 40_000_000L

/** The longest edge an image may have to be decoded. */
internal const val MAX_EDGE = 8192

private const val JPEG_QUALITY = 0.8f

/**
 * [bytes] scaled so the shorter edge is [bucket], keeping its shape, re-encoded with no metadata: JPEG, or PNG when it has transparent
 * pixels. Only the first frame is read; the size is read from the header first, and a large image is decoded subsampled so it's never held
 * at full size when a small one is wanted.
 */
internal fun resize(bytes: ByteArray, bucket: Int): Resize {
    val decoded = decode(bytes, bucket)
    val image = decoded.image ?: return decoded.outcome
    val scale = bucket.toDouble() / min(image.width, image.height)
    val width = max(1, (image.width * scale).roundToInt())
    val height = max(1, (image.height * scale).roundToInt())
    val transparent = image.colorModel.hasAlpha() && hasTransparentPixel(image)
    val scaled =
        Thumbnails.of(image)
            .forceSize(width, height)
            .imageType(if (transparent) BufferedImage.TYPE_INT_ARGB else BufferedImage.TYPE_INT_RGB)
            .asBufferedImage()
    val encoded = runCatching { encode(scaled, if (transparent) "png" else "jpeg") }.getOrNull()
    return if (encoded == null) {
        Resize.Refused(ENCODE)
    } else {
        Resize.Resized(encoded, if (transparent) ContentType.Image.PNG else ContentType.Image.JPEG, width, height)
    }
}

/** What [decode] read: the image to scale, or else why there's none ([outcome]). */
private class Decoded(val image: BufferedImage?, val outcome: Resize)

/**
 * [bytes]' first frame, subsampled toward [bucket], or why it isn't to be scaled: its size is read from the header first, so an image too
 * large or already small is never decoded.
 */
private fun decode(bytes: ByteArray, bucket: Int): Decoded =
    MemoryCacheImageInputStream(ByteArrayInputStream(bytes)).use { input ->
        val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull()
        if (reader == null) {
            UNREADABLE
        } else {
            try {
                reader.setInput(input, true, true)
                read(reader, bucket)
            } finally {
                reader.dispose()
            }
        }
    }

private val UNREADABLE = Decoded(null, Resize.Refused(UNDECODABLE))

/** [reader]'s first frame for [decode], once its header says it's to be scaled. */
private fun read(reader: ImageReader, bucket: Int): Decoded {
    val width = runCatching { reader.getWidth(0) }.getOrDefault(0)
    val height = runCatching { reader.getHeight(0) }.getOrDefault(0)
    // Subsample by whole steps while at least twice the bucket stays, so the scaling after still filters what's left.
    val step = min(width, height) / (bucket * 2)
    return when {
        width <= 0 || height <= 0 -> UNREADABLE
        width > MAX_EDGE || height > MAX_EDGE || width.toLong() * height > MAX_PIXELS -> Decoded(null, Resize.Refused(TOO_LARGE))
        min(width, height) <= bucket -> Decoded(null, Resize.Unchanged)
        else -> {
            val param = reader.defaultReadParam.apply { if (step >= 2) setSourceSubsampling(step, step, 0, 0) }
            runCatching { reader.read(0, param) }.getOrNull()?.let { Decoded(it, Resize.Unchanged) } ?: UNREADABLE
        }
    }
}

private fun hasTransparentPixel(image: BufferedImage): Boolean {
    val row = IntArray(image.width)
    for (y in 0 until image.height) {
        image.getRGB(0, y, image.width, 1, row, 0, image.width)
        if (row.any { it ushr ALPHA_SHIFT != OPAQUE }) return true
    }
    return false
}

private const val ALPHA_SHIFT = 24
private const val OPAQUE = 0xFF

/** [image] as [format], written through a memory-backed stream (never ImageIO's file cache) with no metadata. */
private fun encode(image: BufferedImage, format: String): ByteArray {
    val writer = ImageIO.getImageWritersByFormatName(format).next()
    val out = ByteArrayOutputStream()
    try {
        MemoryCacheImageOutputStream(out).use { stream ->
            writer.output = stream
            val param =
                writer.defaultWriteParam.apply {
                    if (format == "jpeg") {
                        compressionMode = ImageWriteParam.MODE_EXPLICIT
                        compressionQuality = JPEG_QUALITY
                    }
                }
            writer.write(null, IIOImage(image, null, null), param)
        }
    } finally {
        writer.dispose()
    }
    return out.toByteArray()
}

private const val UNDECODABLE = "undecodable"
private const val TOO_LARGE = "too-large"
private const val ENCODE = "encode"
