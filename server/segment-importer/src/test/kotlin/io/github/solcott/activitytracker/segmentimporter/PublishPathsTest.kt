package io.github.solcott.activitytracker.segmentimporter

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AspectRatio
import io.github.solcott.activitytracker.lexicon.app.GetSegmentLines
import io.github.solcott.activitytracker.lexicon.app.MIME_TYPE
import io.github.solcott.activitytracker.lexicon.app.OfficialPhoto
import io.github.solcott.activitytracker.lexicon.app.OfficialText
import io.github.solcott.activitytracker.lexicon.app.PathCredit
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathRecord
import io.github.solcott.activitytracker.lexicon.app.PathSection
import io.github.solcott.activitytracker.lexicon.app.TrailAttributes
import io.github.solcott.activitytracker.lexicon.app.TrailSurface
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject

/** `publish-paths` (segments/path-import): only the paths segments lie on are published, and a changed one is refreshed. */
class PublishPathsTest {
    private companion object {
        const val VT = "us-vermont"
        const val NH = "us-new-hampshire"
    }

    private val fake = FakeServices()
    private val clients = Clients(fake.http, fake.settings)
    private val clock =
        object : Clock {
            override fun now() = Instant.parse("2026-11-16T12:00:00Z")
        }
    private val repo = mutableMapOf<Pair<String, String>, JsonObject>()

    /** The live segments the fake AppView reports. */
    private val segments = mutableListOf<GetSegmentLines.SegmentLine>()

    private val lat = 44.4
    private val lng = -72.9

    private fun line(east: Double, fromNorth: Double, toNorth: Double) =
        SegmentGeometry.encodePolyline(listOf(GeoPoint(north(lat, fromNorth), lng + east), GeoPoint(north(lat, toNorth), lng + east)))

    private fun path(id: String, name: String, east: Double, kind: String = PathKind.TRAIL) =
        PathEntry(id, kind, name, listOf(line(east, 0.0, 5_000.0)), 5_000, "osm", "ODbL-1.0")

    private val anns = path("anns", "Ann's", east = 0.0)
    private val pine = path("pine", "Pine St", east = 0.05, kind = PathKind.ROAD)
    private val oak = path("oak", "Oak St", east = 0.1, kind = PathKind.ROAD)

    private fun services() {
        fake.on(Nsid.IMPORTER_GET_SEGMENT_LINES) {
            json(AtJson.encodeToString(GetSegmentLines.Output.serializer(), GetSegmentLines.Output(segments.toList())))
        }
        fake.on("com.atproto.repo.listRecords") { call ->
            val records =
                repo
                    .filterKeys { it.first == call.params["collection"] }
                    .entries
                    .joinToString(",") { (key, value) ->
                        """{"uri":"at://${FakeServices.DID}/${key.first}/${key.second}","cid":"bafy${key.second}","value":$value}"""
                    }
            json("""{"records":[$records]}""")
        }
        fake.serveRepo(repo)
    }

    private fun segment(rkey: String, east: Double, sport: String = "ride") =
        GetSegmentLines.SegmentLine(
            AtUri("at://did:plc:alice/${Nsid.FEED_SEGMENT}/$rkey"),
            sport = sport,
            line = line(east, 1_000.0, 2_500.0),
        )

    @Test
    fun onlyPathsUnderSegmentsArePublished() = runTest {
        services()
        segments += segment("3ka", east = 0.0)
        segments += segment("3kb", east = 0.05)
        segments += segment("3kc", east = 0.3)
        val result = publishPaths(clients, listOf(anns, pine, oak), VT, clock)
        assertNull(result.stoppedBy)
        assertEquals(listOf("anns", "pine"), result.published.sorted(), "Oak St has no segment on it")
        assertEquals(1, result.unpathed, "the segment off every path")
        val record = AtJson.decodeFromJsonElement(PathRecord.serializer(), repo.getValue(Nsid.FEED_PATH to "pine"))
        assertEquals(
            PathRecord(
                "Pine St",
                kind = PathKind.ROAD,
                lines = pine.lines,
                source = "osm",
                license = "ODbL-1.0",
                createdAt = clock.now(),
                regions = listOf(VT),
            ),
            record,
        )
        assertEquals(
            "Bearer svc:${FakeServices.APPVIEW_DID}:${Nsid.IMPORTER_GET_SEGMENT_LINES}",
            fake.calls(Nsid.IMPORTER_GET_SEGMENT_LINES).first().auth,
        )
    }

