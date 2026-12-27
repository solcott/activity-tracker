package io.github.solcott.activitytracker.data.activity

import co.touchlab.kermit.ExperimentalKermitApi
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.TestLogWriter
import co.touchlab.kermit.loggerConfigInit
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

/** feed/bluesky-cross-post: the post's card is the activity's signed-out preview, and nothing more. */
class LinkCardsTest {
    private val link = "https://appview.test/profile/did:plc:alice/activity/3kabc"
    private val png = byteArrayOf(1, 2, 3)

    @OptIn(ExperimentalKermitApi::class)
    private fun cards(network: MockRequestHandler) =
        LinkCards(HttpClient(MockEngine(network)) { expectSuccess = false }, Logger(loggerConfigInit(TestLogWriter(Severity.Verbose))))

    /** The head `PreviewPage` writes, with [type] and its texts escaped as it escapes them. */
    private fun page(type: String = "article") =
        """
        <!DOCTYPE html>
        <html lang="en">
        <head>
        <meta charset="utf-8">
        <title>Morning &amp; ride</title>
        <meta name="description" content="Ignored: og:description wins">
        <meta property="og:site_name" content="Activity Tracker">
        <meta property="og:type" content="$type">
        <meta property="og:title" content="Morning &amp; ride">
        <meta property="og:description" content="Alice&#39;s 42.0 km &quot;ride&quot; &lt;3">
        <meta property="og:image" content="https://appview.test/preview/activity/did:plc:alice/3kabc.png">
        <meta name="twitter:title" content="Not this one">
        </head>
        <body><h1>Morning &amp; ride</h1></body>
        </html>
        """
            .trimIndent()

    private val html = headersOf(HttpHeaders.ContentType, "text/html; charset=utf-8")
    private val image = headersOf(HttpHeaders.ContentType, "image/png")

    @Test
    fun readsTheTitleDescriptionAndImage() = runTest {
        val card =
            cards { request ->
                    when (request.url.encodedPath) {
                        "/profile/did:plc:alice/activity/3kabc" -> respond(page(), headers = html)
                        else -> respond(png, headers = image)
                    }
                }
                .read(link)!!

        assertEquals(link, card.uri)
        assertEquals("Morning & ride", card.title)
        assertEquals("Alice's 42.0 km \"ride\" <3", card.description)
        assertEquals("image/png", card.image?.mimeType)
        assertContentEquals(png, card.image?.bytes)
    }

    @Test
    fun anImageThatFailsLeavesItOut() = runTest {
        val card =
            cards { request ->
                    if (request.url.encodedPath.endsWith(".png")) respondError(HttpStatusCode.NotFound) else respond(page(), headers = html)
                }
                .read(link)!!

        assertEquals("Morning & ride", card.title)
        assertNull(card.image)
    }

    @Test
    fun anImageThatIsNotAnImageOrTooLargeIsLeftOut() = runTest {
        val notImage =
            cards { request ->
                    if (request.url.encodedPath.endsWith(".png")) respond("<html>", headers = html) else respond(page(), headers = html)
                }
                .read(link)!!
        val tooLarge =
            cards { request ->
                    if (request.url.encodedPath.endsWith(".png")) respond(ByteArray(1_000_001), headers = image)
                    else respond(page(), headers = html)
                }
                .read(link)!!

        assertNull(notImage.image)
        assertNull(tooLarge.image)
    }

    @Test
    fun theSitesCardIsNoCard() = runTest {
        // What the preview answers for an activity it doesn't serve signed out: posting it would show the site, not the activity.
        assertNull(cards { respond(page(type = "website"), headers = html) }.read(link))
    }

    @Test
    fun aPreviewThatFailsIsNoCard() = runTest {
        assertNull(cards { respondError(HttpStatusCode.ServiceUnavailable) }.read(link))
        assertNull(cards { throw IOException("offline") }.read(link))
    }
}
