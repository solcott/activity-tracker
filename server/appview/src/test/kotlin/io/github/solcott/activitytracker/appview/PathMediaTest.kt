package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.PdsLookup
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AspectRatio
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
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
        application { appView(withImporter, db, verifier, PdsLookup { "http://pds.test" }) }
        commit(importer, Nsid.FEED_PATH, "oak", oakVista())
        val view = client.xrpcOk(GetPath.method, mapOf("uri" to pathUri("oak")), viewer = carol).path
        assertEquals(OfficialTextView("A loop above the city.\n\nBring water.", "Draper City GIS Division", "CC-BY-4.0"), view.description)
        val photo = assertNotNull(view.photo)
        assertTrue(photo.image.fullsize.endsWith("/img/media/$importer/$photoCid"), photo.image.fullsize)
        assertEquals("Oak Vista Trail", photo.image.alt)
        assertEquals(AspectRatio(2000, 1500), photo.image.aspectRatio)
        assertEquals("Draper City GIS Division" to "CC-BY-4.0", photo.attribution to photo.license)

        val noRedirects = createClient { followRedirects = false }
        val redirect = noRedirects.get("/img/media/$importer/$photoCid")
        assertEquals(HttpStatusCode.Found, redirect.status)
        assertTrue(redirect.headers[HttpHeaders.Location].orEmpty().startsWith("http://pds.test/xrpc/com.atproto.sync.getBlob"))
        assertEquals(HttpStatusCode.NotFound, noRedirects.get("/img/media/$alice/$photoCid").status, "only the path's own repo")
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
}