    @Test
    fun aMappedDatasetsPathIsPublishedWithItsOwnLicence() = runTest {
        services()
        segments += segment("3ka", east = 0.0)
        val draper =
            PathEntry(
                "draper",
                PathKind.TRAIL,
                "Oak Vista",
                listOf(line(0.0, 0.0, 5_000.0)),
                5_000,
                "agency",
                "CC-BY-4.0",
                "Draper City GIS Division",
            )
        assertEquals(listOf("draper"), publishPaths(clients, listOf(draper), VT, clock).published)
        val record = AtJson.decodeFromJsonElement(PathRecord.serializer(), repo.getValue(Nsid.FEED_PATH to "draper"))
        assertEquals(Triple("agency", "CC-BY-4.0", "Draper City GIS Division"), Triple(record.source, record.license, record.attribution))
    }

    /** Draper's Oak Vista path with its description and photo, fetched from [photoUrl]. */
    private fun oakVista(photoUrl: String = "http://photos.test/oak.jpg", text: String = "A loop above the city.") =
        PathEntry(
            "draper",
            PathKind.TRAIL,
            "Oak Vista Trail",
            listOf(line(0.0, 0.0, 5_000.0)),
            5_000,
            "agency",
            "CC-BY-4.0",
            "Draper City GIS Division",
            description = OfficialText(text, attribution = "Draper City GIS Division", license = "CC-BY-4.0"),
            photo = PhotoSource(photoUrl, "Draper City GIS Division", "CC-BY-4.0"),
        )

