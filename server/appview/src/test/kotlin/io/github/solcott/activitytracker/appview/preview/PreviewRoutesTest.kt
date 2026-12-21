package io.github.solcott.activitytracker.appview.preview

import io.github.solcott.activitytracker.appview.AppViewConfig
import io.github.solcott.activitytracker.appview.PostTestBase
import io.github.solcott.activitytracker.appview.appView
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The shareable paths' preview pages (feed/link-previews): built from what a signed-out viewer is served, and the site's card for anything
 * that isn't, the same page apart from `og:url`.
 */
class PreviewRoutesTest : PostTestBase() {
    private val publicUrl = "http://localhost:8081"

    private companion object {
        const val PHOTO_CID = "bafkreihdwdcefgh4dqkjv67uzcmw7ojee6xedzdetojuzjevtenxquvyku"
    }

    private fun ApplicationTestBuilder.start() {
        // The labeler `label` writes as, trusted as the app's own.
        application { appView(config.copy(labeler = AppViewConfig.Labeler("did:plc:labeler", "http://labeler.test")), db, verifier) }
    }

    private fun meta(html: String): Map<String, String> =
        Regex("""<meta (?:property|name)="([^"]+)" content="([^"]*)">""").findAll(html).associate { it.groupValues[1] to it.groupValues[2] }

    private suspend fun ApplicationTestBuilder.page(path: String): Pair<HttpResponse, Map<String, String>> {
        val response = client.get(path)
        return response to meta(response.bodyAsText())
    }

    private fun aliceProfile(extra: String = "") =
        commit(alice, Nsid.ACTOR_PROFILE, "self", """{"displayName":"Alice","description":"Gravel and early starts."$extra}""")

    private fun ride(rkey: String = "3kride", tier: String = Visibility.PUBLIC, extra: String = "") =
        activity(
            rkey,
            tier = tier,
            sport = "ride",
            extra = """"title":"Dawn loop","distance":42160,"movingTime":5025,$extra""",
            startedAt = "2026-10-05T23:30:00Z",
            utcOffset = 120,
        )

    private fun assertSiteCard(meta: Map<String, String>, path: String) {
        assertEquals(PreviewTexts.SITE_NAME, meta["og:title"])
        assertEquals("website", meta["og:type"])
        assertEquals(publicUrl + path, meta["og:url"])
    }

    @Test
    fun aPublicActivityPreviewsWithItsFiguresAndItsDidUrl() = testApplication {
        aliceProfile()
        ride()
        start()
        val (response, meta) = page("/profile/alice.test/activity/3kride")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("Dawn loop", meta["og:title"])
        assertEquals("Alice&#39;s ride · 42.2 km · 1:23:45 · 6 Oct 2026", meta["og:description"])
        assertEquals("$publicUrl/profile/$alice/activity/3kride", meta["og:url"])
        assertTrue(meta.getValue("og:image").startsWith("$publicUrl/preview/activity/$alice/3kride.png"))
        assertEquals("summary_large_image", meta["twitter:card"])
        assertEquals("public, max-age=600", response.headers[HttpHeaders.CacheControl])
        assertTrue(response.headers["Content-Security-Policy"].orEmpty().startsWith("default-src 'none'"))
    }

    @Test
    fun aNonPublicActivityGetsTheSiteCardSayingNothingOfIt() = testApplication {
        aliceProfile()
        ride(tier = Visibility.FOLLOWERS)
        start()
        val path = "/profile/$alice/activity/3kride"
        val (response, meta) = page(path)
        assertEquals(HttpStatusCode.OK, response.status)
        assertSiteCard(meta, path)
        val missing = page("/profile/$alice/activity/3knone").first.bodyAsText()
        assertEquals(response.bodyAsText().replace(path, "@"), missing.replace("/profile/$alice/activity/3knone", "@"))
        assertFalse(response.bodyAsText().contains("Dawn loop"))
    }

    @Test
    fun anOptedOutAthleteGetsTheSiteCard() = testApplication {
        aliceProfile(""","hideWhenSignedOut":true""")
        ride()
        start()
        assertSiteCard(page("/profile/$alice/activity/3kride").second, "/profile/$alice/activity/3kride")
        assertSiteCard(page("/profile/$alice").second, "/profile/$alice")
    }

    @Test
    fun aTakenDownActivityGetsTheSiteCard() = testApplication {
        aliceProfile()
        ride()
        start()
        label(activityUri("3kride"), "!takedown")
        assertSiteCard(page("/profile/$alice/activity/3kride").second, "/profile/$alice/activity/3kride")
    }

    @Test
    fun aProfilePreviewsByHandleWithItsBio() = testApplication {
        aliceProfile()
        start()
        val (_, meta) = page("/profile/alice.test")
        assertEquals("Alice (@alice.test)", meta["og:title"])
        assertEquals("Gravel and early starts.", meta["og:description"])
        assertEquals("profile", meta["og:type"])
        assertEquals("$publicUrl/profile/$alice", meta["og:url"])
    }

    @Test
    fun aPublicPostPreviewsItsText() = testApplication {
        aliceProposes()
        commit(alice, Nsid.ACTOR_PROFILE, "self", """{"displayName":"Alice"}""")
        share()
        start()
        val (_, meta) = page("/profile/$alice/post/3kp")
        assertEquals("Alice on Activity Tracker", meta["og:title"])
        assertEquals("Everyone already calls it this", meta["og:description"])
    }

    @Test
    fun aSegmentPreviewsItsNameAndSport() = testApplication {
        activeSegment()
        start()
        val (_, meta) = page("/segment/$importer/3ks")
        assertEquals("Trail 214", meta["og:title"])
        assertTrue(meta.getValue("og:description").startsWith("Ride segment · "), meta["og:description"])
        assertEquals("$publicUrl/segment/$importer/3ks", meta["og:url"])
    }

