package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.PhotoThumbnails
import io.github.solcott.activitytracker.appview.api.PublicBlobs
import io.github.solcott.activitytracker.appview.api.PublicThumbnails
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.assertEquals

/** A 400 by 300 JPEG, what [testThumbnails]' PDS answers for any public image. */
val TEST_PHOTO_JPEG: ByteArray =
    ByteArrayOutputStream().also { ImageIO.write(BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB), "jpeg", it) }.toByteArray()

/** Thumbnails over a PDS that answers [TEST_PHOTO_JPEG] for every public image, for route tests that ask with a `size`. */
fun testThumbnails(): PublicThumbnails = PublicThumbnails(PhotoThumbnails(), PublicBlobs { _, _ -> TEST_PHOTO_JPEG })

/** [path] asking for the 160 pixel thumbnail (feed/photo-thumbnails). */
fun sized(path: String): String = path + (if ('?' in path) "&" else "?") + "size=160"

/**
 * Asks for [path]'s thumbnail with a client that follows no redirects and checks it's admitted exactly as the full image: refused (`404`)
 * when [admitted] is false, else served (`200`, resized or the full image when it can't be).
 */
suspend fun HttpClient.assertThumbnail(path: String, admitted: Boolean, message: String = path) {
    val response = get(sized(path))
    assertEquals(if (admitted) HttpStatusCode.OK else HttpStatusCode.NotFound, response.status, "the thumbnail of $message")
    if (!admitted) assertEquals(null, response.headers[HttpHeaders.Location], "nothing redirected for $message")
}
