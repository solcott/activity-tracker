package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.PhotoThumbnails
import io.github.solcott.activitytracker.appview.api.PrivateMediaTokens
import io.github.solcott.activitytracker.appview.api.PublicBlobs
import io.github.solcott.activitytracker.appview.api.PublicThumbnails
import io.github.solcott.activitytracker.appview.api.SpaceBlobs
import io.github.solcott.activitytracker.appview.auth.ServiceAuthVerifier
import io.github.solcott.activitytracker.appview.db.DatabaseFactory
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.index.JetstreamEvent
import io.github.solcott.activitytracker.appview.labels.LabelStore
import io.github.solcott.activitytracker.atproto.xrpc.XrpcBytes
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.AthleteSpace
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.encodeURLParameter
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.h2.jdbcx.JdbcDataSource
import org.jetbrains.exposed.v1.jdbc.Database

/** The image routes' `size` (feed/photo-thumbnails): admitted exactly as the full image, cached no wider, falling back to it. */
class PhotoThumbnailRoutesTest {
    private val service = "did:web:localhost%3A8081"
    private val alice = "did:plc:alice"
    private val bob = "did:plc:bob"
    private val keys = listOf(alice, bob).associateWith { TestAccountKey() }

    private val db: Database =
        JdbcDataSource().run {
            setURL("jdbc:h2:mem:${UUID.randomUUID()};MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
            DatabaseFactory.migrate(this)
            Database.connect(this)
        }
    private val indexer = Indexer(db, handles = { did -> did.value.substringAfterLast(':') + ".test" })
    private val config = AppViewConfig.fromEnv(emptyMap())
    private val verifier = ServiceAuthVerifier(service, keys = { keys[it.value]?.multibase })
    private val labeler = "did:plc:labeler"

    /** A 400 by 300 photo. */
    private val photoBytes =
        ByteArrayOutputStream().also { ImageIO.write(BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB), "jpeg", it) }.toByteArray()
    private val photoCid = blobCid(photoBytes)

    /** What alice's PDS answers for her public photo and avatar: nothing while it's down. */
    private var pdsUp = true
    private val publicFetches = mutableListOf<String>()
    private val publicBlobs = PublicBlobs { did, cid ->
        publicFetches += cid
        photoBytes.takeIf { pdsUp && did.value == alice && cid == photoCid }
    }
    private val spaceBlobs = SpaceBlobs { _, repo, cid ->
        XrpcBytes(photoBytes, "image/jpeg").takeIf { repo.value == alice && cid == photoCid }
    }
    private val mediaClock = MutableClock(Instant.parse("2026-10-15T12:00:01Z"))

    private fun commit(did: String, collection: String, rkey: String, record: String?) = runBlocking {
        indexer.handle(
            JetstreamEvent.Commit(
                did = did,
                time = "2026-10-14T12:00:00.000000Z",
                operation = if (record == null) "delete" else "create",
                collection = collection,
                rkey = rkey,
                record = record?.let { AtJson.parseToJsonElement(it).jsonObject },
                cid = "bafy$rkey",
            ),
        )
    }

    private fun follow() = commit(bob, Nsid.GRAPH_FOLLOW, "3kfba", """{"subject":"$alice","createdAt":"2026-10-01T09:00:00Z"}""")

    private val withPhoto =
        """{"sport":"run","startedAt":"2026-10-01T07:00:00Z","elapsedTime":1800,"createdAt":"2026-10-01T07:31:00Z",""" +
            """"media":[{"${'$'}type":"${Nsid.FEED_ACTIVITY}#image","image":{"${'$'}type":"blob","ref":{"${'$'}link":"$photoCid"},""" +
            """"mimeType":"image/jpeg","size":${photoBytes.size}}}]}"""

    private fun uri(rkey: String) = "at://$alice/${Nsid.FEED_ACTIVITY}/$rkey"

    private fun postSpace(rkey: String, tier: String) = runBlocking {
        indexer.spaceWrite(
            SpaceUri.of(Did(alice), Nsid.SPACE_ATHLETE, tier),
            Nsid.FEED_ACTIVITY,
            rkey,
            "bafy$rkey",
            AtJson.parseToJsonElement(withPhoto).jsonObject,
        )
    }