    /** Serves [image] at `http://photos.test/<name>`, and blob uploads, answering each with its CID. */
    private fun photos(vararg images: Pair<String, ByteArray?>) {
        for ((name, image) in images) {
            fake.on("/$name") {
                if (image == null) respond("", HttpStatusCode.NotFound)
                else respond(image, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "image/jpeg"))
            }
        }
        fake.on("com.atproto.repo.uploadBlob") { call ->
            val bytes = requireNotNull(call.bytes)
            val cid = EncodedPhoto(bytes, 1, 1).cid
            json("""{"blob":{"${'$'}type":"blob","ref":{"${'$'}link":"$cid"},"mimeType":"image/jpeg","size":${bytes.size}}}""")
        }
    }

    private fun held(rkey: String) = AtJson.decodeFromJsonElement(PathRecord.serializer(), repo.getValue(Nsid.FEED_PATH to rkey))

    @Test
    fun aPathIsPublishedWithItsDescriptionAndPhoto() = runTest {
        services()
        photos("oak.jpg" to withExif(jpeg(4032, 3024), orientation = 1))
        segments += segment("3ka", east = 0.0)
        val result = publishPaths(clients, listOf(oakVista()), VT, clock)
        assertEquals(listOf("draper"), result.published)
        val record = held("draper")
        assertEquals(oakVista().description, record.description)
        val photo = assertNotNull(record.photo)
        assertEquals("Oak Vista Trail", photo.alt)
        assertEquals("Draper City GIS Division" to "CC-BY-4.0", photo.attribution to photo.license)
        assertEquals(AspectRatio(2000, height = 1500), photo.aspectRatio)
        assertEquals(OfficialPhoto.MIME_TYPE, photo.image.mimeType)
        assertFalse("photos.test" in repo.getValue(Nsid.FEED_PATH to "draper").toString(), "no record holds the source URL")
        assertEquals(1, fake.calls("com.atproto.repo.uploadBlob").size)
    }

    @Test
    fun anUnchangedPhotoIsNotUploadedAgain() = runTest {
        services()
        photos("oak.jpg" to jpeg(800, 600))
        segments += segment("3ka", east = 0.0)
        publishPaths(clients, listOf(oakVista()), VT, clock)
        val again = publishPaths(clients, listOf(oakVista()), VT, clock)
        assertEquals(emptyList(), again.refreshed, "same text, same photo bytes")
        assertEquals(1, fake.calls("com.atproto.repo.uploadBlob").size)
    }

    @Test
    fun aReplacedPhotoIsUploadedAndThePathRewritten() = runTest {
        services()
        photos("oak.jpg" to jpeg(800, 600), "oak-2.jpg" to jpeg(600, 800))
        segments += segment("3ka", east = 0.0)
        publishPaths(clients, listOf(oakVista()), VT, clock)
        val first = held("draper").photo?.image?.ref
        val result = publishPaths(clients, listOf(oakVista(photoUrl = "http://photos.test/oak-2.jpg")), VT, clock)
        assertEquals(listOf("draper"), result.refreshed)
        assertNotEquals(first, held("draper").photo?.image?.ref)
        assertEquals(AspectRatio(600, height = 800), held("draper").photo?.aspectRatio)
        assertEquals(2, fake.calls("com.atproto.repo.uploadBlob").size)
    }

    @Test
    fun anUnreachablePhotoIsReportedAndAHeldOneKept() = runTest {
        services()
        photos("oak.jpg" to jpeg(800, 600), "gone.jpg" to null)
        segments += segment("3ka", east = 0.0)
        val fresh = publishPaths(clients, listOf(oakVista(photoUrl = "http://photos.test/gone.jpg")), VT, clock)
        assertEquals(listOf("draper"), fresh.published, "published without a photo")
        assertNull(held("draper").photo)
        assertEquals(listOf("Oak Vista Trail: HTTP 404"), fresh.photoFailures)
        publishPaths(clients, listOf(oakVista()), VT, clock)
        val kept = held("draper").photo
        assertNotNull(kept)
        val down = publishPaths(clients, listOf(oakVista(photoUrl = "http://photos.test/gone.jpg")), VT, clock)
        assertEquals(kept, held("draper").photo, "a feed that's down doesn't wipe the photo")
        assertEquals(emptyList(), down.refreshed)
    }

    @Test
    fun mediaTheFileDropsAreRemoved() = runTest {
        services()
        photos("oak.jpg" to jpeg(800, 600))
        segments += segment("3ka", east = 0.0)
        publishPaths(clients, listOf(oakVista()), VT, clock)
        val result = publishPaths(clients, listOf(oakVista().copy(description = null, photo = null)), VT, clock)
        assertEquals(listOf("draper"), result.refreshed)
        assertNull(held("draper").description)
        assertNull(held("draper").photo)
    }

    @Test
    fun aChangedDescriptionRewritesThePath() = runTest {
        services()
        photos("oak.jpg" to jpeg(800, 600))
        segments += segment("3ka", east = 0.0)
        publishPaths(clients, listOf(oakVista()), VT, clock)
        val result = publishPaths(clients, listOf(oakVista(text = "A loop. Bring water.")), VT, clock)
        assertEquals(listOf("draper"), result.refreshed)
        assertEquals("A loop. Bring water.", held("draper").description?.text)
        assertEquals(1, fake.calls("com.atproto.repo.uploadBlob").size)
    }

    /** Rush Trail with a Limelight section holding the importer's segment "lime", its description and its photo from [photoUrl]. */
    private fun rush(photoUrl: String? = "http://photos.test/limelight.jpg", text: String? = "A downhill only trail.") =
        PathEntry(
            "rush",
            PathKind.TRAIL,
            "Rush Trail",
            listOf(line(0.0, 0.0, 5_000.0)),
            5_000,
            "osm",
            "ODbL-1.0",
            sections =
                listOf(
                    PathSection(
                        "Limelight",
                        segments = listOf("lime"),
                        description = text?.let { OfficialText(it, attribution = "Draper City GIS Division", license = "CC-BY-4.0") },
                    ),
                ),
            sectionPhotos = photoUrl?.let { mapOf("Limelight" to PhotoSource(it, "Draper City GIS Division", "CC-BY-4.0")) },
        )

    private fun importerSegment(rkey: String) =
        GetSegmentLines.SegmentLine(
            AtUri("at://${FakeServices.DID}/${Nsid.FEED_SEGMENT}/$rkey"),
            sport = "ride",
            line = line(0.0, 1_000.0, 2_500.0),
        )

    @Test
    fun aSectionIsPublishedWithItsMedia() = runTest {
        services()
        photos("limelight.jpg" to jpeg(800, 600))
        segments += importerSegment("lime")
        assertEquals(listOf("rush"), publishPaths(clients, listOf(rush()), VT, clock).published)
        val limelight = held("rush").sections.orEmpty().single()
        assertEquals("A downhill only trail.", limelight.description?.text)
        val photo = assertNotNull(limelight.photo)
        assertEquals("Limelight", photo.alt)
        assertEquals("Draper City GIS Division" to "CC-BY-4.0", photo.attribution to photo.license)
        assertNull(held("rush").photo, "the trail's own photo is its own")
        assertFalse("photos.test" in repo.getValue(Nsid.FEED_PATH to "rush").toString())

        val again = publishPaths(clients, listOf(rush()), VT, clock)
        assertEquals(emptyList(), again.refreshed, "same section text and photo bytes")
        assertEquals(1, fake.calls("com.atproto.repo.uploadBlob").size)
    }

    @Test
    fun aSectionsDroppedMediaAreRemoved() = runTest {
        services()
        photos("limelight.jpg" to jpeg(800, 600))
        segments += importerSegment("lime")
        publishPaths(clients, listOf(rush()), VT, clock)
        val result = publishPaths(clients, listOf(rush(photoUrl = null, text = null)), VT, clock)
        assertEquals(listOf("rush"), result.refreshed)
        assertEquals(PathSection("Limelight", segments = listOf("lime")), held("rush").sections.orEmpty().single())
    }

    @Test
    fun anUnreachableSectionPhotoIsReportedAndAHeldOneKept() = runTest {
        services()
        photos("limelight.jpg" to jpeg(800, 600), "gone.jpg" to null)
        segments += importerSegment("lime")
        publishPaths(clients, listOf(rush()), VT, clock)
        val kept = assertNotNull(held("rush").sections.orEmpty().single().photo)
        val down = publishPaths(clients, listOf(rush(photoUrl = "http://photos.test/gone.jpg")), VT, clock)
        assertEquals(listOf("Rush Trail › Limelight: HTTP 404"), down.photoFailures)
        assertEquals(emptyList(), down.refreshed)
        assertEquals(kept, held("rush").sections.orEmpty().single().photo)
    }

    @Test
    fun nothingNewPublishesNothing() = runTest {
        services()
        val result = publishPaths(clients, listOf(anns, pine), VT, clock)
        assertEquals(emptyList(), result.published)
        assertEquals(emptyList(), fake.commits())
    }

    @Test
    fun aChangedPathIsRefreshedUnderItsKey() = runTest {
        services()
        repo[Nsid.FEED_PATH to "anns"] = pathRecord(anns.copy(lines = listOf(line(0.0, 0.0, 4_700.0))), clock)
        val result = publishPaths(clients, listOf(anns), VT, clock)
        assertEquals(listOf("anns"), result.refreshed)
        assertEquals(listOf(listOf(Triple("update", Nsid.FEED_PATH, "anns"))), fake.commits())
        assertEquals(anns.lines, AtJson.decodeFromJsonElement(PathRecord.serializer(), repo.getValue(Nsid.FEED_PATH to "anns")).lines)
    }

    @Test
    fun aPathGivenTrailAttributesIsRefreshedWithThem() = runTest {
        services()
        repo[Nsid.FEED_PATH to "anns"] = pathRecord(anns, clock, listOf(VT))
        val gravel = TrailAttributes(surfaces = listOf(TrailSurface("gravel", percent = 100)))
        val result = publishPaths(clients, listOf(anns.copy(trail = gravel)), VT, clock)
        assertEquals(listOf("anns"), result.refreshed)
        assertEquals(listOf("anns"), result.trail)
        assertEquals(gravel, AtJson.decodeFromJsonElement(PathRecord.serializer(), repo.getValue(Nsid.FEED_PATH to "anns")).trail)
    }

    @Test
    fun equalTrailAttributesInAnotherOrderLeaveThePath() = runTest {
        services()
        val trail = TrailAttributes(surfaces = listOf(TrailSurface("gravel", percent = 100)), lit = "yes")
        val held = pathRecord(anns, clock, listOf(VT))
        repo[Nsid.FEED_PATH to "anns"] =
            JsonObject(held + ("trail" to AtJson.parseToJsonElement("""{"lit":"yes","surfaces":[{"percent":100,"surface":"gravel"}]}""")))
        val result = publishPaths(clients, listOf(anns.copy(trail = trail)), VT, clock)
        assertEquals(emptyList(), result.refreshed)
        assertEquals(emptyList(), fake.commits())
    }

    @Test
    fun aPathGivenAStretchIsRefreshedWithItsCredits() = runTest {
        services()
        repo[Nsid.FEED_PATH to "anns"] = pathRecord(anns, clock, listOf(VT))
        val credit = PathCredit(listOf(1), source = "agency", license = "PDDL-1.0", attribution = "USDA Forest Service")
        val stretched = anns.copy(lines = anns.lines + line(0.0, 5_000.0, 5_600.0), credits = listOf(credit))
        assertEquals(listOf("anns"), publishPaths(clients, listOf(stretched), VT, clock).refreshed)
        val stored = AtJson.decodeFromJsonElement(PathRecord.serializer(), repo.getValue(Nsid.FEED_PATH to "anns"))
        assertEquals(listOf(credit), stored.credits)
        assertEquals(emptyList(), publishPaths(clients, listOf(stretched), VT, clock).refreshed, "unchanged credits leave it")
        val recredited = stretched.copy(credits = listOf(credit.copy(attribution = "Uinta-Wasatch-Cache National Forest")))
        assertEquals(listOf("anns"), publishPaths(clients, listOf(recredited), VT, clock).refreshed, "changed credits rewrite it")
    }

    @Test
    fun aPathGivenMappedFeaturesIsRefreshedWithThem() = runTest {
        services()
        repo[Nsid.FEED_PATH to "anns"] = pathRecord(anns, clock, listOf(VT))
        val result = publishPaths(clients, listOf(anns.copy(features = listOf("us-ut-draper:TC_7"))), VT, clock)
        assertEquals(listOf("anns"), result.refreshed)
        val stored = AtJson.decodeFromJsonElement(PathRecord.serializer(), repo.getValue(Nsid.FEED_PATH to "anns"))
        assertEquals(listOf("us-ut-draper:TC_7"), stored.features)
    }

    @Test
    fun trailAttributesGoneFromThePathAreRemoved() = runTest {
        services()
        repo[Nsid.FEED_PATH to "anns"] = pathRecord(anns.copy(trail = TrailAttributes(lit = "yes")), clock, listOf(VT))
        val result = publishPaths(clients, listOf(anns), VT, clock)
        assertEquals(listOf("anns"), result.trail)
        assertEquals(null, repo.getValue(Nsid.FEED_PATH to "anns")["trail"])
    }

    @Test
    fun aFailedScanStillRefreshesHeldPathsKeepingTheirSections() = runTest {
        services()
        val held = listOf(PathSection("Limelight", segments = listOf("branch")))
        repo[Nsid.FEED_PATH to "anns"] = pathRecord(anns.copy(name = "Old Ann's", sections = held), clock, listOf(VT))
        fake.on(Nsid.IMPORTER_GET_SEGMENT_LINES) { error(HttpStatusCode.BadGateway, "UpstreamFailure") }
        val result = publishPaths(clients, listOf(anns, pine), VT, clock)
        assertNotNull(result.stoppedBy, "the failed scan ends the run")
        assertEquals(listOf("anns"), result.refreshed, "after the held path's rename is written")
        assertEquals(emptyList(), result.published, "nothing new without the scan")
        val record = AtJson.decodeFromJsonElement(PathRecord.serializer(), repo.getValue(Nsid.FEED_PATH to "anns"))
        assertEquals("Ann's", record.name)
        assertEquals(held, record.sections, "it keeps the sections it held")
    }

    @Test
    fun aPathWhoseMembersChangedIsRefreshedWithOnlyPublishedSegments() = runTest {
        services()
        repo[Nsid.FEED_PATH to "anns"] = pathRecord(anns, clock, listOf(VT))
        segments +=
            GetSegmentLines.SegmentLine(
                AtUri("at://${FakeServices.DID}/${Nsid.FEED_SEGMENT}/hidden-to-longview"),
                sport = "ride",
                line = line(0.0, 1_000.0, 2_500.0),
            )
        val result = publishPaths(clients, listOf(anns.copy(segments = listOf("hidden-to-longview", "unridden"))), VT, clock)
        assertEquals(listOf("anns"), result.refreshed, "only its segments outside sections changed")
        val record = AtJson.decodeFromJsonElement(PathRecord.serializer(), repo.getValue(Nsid.FEED_PATH to "anns"))
        assertEquals(listOf("hidden-to-longview"), record.segments, "only the importer's published segments")
        assertEquals(emptyList(), publishPaths(clients, listOf(anns.copy(segments = listOf("hidden-to-longview"))), VT, clock).refreshed)
        publishPaths(clients, listOf(anns.copy(segments = listOf("unridden"))), VT, clock)
        assertNull(
            AtJson.decodeFromJsonElement(PathRecord.serializer(), repo.getValue(Nsid.FEED_PATH to "anns")).segments,
            "none published",
        )
    }

    @Test
    fun aPathWhoseSectionsChangedIsRefreshedWithOnlyPublishedSegments() = runTest {
        services()
        repo[Nsid.FEED_PATH to "anns"] = pathRecord(anns, clock, listOf(VT))
        segments +=
            GetSegmentLines.SegmentLine(
                AtUri("at://${FakeServices.DID}/${Nsid.FEED_SEGMENT}/branch"),
                sport = "ride",
                line = line(0.0, 1_000.0, 2_500.0),
            )
        segments +=
            GetSegmentLines.SegmentLine(
                AtUri("at://did:plc:alice/${Nsid.FEED_SEGMENT}/span"),
                sport = "ride",
                line = line(0.0, 1_000.0, 2_500.0),
            )
        val sectioned =
            anns.copy(
                sections =
                    listOf(
                        PathSection("Limelight", segments = listOf("unridden")),
                        PathSection("Through the Trees Trail", segments = listOf("branch", "span", "unridden")),
                    ),
            )
        val result = publishPaths(clients, listOf(sectioned), VT, clock)
        assertEquals(listOf("anns"), result.refreshed, "only its sections changed")
        val record = AtJson.decodeFromJsonElement(PathRecord.serializer(), repo.getValue(Nsid.FEED_PATH to "anns"))
        assertEquals(
            listOf(PathSection("Through the Trees Trail", segments = listOf("branch"))),
            record.sections,
            "only the importer's published segments; a section with none is left out",
        )

        assertEquals(emptyList(), publishPaths(clients, listOf(sectioned), VT, clock).refreshed, "the same sections again")
    }

    @Test
    fun aRideOnAFootPathPublishesNoPathForIt() = runTest {
        services()
        segments += segment("3kr", east = 0.0)
        val result = publishPaths(clients, listOf(anns.copy(sports = listOf("run", "hike"))), VT, clock)
        assertEquals(emptyList(), result.published)
        assertEquals(1, result.unpathed)
    }

    @Test
    fun pathsNoRegionListsAnyMoreAreRemoved() = runTest {
        services()
        repo[Nsid.FEED_PATH to "rush-2112"] = pathRecord(path("rush-2112", "Rush Trail - 2112 Section", east = 0.0), clock, listOf(VT))
        // A neighbouring region's path, lying inside this file's area: regions' boxes overlap.
        repo[Nsid.FEED_PATH to "border"] = pathRecord(path("border", "Border Trail", east = 0.02), clock, listOf(NH))
        // Published before records named their regions: no region owns it, so it stays.
        repo[Nsid.FEED_PATH to "older"] = pathRecord(path("older", "Old Trail", east = 0.03), clock)
        val result = publishPaths(clients, listOf(anns, pine), VT, clock)
        assertEquals(listOf("rush-2112"), result.removed, "the region's own; another region's path stays, wherever it lies")
        assertEquals(setOf("border", "older"), repo.keys.map { it.second }.toSet())
    }

    @Test
    fun aPathAnotherRegionStillListsLosesOnlyThisRegion() = runTest {
        services()
        repo[Nsid.FEED_PATH to "border"] = pathRecord(path("border", "Border Trail", east = 0.02), clock, listOf(NH, VT))
        val result = publishPaths(clients, listOf(anns), VT, clock)
        assertEquals(emptyList(), result.removed)
        assertEquals(listOf("border"), result.released)
        assertEquals(listOf(NH), regionsOf("border"))
    }

    @Test
    fun aHeldPathTheRegionListsTooTakesItsRegion() = runTest {
        services()
        repo[Nsid.FEED_PATH to "anns"] = pathRecord(anns, clock, listOf(NH))
        val result = publishPaths(clients, listOf(anns), VT, clock)
        assertEquals(listOf("anns"), result.refreshed)
        assertEquals(listOf(NH, VT), regionsOf("anns"))
        assertEquals(emptyList(), publishPaths(clients, listOf(anns), VT, clock).refreshed, "listed already: nothing to write")
    }

    private fun regionsOf(rkey: String) =
        AtJson.decodeFromJsonElement(PathRecord.serializer(), repo.getValue(Nsid.FEED_PATH to rkey)).regions

    @Test
    fun aSegmentCrossingTwoTilesIsCountedOnce() = runTest {
        services()
        segments += segment("3kc", east = 0.3)
        // Two paths a degree and more apart, so the region spans two tiles, each answering with the same off-path segment.
        val far = path("far", "Far Trail", east = 1.5)
        val result = publishPaths(clients, listOf(anns, far), VT, clock)
        assertEquals(2, fake.calls(Nsid.IMPORTER_GET_SEGMENT_LINES).size, "one call per tile")
        assertEquals(1, result.unpathed)
    }

    /** A 500 m path along the middle of where [segment]s run, a third of each one's 1.5 km. */
    private val stub = PathEntry("stub", PathKind.TRAIL, "Stub", listOf(line(0.0, 1_500.0, 2_000.0)), 500, "osm", "ODbL-1.0")

    @Test
    fun theImportersOwnSegmentNeedsAPathItMostlyFollows() = runTest {
        services()
        segments +=
            GetSegmentLines.SegmentLine(
                AtUri("at://${FakeServices.DID}/${Nsid.FEED_SEGMENT}/3ki"),
                sport = "ride",
                line = line(0.0, 1_000.0, 2_500.0),
            )
        val result = publishPaths(clients, listOf(stub), VT, clock)
        assertEquals(emptyList(), result.published, "a third of an imported segment isn't enough")
        assertEquals(1, result.unpathed)
    }

    @Test
    fun anAthletesSegmentNeedsOnlyAQuarterOnAPath() = runTest {
        services()
        segments += segment("3ka", east = 0.0)
        assertEquals(listOf("stub"), publishPaths(clients, listOf(stub), VT, clock).published)
    }
}
