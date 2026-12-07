package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.AspectRatio
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetTrailPhotos
import io.github.solcott.activitytracker.lexicon.app.MIME_TYPE
import io.github.solcott.activitytracker.lexicon.app.OfficialPhoto
import io.github.solcott.activitytracker.lexicon.app.OfficialText
import io.github.solcott.activitytracker.lexicon.app.PathRecord
import io.github.solcott.activitytracker.lexicon.app.PathSection
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** A path's official description and photo on records, views and the trail photo list (segments/path-media). */
class PathMediaSerializationTest {
    private val at = Instant.parse("2026-11-29T15:00:00Z")
    private val blob = BlobRef(ref = BlobRef.Link("bafkreiphoto"), mimeType = OfficialPhoto.MIME_TYPE, size = 412_000)

    @Test
    fun pathMediaRoundTrips() {
        val path =
            PathRecord(
                "Oak Vista Trail",
                kind = "trail",
                lines = listOf("line"),
                source = "osm",
                license = "ODbL-1.0",
                createdAt = at,
                description = OfficialText("A loop above the city.", attribution = "Draper City GIS Division", license = "CC-BY-4.0"),
                photo =
                    OfficialPhoto(
                        blob,
                        alt = "Oak Vista Trail",
                        attribution = "Draper City GIS Division",
                        license = "CC-BY-4.0",
                        aspectRatio = AspectRatio(2000, height = 1500),
                    ),
            )
        val json = AtJson.encodeToString(PathRecord.serializer(), path)
        assertTrue(""""image":{"${'$'}type":"blob","ref":{"${'$'}link":"bafkreiphoto"}""" in json, json)
        assertEquals(path, AtJson.decodeFromString(PathRecord.serializer(), json))
        val plain = AtJson.encodeToString(PathRecord.serializer(), path.copy(description = null, photo = null))
        assertFalse("description" in plain || "photo" in plain, "no media, no fields")
    }

    @Test
    fun sectionMediaRoundTrips() {
        val section =
            PathSection(
                "Limelight",
                segments = listOf("3klime"),
                description = OfficialText("A downhill only trail.", attribution = "Draper City GIS Division", license = "CC-BY-4.0"),
                photo =
                    OfficialPhoto(
                        blob,
                        alt = "Limelight",
                        attribution = "Draper City GIS Division",
                        license = "CC-BY-4.0",
                        aspectRatio = AspectRatio(2000, height = 1500),
                    ),
            )
        val path =
            PathRecord(
                "Rush Trail",
                kind = "trail",
                lines = listOf("line"),
                source = "osm",
                license = "ODbL-1.0",
                createdAt = at,
                sections = listOf(section),
            )
        assertEquals(path, AtJson.decodeFromString(PathRecord.serializer(), AtJson.encodeToString(PathRecord.serializer(), path)))
        val plain = AtJson.encodeToString(PathSection.serializer(), section.copy(description = null, photo = null))
        assertFalse("description" in plain || "photo" in plain, "no media, no fields")

        val view =
            AtJson.decodeFromString(
                GetPath.SectionView.serializer(),
                """{"name":"Limelight","segments":[],"description":{"text":"A downhill only trail.",""" +
                    """"attribution":"Draper City GIS Division","license":"CC-BY-4.0"},""" +
                    """"photo":{"image":{"fullsize":"u","alt":"Limelight"},""" +
                    """"attribution":"Draper City GIS Division","license":"CC-BY-4.0"}}""",
            )
        assertEquals("A downhill only trail.", view.description?.text)
        assertEquals("Limelight", view.photo?.image?.alt)
        assertNull(AtJson.decodeFromString(GetPath.SectionView.serializer(), """{"name":"Trees","segments":[]}""").photo)
    }

    @Test
    fun pathViewCarriesThem() {
        val json =
            """{"uri":"at://did:plc:i/app.activitytracker.feed.path/p1","cid":"bafy","kind":"trail","name":"Oak Vista Trail",""" +
                """"lines":["x"],"lengthMeters":1200,"source":"osm","license":"ODbL-1.0","sports":["ride"],"groupCount":1,""" +
                """"description":{"text":"A loop.","attribution":"Draper City GIS Division","license":"CC-BY-4.0"},""" +
                """"photo":{"image":{"fullsize":"https://av/img/media/did:plc:i/bafkreiphoto","alt":"Oak Vista Trail",""" +
                """"aspectRatio":{"width":4,"height":3}},"attribution":"Draper City GIS Division","license":"CC-BY-4.0"}}"""
        val view = AtJson.decodeFromString(PathView.serializer(), json)
        assertEquals("A loop.", view.description?.text)
        assertEquals("Oak Vista Trail", view.photo?.image?.alt)
        assertEquals("CC-BY-4.0", view.photo?.license)
    }

    @Test
    fun trailPhotosOfficialIsOptional() {
        val none = AtJson.decodeFromString(GetTrailPhotos.Output.serializer(), """{"photos":[]}""")
        assertNull(none.official)
        val with =
            AtJson.decodeFromString(
                GetTrailPhotos.Output.serializer(),
                """{"photos":[],"official":{"image":{"fullsize":"u"},"attribution":"Draper City GIS Division","license":"CC-BY-4.0"}}""",
            )
        assertEquals("Draper City GIS Division", with.official?.attribution)
    }
}