    private fun takedown(subject: String) = runBlocking {
        LabelStore(db, labeler, null).apply(labeler, 1, listOf(testLabel(labeler, subject, "!takedown")))
    }

    private fun ApplicationTestBuilder.start(thumbnails: Boolean = true) {
        application {
            appView(
                config.copy(signingKey = TEST_SIGNING_KEY, labeler = AppViewConfig.Labeler(labeler, "http://labeler.test")),
                db,
                verifier,
                pds = { "http://pds.test" },
                spaceBlobs = spaceBlobs,
                mediaTokens = PrivateMediaTokens(TEST_SIGNING_KEY, mediaClock),
                thumbnails = if (thumbnails) PublicThumbnails(PhotoThumbnails(), publicBlobs) else null,
            )
        }
    }

    private val ApplicationTestBuilder.noRedirects
        get() = createClient { followRedirects = false }

    /** The photo URL bob's view of alice's activity gives him, signed for him when it isn't public. */
    private suspend fun ApplicationTestBuilder.bobsUrl(rkey: String): String {
        val response =
            client.get("/xrpc/${GetActivity.method.nsid}?uri=${uri(rkey).encodeURLParameter()}") {
                header(HttpHeaders.Authorization, "Bearer ${keys.getValue(bob).serviceJwt(bob, service, GetActivity.method.nsid)}")
            }
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        val media = AtJson.decodeFromString(GetActivity.method.output, response.bodyAsText()).activity.media!!.single()
        return (media as ActivityMediaView.Image).fullsize.removePrefix(config.publicUrl)
    }

    private fun String.sized(size: String) = this + (if ('?' in this) "&" else "?") + "size=$size"

    private suspend fun HttpResponse.size(): Pair<Int, Int> {
        val image = checkNotNull(ImageIO.read(ByteArrayInputStream(readRawBytes())))
        return image.width to image.height
    }

    @Test
    fun aPublicPhotoIsServedResized() = testApplication {
        start()
        commit(alice, Nsid.FEED_ACTIVITY, "3kpub", withPhoto)
        val response = noRedirects.get("/img/media/$alice/$photoCid?size=150")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(ContentType.Image.JPEG, response.contentType())
        assertEquals("public, max-age=86400", response.headers[HttpHeaders.CacheControl])
        assertEquals("nosniff", response.headers["X-Content-Type-Options"])
        assertEquals("default-src 'none'; sandbox", response.headers["Content-Security-Policy"])
        assertEquals(213 to 160, response.size())
        assertEquals(HttpStatusCode.Found, noRedirects.get("/img/media/$alice/$photoCid").status, "without a size, the redirect")
    }

    @Test
    fun aSizeThatIsntOneOrIsntSmallerIsAnsweredAsWithout() = testApplication {
        start()
        commit(alice, Nsid.FEED_ACTIVITY, "3kpub", withPhoto)
        assertEquals(HttpStatusCode.Found, noRedirects.get("/img/media/$alice/$photoCid?size=large").status)
        assertEquals(HttpStatusCode.Found, noRedirects.get("/img/media/$alice/$photoCid?size=0").status)
        assertEquals(HttpStatusCode.Found, noRedirects.get("/img/media/$alice/$photoCid?size=480").status, "300 px is already small")
    }

    @Test
    fun aPublicPhotoFallsBackToTheRedirectWhenThePdsIsDown() = testApplication {
        start()
        pdsUp = false
        commit(alice, Nsid.FEED_ACTIVITY, "3kpub", withPhoto)
        val response = noRedirects.get("/img/media/$alice/$photoCid?size=160")
        assertEquals(HttpStatusCode.Found, response.status)
        assertTrue(response.headers[HttpHeaders.Location]!!.contains("com.atproto.sync.getBlob"))
    }

    @Test
    fun anAppViewWithoutResizingIgnoresTheSize() = testApplication {
        start(thumbnails = false)
        commit(alice, Nsid.FEED_ACTIVITY, "3kpub", withPhoto)
        assertEquals(HttpStatusCode.Found, noRedirects.get("/img/media/$alice/$photoCid?size=160").status)
    }

