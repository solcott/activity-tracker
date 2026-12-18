package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.PdsLookup
import io.github.solcott.activitytracker.appview.labels.LabelStore
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AspectRatio
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.GetPaths
import io.github.solcott.activitytracker.lexicon.app.GetTrailPhotos
import io.github.solcott.activitytracker.lexicon.app.OfficialTextView
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/**
 * A trail's official description and photo (segments/path-media): indexed from the importer's paths, served in views and through `/img`.
 */
class PathMediaTest : SegmentTestBase() {
    private val withImporter = config.copy(segmentImporter = Did(importer))
    private val photoCid = "bafkreihdwdcefgh4dqkjv67uzcmw7ojee6xedzdetojuzjevtenxquvyku"

    private fun pathUri(rkey: String, did: String = importer) = "at://$did/${Nsid.FEED_PATH}/$rkey"

    private fun oakVista(mimeType: String = "image/jpeg", description: String = "A loop above the city.\n\nBring water."): String {
        val line = lineOf(listOf(0.0 to 0.0, 0.0 to 5000.0))
        return """{"name":"Oak Vista Trail","kind":"trail","lines":["$line"],"source":"osm","license":"ODbL-1.0",""" +
            """"description":{"text":${quoted(description)},"attribution":"Draper City GIS Division","license":"CC-BY-4.0"},""" +
            """"photo":{"image":{"${'$'}type":"blob","ref":{"${'$'}link":"$photoCid"},"mimeType":"$mimeType","size":412000},""" +
            """"alt":"Oak Vista Trail","aspectRatio":{"width":2000,"height":1500},""" +
            """"attribution":"Draper City GIS Division","license":"CC-BY-4.0"},""" +
            """"createdAt":"2026-11-29T00:00:00Z"}"""
    }

    private fun quoted(text: String) = "\"" + text.replace("\n", "\\n") + "\""

