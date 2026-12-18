package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.PdsPublicBlobs
import io.github.solcott.activitytracker.lexicon.Did
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking

/** Public images fetched from the athlete's PDS to resize (feed/photo-thumbnails): only bytes the CID names. */
class PdsPublicBlobsTest {
    private val alice = Did("did:plc:alice")
    private val photo = "a photo".encodeToByteArray()
    private val cid = blobCid(photo)
    private val asked = mutableListOf<String>()

    private fun blobs(status: HttpStatusCode = HttpStatusCode.OK, body: ByteArray = photo, maxBytes: Int = 1024) =
        PdsPublicBlobs(
            HttpClient(
                MockEngine { request ->
                    asked += request.url.toString()
                    respond(body, status)
                },
            ),
            pds = { "https://pds.test" },
            maxBytes = maxBytes,
        )

    @Test
    fun theBlobTheCidNamesIsFetchedFromThePds(): Unit = runBlocking {
        assertContentEquals(photo, blobs().fetch(alice, cid))
        assertEquals(listOf("https://pds.test/xrpc/com.atproto.sync.getBlob?did=did%3Aplc%3Aalice&cid=$cid"), asked)
    }

    @Test
    fun bytesThatArentTheCidsAreRefused(): Unit = runBlocking {
        assertNull(blobs(body = "something else".encodeToByteArray()).fetch(alice, cid))
    }

    @Test
    fun aBlobOverTheLimitIsRefused(): Unit = runBlocking {
        assertNull(blobs(maxBytes = 3).fetch(alice, cid))
    }

    @Test
    fun aPdsThatFailsGivesNothing(): Unit = runBlocking {
        assertNull(blobs(status = HttpStatusCode.NotFound).fetch(alice, cid))
    }
}
