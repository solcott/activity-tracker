package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.AmenityDetails
import io.github.solcott.activitytracker.lexicon.app.AmenityKind
import io.github.solcott.activitytracker.lexicon.app.AmenityView
import io.github.solcott.activitytracker.lexicon.app.AmenityWater
import io.github.solcott.activitytracker.lexicon.app.GetPlaceAmenities
import io.github.solcott.activitytracker.lexicon.app.isKnown
import io.github.solcott.activitytracker.lexicon.app.known
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Amenity views as the AppView serves them (places/amenities). */
class AmenitySerializationTest {
    private val at = Instant.parse("2026-12-01T09:00:00Z")

    @Test
    fun seasonalUntreatedWaterPointRoundTrips() {
        val view =
            AmenityView(
                "n123",
                kind = AmenityKind.DRINKING_WATER,
                lat = 406_000_000,
                lng = -1_118_000_000,
                importedAt = at,
                details = AmenityDetails(seasonal = "summer", water = AmenityWater.UNTREATED),
                along = 5_150,
                off = 40,
            )
        val json = AtJson.encodeToString(AmenityView.serializer(), view)
        assertTrue(""""water":"untreated"""" in json, json)
        assertTrue(""""seasonal":"summer"""" in json, json)
        assertFalse("name" in json, "no name, no field")
        assertFalse("away" in json, "a line's amenity has no away")
        assertEquals(view, AtJson.decodeFromString(AmenityView.serializer(), json))
    }

    @Test
    fun unknownKindDecodesAndIsNotKnown() {
        val json =
            """{"amenities":[{"key":"n1","kind":"boatHouse","lat":1,"lng":2,"importedAt":"2026-12-01T09:00:00Z","extra":true},""" +
                """{"key":"n2","kind":"toilets","lat":1,"lng":2,"importedAt":"2026-12-01T09:00:00Z"}]}"""
        val output = AtJson.decodeFromString(GetPlaceAmenities.Output.serializer(), json)
        assertEquals(listOf("boatHouse", "toilets"), output.amenities.map { it.kind })
        assertEquals(listOf("n2"), output.amenities.filter { AmenityKind.isKnown(it.kind) }.map { it.key })
        assertNull(output.amenities.first().details)
        assertEquals(16, AmenityKind.known.size)
        assertTrue(AmenityKind.isKnown(AmenityKind.PUT_IN_EGRESS))
    }

    @Test
    fun gradedRapidRoundTripsWithItsClassAndAbout() {
        val view =
            AmenityView(
                "n77",
                kind = AmenityKind.RAPID,
                lat = 391_000_000,
                lng = -1_090_000_000,
                importedAt = at,
                name = "Skull",
                details = AmenityDetails(whitewaterClass = 4, about = "Run left of the hole, then pull hard right."),
                along = 13_840,
                off = 12,
            )
        val json = AtJson.encodeToString(AmenityView.serializer(), view)
        assertTrue(""""kind":"rapid"""" in json, json)
        assertTrue(""""whitewaterClass":4""" in json, json)
        assertTrue(""""about":"Run left""" in json, json)
        assertEquals(view, AtJson.decodeFromString(AmenityView.serializer(), json))
    }
}