    @Test
    fun aTakenDownPublicPhotoIsRefusedWithASizeToo() = testApplication {
        start()
        commit(alice, Nsid.FEED_ACTIVITY, "3kpub", withPhoto)
        assertEquals(HttpStatusCode.OK, noRedirects.get("/img/media/$alice/$photoCid?size=160").status)
        takedown(uri("3kpub"))
        assertEquals(HttpStatusCode.NotFound, noRedirects.get("/img/media/$alice/$photoCid?size=160").status, "cached, but refused first")
    }

    @Test
    fun anUnknownPhotoIsRefusedWithoutFetchingIt() = testApplication {
        start()
        assertEquals(HttpStatusCode.NotFound, noRedirects.get("/img/media/$alice/$photoCid?size=160").status)
        assertEquals(emptyList(), publicFetches)
    }

    @Test
    fun theCurrentAvatarIsServedResizedAndAFormerOneIsnt() = testApplication {
        start()
        val profile =
            """{"displayName":"Alice","avatar":{"${'$'}type":"blob","ref":{"${'$'}link":"$photoCid"},"mimeType":"image/jpeg","size":4}}"""
        commit(alice, Nsid.ACTOR_PROFILE, "self", profile)
        val response = noRedirects.get("/img/avatar/$alice/$photoCid?size=80")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(213 to 160, response.size())
        commit(alice, Nsid.ACTOR_PROFILE, "self", """{"displayName":"Alice"}""")
        assertEquals(HttpStatusCode.NotFound, noRedirects.get("/img/avatar/$alice/$photoCid?size=80").status)
    }

    @Test
    fun aFollowerGetsAFollowersPhotoResizedAndPrivate() = testApplication {
        start()
        follow()
        postSpace("3kpic", Visibility.FOLLOWERS)
        val url = bobsUrl("3kpic")
        mediaClock.now += 10.minutes
        val response = client.get(url.sized("160"))
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(ContentType.Image.JPEG, response.contentType())
        // Signed at 12:00:01, so it expires at 12:30:00; fetched 10 minutes later, it may be cached for the 19:59 left.
        assertEquals("private, max-age=${(19.minutes.inWholeSeconds + 59)}", response.headers[HttpHeaders.CacheControl])
        assertEquals("nosniff", response.headers["X-Content-Type-Options"])
        assertEquals(213 to 160, response.size())
        assertEquals(emptyList(), publicFetches, "never fetched from the public endpoint")
        val full = client.get(url)
        assertContentEquals(photoBytes, full.readRawBytes(), "without a size, the original")
    }

    @Test
    fun aFollowersPhotoUnsignedOrExpiredIsRefusedWithASize() = testApplication {
        start()
        follow()
        postSpace("3kpic", Visibility.FOLLOWERS)
        val url = bobsUrl("3kpic")
        assertEquals(HttpStatusCode.NotFound, client.get("/img/media/$alice/$photoCid?size=160").status, "unsigned")
        mediaClock.now += 30.minutes
        assertEquals(HttpStatusCode.NotFound, client.get(url.sized("160")).status, "expired")
    }

    @Test
    fun aCachedThumbnailIsRefusedOnceTheViewerMayNoLongerSeeThePhoto() = testApplication {
        start()
        follow()
        postSpace("3kpic", Visibility.FOLLOWERS)
        val url = bobsUrl("3kpic").sized("160")
        assertEquals(HttpStatusCode.OK, client.get(url).status)
        // Alice narrows it to Only me: the Followers copy goes, and bob's unexpired URL stops working.
        runBlocking {
            indexer.spaceDelete(SpaceUri.of(Did(alice), Nsid.SPACE_ATHLETE, Visibility.FOLLOWERS), Nsid.FEED_ACTIVITY, "3kpic")
        }
        postSpace("3kpic", AthleteSpace.SELF)
        assertEquals(HttpStatusCode.NotFound, client.get(url).status)
    }

    @Test
    fun aBlockedViewersUrlIsRefusedWithASize() = testApplication {
        start()
        follow()
        postSpace("3kpic", Visibility.FOLLOWERS)
        val url = bobsUrl("3kpic").sized("160")
        assertEquals(HttpStatusCode.OK, client.get(url).status)
        commit(
            alice,
            Nsid.BSKY_GRAPH_BLOCK,
            "3kblock",
            """{"${'$'}type":"app.bsky.graph.block","subject":"$bob","createdAt":"2026-10-02T09:00:00Z"}""",
        )
        assertEquals(HttpStatusCode.NotFound, client.get(url).status)
    }
}