    /** The importer's trail along the segment's line, with an official photo when [photo]. */
    private fun trail(photo: Boolean = false) =
        commit(
            importer,
            Nsid.FEED_PATH,
            "anns",
            """{"name":"Ann's","kind":"trail","lines":["${lineOf(straight)}"],"source":"osm","license":"ODbL-1.0",""" +
                (if (!photo) ""
                else
                    """"photo":{"image":{"${'$'}type":"blob","ref":{"${'$'}link":"$PHOTO_CID"},"mimeType":"image/jpeg","size":412000},""" +
                        """"alt":"Ann's in spring","aspectRatio":{"width":2000,"height":1500},""" +
                        """"attribution":"Draper City GIS Division","license":"CC-BY-4.0"},""") +
                """"createdAt":"2026-10-01T00:00:00Z"}""",
        )

    @Test
    fun aTrailPreviewsItsNameAndRouteCard() = testApplication {
        commit(importer, Nsid.ACTOR_PROFILE, "self", """{"displayName":"Trails"}""")
        activeSegment()
        trail()
        start()
        val (response, meta) = page("/trail/importer.test/anns")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("Ann&#39;s", meta["og:title"])
        assertTrue(
            meta.getValue("og:description").contains(" · ") && meta.getValue("og:description").contains(" km"),
            meta["og:description"],
        )
        assertEquals("$publicUrl/trail/$importer/anns", meta["og:url"], "written with the DID")
        assertTrue(meta.getValue("og:image").startsWith("$publicUrl/preview/trail/$importer/anns.png"), meta["og:image"])
        assertPng(png("/preview/trail/$importer/anns.png"))
    }

    @Test
    fun aTrailWithAnOfficialPhotoShowsIt() = testApplication {
        activeSegment()
        trail(photo = true)
        start()
        val meta = page("/trail/$importer/anns").second
        assertTrue(meta.getValue("og:image").contains(PHOTO_CID), meta["og:image"])
        assertEquals("Ann&#39;s in spring", meta["og:image:alt"])
    }

    @Test
    fun aTrailThatIsntServedGetsTheSiteCardAndNoImage() = testApplication {
        activeSegment()
        trail()
        start()
        label("at://$importer/${Nsid.FEED_PATH}/anns", "!takedown")
        assertSiteCard(page("/trail/$importer/anns").second, "/trail/$importer/anns")
        assertEquals(HttpStatusCode.NotFound, png("/preview/trail/$importer/anns.png").status)
        assertSiteCard(page("/trail/$importer/missing").second, "/trail/$importer/missing")
        assertEquals(HttpStatusCode.NotFound, png("/preview/trail/$importer/missing.png").status)
    }

    // ---------------------------------------------------------------- Images

    private suspend fun ApplicationTestBuilder.png(path: String): HttpResponse = client.get(path)

    private fun assertPng(response: HttpResponse) {
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("image/png", response.headers[HttpHeaders.ContentType])
        assertEquals("public, max-age=3600", response.headers[HttpHeaders.CacheControl])
    }

    @Test
    fun aPublicActivitysImageAnswersUntilItIsMadeFollowers() = testApplication {
        aliceProfile()
        ride(extra = """"polyline":"_p~iF~ps|U_ulLnnqC_mqNvxq`@",""")
        start()
        val path = "/preview/activity/$alice/3kride.png"
        val response = png(path)
        assertPng(response)
        assertTrue(javax.imageio.ImageIO.read(response.readRawBytes().inputStream()).width == PreviewImage.CARD_WIDTH)
        // Moved to Followers: out of the repo, into the tier's space. The cached drawing is never served again.
        commit(alice, Nsid.FEED_ACTIVITY, "3kride", null)
        ride(tier = Visibility.FOLLOWERS)
        assertEquals(HttpStatusCode.NotFound, png(path).status)
    }

    @Test
    fun imagesOfWhatIsntServedAreNotFound() = testApplication {
        aliceProfile(""","hideWhenSignedOut":true""")
        ride()
        start()
        assertEquals(HttpStatusCode.NotFound, png("/preview/activity/$alice/3kride.png").status)
        assertEquals(HttpStatusCode.NotFound, png("/preview/profile/$alice.png").status)
        assertEquals(HttpStatusCode.NotFound, png("/preview/activity/$alice/3knone.png").status)
        assertEquals(HttpStatusCode.NotFound, png("/preview/activity/alice.test/3kride.png").status, "images name the DID")
        assertEquals(HttpStatusCode.NotFound, png("/preview/elsewhere.png").status)
    }

    @Test
    fun theSiteProfileAndSegmentImagesAnswer() = testApplication {
        aliceProfile()
        activeSegment()
        start()
        assertPng(png("/preview/site.png"))
        assertPng(png("/preview/profile/$alice.png"))
        assertPng(png("/preview/segment/$importer/3ks.png"))
    }

    @Test
    fun pathsThatArentShareableGetTheSiteCard() = testApplication {
        start()
        for (path in listOf("/profile/$alice/activity", "/profile/$alice/likes/3k", "/segment/alice.test/3ks")) {
            assertSiteCard(page(path).second, path)
        }
    }

    @Test
    fun otherRoutesAreNotShadowed() = testApplication {
        start()
        assertFalse(client.get("/privacy").bodyAsText().contains("og:site_name"))
        assertFalse(client.get("/.well-known/did.json").bodyAsText().contains("og:site_name"))
        assertFalse(client.get("/xrpc/_health").bodyAsText().contains("og:site_name"))
    }
}
