package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ClimbingStyle
import io.github.solcott.activitytracker.lexicon.app.GradeSystem
import io.github.solcott.activitytracker.lexicon.app.RouteRecord
import io.github.solcott.activitytracker.lexicon.app.RouteSource
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.isSend
import io.github.solcott.activitytracker.lexicon.app.normalizedName
import io.github.solcott.activitytracker.lexicon.app.takesTicks
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Routes and ticks as `AtJson` writes and reads them (climbing/route-records, climbing/route-ticks). */
class RouteSerializationTest {
    private val importer = Did("did:plc:importer")
    private val crag = StrongRef(AtUri.of(importer, Nsid.FEED_SITE, "osm-way-1"), Cid("bafycrag"))
    private val routeRef = StrongRef(AtUri.of(importer, Nsid.FEED_ROUTE, "osm-node-7"), Cid("bafyroute"))

    @Test
    fun routeRoundTripsWithItsType() {
        val route =
            RouteRecord(
                crag = crag,
                name = "Return of Chris Snyder",
                style = ClimbingStyle.SPORT,
                source = RouteSource.OSM,
                license = "ODbL-1.0",
                createdAt = Instant.parse("2026-12-13T12:00:00Z"),
                grade = "5.11c",
                gradeSystem = GradeSystem.YDS,
                length = 25,
            )
        val json = AtJson.encodeToJsonElement(RouteRecord.serializer(), route).jsonObject
        assertEquals(Nsid.FEED_ROUTE, json["\$type"]?.jsonPrimitive?.content)
        assertNull(json["pitches"])
        assertEquals(route, AtJson.decodeFromJsonElement(RouteRecord.serializer(), json))
    }

    @Test
    fun tickListRoundTripsInOrder() {
        val ticks =
            listOf(
                Tick(route = routeRef, result = TickResult.ONSIGHT),
                Tick(route = routeRef, result = TickResult.REDPOINT, feltGrade = "5.11b", note = "Clipped the chains at last"),
            )
        val encoded = AtJson.encodeToString(ListSerializer(Tick.serializer()), ticks)
        assertEquals(ticks, AtJson.decodeFromString(ListSerializer(Tick.serializer()), encoded))
    }

    @Test
    fun unknownResultDecodesAndIsNoSend() {
        val json = """{"route":{"uri":"${routeRef.uri}","cid":"bafyroute"},"result":"dog","extra":1}"""
        val tick = AtJson.decodeFromString(Tick.serializer(), json)
        assertEquals("dog", tick.result)
        assertFalse(TickResult.isSend(tick.result))
        assertTrue(TickResult.isSend(TickResult.PINKPOINT))
        assertFalse(TickResult.isSend(TickResult.TOP_ROPE))
    }

    @Test
    fun onlyOutdoorClimbsTakeTicks() {
        assertTrue(ActivityRecord.takesTicks(Sport.CLIMB, null))
        assertTrue(ActivityRecord.takesTicks(Sport.CLIMB, SubSport.BOULDERING))
        assertFalse(ActivityRecord.takesTicks(Sport.CLIMB, SubSport.INDOOR))
        assertFalse(ActivityRecord.takesTicks(Sport.RUN, null))
    }

    @Test
    fun namesNormalizeIgnoringCaseSpacingAndPunctuation() {
        assertEquals(RouteRecord.normalizedName("Return of Chris Snyder"), RouteRecord.normalizedName("return-of chris  snyder."))
        assertFalse(RouteRecord.normalizedName("Chris Snyder") == RouteRecord.normalizedName("Return of Chris Snyder"))
    }

    @Test
    fun namesNormalizeIgnoringAccents() {
        assertEquals(RouteRecord.normalizedName("Cafe Crack"), RouteRecord.normalizedName("Caf\u00E9 Crack"))
        // A name typed already decomposed (e + combining acute) folds the same.
        assertEquals(RouteRecord.normalizedName("Cafe"), RouteRecord.normalizedName("Cafe\u0301"))
        assertEquals("uber", RouteRecord.normalizedName("\u00DCber"))
        assertFalse(RouteRecord.normalizedName("Cafe") == RouteRecord.normalizedName("Cafes"))
    }
}