    @Test
    fun aTrailViewCarriesItsDescriptionAndPhoto() = testApplication {
        application { appView(withImporter, db, verifier, PdsLookup { "http://pds.test" }, thumbnails = testThumbnails()) }
        commit(importer, Nsid.FEED_PATH, "oak", oakVista())
        val view = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("oak")), viewer = carol).path
        assertEquals(
            OfficialTextView("A loop above the city.\n\nBring water.", attribution = "Draper City GIS Division", license = "CC-BY-4.0"),
            view.description,
        )
        val photo = assertNotNull(view.photo)
        assertTrue(photo.image.fullsize.endsWith("/img/media/$importer/$photoCid"), photo.image.fullsize)
        assertEquals("Oak Vista Trail", photo.image.alt)
        assertEquals(AspectRatio(2000, height = 1500), photo.image.aspectRatio)
        assertEquals("Draper City GIS Division" to "CC-BY-4.0", photo.attribution to photo.license)

        val noRedirects = createClient { followRedirects = false }
        val redirect = noRedirects.get("/img/media/$importer/$photoCid")
        assertEquals(HttpStatusCode.Found, redirect.status)
        assertTrue(redirect.headers[HttpHeaders.Location].orEmpty().startsWith("http://pds.test/xrpc/com.atproto.sync.getBlob"))
        assertEquals(HttpStatusCode.NotFound, noRedirects.get("/img/media/$alice/$photoCid").status, "only the path's own repo")
        noRedirects.assertThumbnail("/img/media/$importer/$photoCid", admitted = true)
        noRedirects.assertThumbnail("/img/media/$alice/$photoCid", admitted = false, "another repo's")
    }

    @Test
    fun aTakenDownPathIsServedNowhere() = testApplication {
        val labeler = "did:plc:labeler"
        val labelled = withImporter.copy(labeler = AppViewConfig.Labeler(labeler, "http://labeler.test"))
        application { appView(labelled, db, verifier, PdsLookup { "http://pds.test" }, thumbnails = testThumbnails()) }
        commit(importer, Nsid.FEED_PATH, "oak", oakVista())
        assertEquals("Oak Vista Trail", client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("oak")), viewer = carol).path.name)
        runBlocking { LabelStore(db, labeler, null).apply(labeler, 1, listOf(testLabel(labeler, pathUri("oak"), "!takedown"))) }

        assertEquals("NotFound", client.xrpcError(GetPath.method, mapOf("uri" to pathUri("oak")), viewer = carol))
        assertEquals(emptyList(), client.xrpcOk(GetPaths.method, mapOf("uris" to pathUri("oak")), viewer = carol).paths)
        assertEquals("NotFound", client.xrpcError(GetPathConditions.method, mapOf("path" to pathUri("oak")), viewer = carol))
        val noRedirects = createClient { followRedirects = false }
        assertEquals(HttpStatusCode.NotFound, noRedirects.get("/img/media/$importer/$photoCid").status, "its photo isn't redirected")
        noRedirects.assertThumbnail("/img/media/$importer/$photoCid", admitted = false, "a taken-down path's photo")
    }

    @Test
    fun theTrailsPhotoListLeadsWithItsOfficialPhoto() = testApplication {
        application { appView(withImporter, db, verifier) }
        commit(importer, Nsid.FEED_PATH, "oak", oakVista())
        val first = client.xrpcOk(GetTrailPhotos.method, mapOf("path" to pathUri("oak")), viewer = carol)
        assertEquals("Draper City GIS Division", first.official?.attribution)
        val later = client.xrpcOk(GetTrailPhotos.method, mapOf("path" to pathUri("oak"), "cursor" to "x"), viewer = carol)
        assertNull(later.official, "the first page only")
        assertEquals(1, client.xrpcOk(GetPathConditions.method, mapOf("path" to pathUri("oak")), viewer = carol).photoCount)
    }

    @Test
    fun aBadPhotoDropsAloneAndAnAthletesPathIsIgnored() = testApplication {
        application { appView(withImporter, db, verifier) }
        commit(importer, Nsid.FEED_PATH, "oak", oakVista(mimeType = "image/png", description = "   "))
        val view = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("oak")), viewer = carol).path
        assertEquals("Oak Vista Trail", view.name, "the path is still indexed")
        assertNull(view.photo, "not a JPEG")
        assertNull(view.description, "blank")
        commit(bob, Nsid.FEED_PATH, "oak", oakVista())
        val noRedirects = createClient { followRedirects = false }
        assertEquals(HttpStatusCode.NotFound, noRedirects.get("/img/media/$bob/$photoCid").status, "an athlete's path isn't indexed")
    }

    private fun rush(sectionPhotoMime: String = "image/jpeg", withMedia: Boolean = true): String {
        val line = lineOf(listOf(0.0 to 0.0, 0.0 to 5000.0))
        val media =
            if (!withMedia) ""
            else
                ""","description":{"text":"A downhill only trail.","attribution":"Draper City GIS Division","license":"CC-BY-4.0"},""" +
                    """"photo":{"image":{"${'$'}type":"blob","ref":{"${'$'}link":"$photoCid"},""" +
                    """"mimeType":"$sectionPhotoMime","size":412000},""" +
                    """"alt":"Limelight","aspectRatio":{"width":2000,"height":1500},""" +
                    """"attribution":"Draper City GIS Division","license":"CC-BY-4.0"}"""
        return """{"name":"Rush Trail","kind":"trail","lines":["$line"],"source":"osm","license":"ODbL-1.0",""" +
            """"sections":[{"name":"Limelight","segments":["lime"]$media},{"name":"2112","segments":["twelve"]}],""" +
            """"createdAt":"2026-11-29T00:00:00Z"}"""
    }

    /** The importer's ride segment [rkey] along Rush's line, 1 km from [fromM] north. */
    private fun importerSegment(rkey: String, fromM: Double) =
        segment(rkey, listOf(0.0 to fromM, 0.0 to fromM + 1000.0), sport = "ride", did = importer, name = rkey)

    @Test
    fun aSectionViewCarriesItsMedia() = testApplication {
        application { appView(withImporter, db, verifier, PdsLookup { "http://pds.test" }, thumbnails = testThumbnails()) }
        importerSegment("lime", 0.0)
        importerSegment("twelve", 2000.0)
        commit(importer, Nsid.FEED_PATH, "rush", rush())
        val output = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("rush")), viewer = carol)
        assertNull(output.path.description, "the trail's own media are its own")
        val limelight = output.sections.single { it.name == "Limelight" }
        assertEquals(
            OfficialTextView("A downhill only trail.", attribution = "Draper City GIS Division", license = "CC-BY-4.0"),
            limelight.description,
        )
        val photo = assertNotNull(limelight.photo)
        assertTrue(photo.image.fullsize.endsWith("/img/media/$importer/$photoCid"), photo.image.fullsize)
        assertEquals("Limelight", photo.image.alt)
        val other = output.sections.single { it.name == "2112" }
        assertNull(other.description)
        assertNull(other.photo)

        val noRedirects = createClient { followRedirects = false }
        assertEquals(HttpStatusCode.Found, noRedirects.get("/img/media/$importer/$photoCid").status, "a section's photo redirects")
        noRedirects.assertThumbnail("/img/media/$importer/$photoCid", admitted = true, "a section's photo")

        commit(importer, Nsid.FEED_PATH, "rush", rush(withMedia = false))
        val again = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("rush")), viewer = carol)
        assertNull(again.sections.single { it.name == "Limelight" }.description, "a rewrite without media clears them")
        assertEquals(HttpStatusCode.NotFound, noRedirects.get("/img/media/$importer/$photoCid").status)
        noRedirects.assertThumbnail("/img/media/$importer/$photoCid", admitted = false, "a cleared section photo")
    }

    @Test
    fun aBadSectionPhotoDropsAlone() = testApplication {
        application { appView(withImporter, db, verifier) }
        importerSegment("lime", 0.0)
        importerSegment("twelve", 2000.0)
        commit(importer, Nsid.FEED_PATH, "rush", rush(sectionPhotoMime = "image/png"))
        val limelight =
            client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("rush")), viewer = carol).sections.single { it.name == "Limelight" }
        assertNull(limelight.photo, "not a JPEG")
        assertEquals("A downhill only trail.", limelight.description?.text)
    }
}
