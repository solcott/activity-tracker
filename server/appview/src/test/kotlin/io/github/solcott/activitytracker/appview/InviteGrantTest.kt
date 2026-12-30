package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.InviteViews
import io.github.solcott.activitytracker.appview.api.invitedRecord
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.BestEffort
import io.github.solcott.activitytracker.lexicon.app.CardSet
import io.github.solcott.activitytracker.lexicon.app.CragPick
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import io.github.solcott.activitytracker.lexicon.app.Tick
import io.github.solcott.activitytracker.lexicon.app.VenuePick
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject

/**
 * `invitedRecord`'s field allowlist checked against [InviteViews.GRANTED]: every summary field of a granted category is kept, but the laps'
 * speeds, and none of any other category; of the core fields, only the figures an invite grants. A field added to a category or to the core
 * fails here until the allowlist decides on it.
 */
class InviteGrantTest {
    /** Summary fields of a granted category an invite still leaves out. */
    private val withheld = setOf("recordedStart", "lapSpeeds", "bestEfforts")

    /** The core fields an invite grants; the rest (the description, temperature, devices, photos, dive data…) stay the inviter's. */
    private val grantedCore =
        setOf(
            "sport",
            "subSport",
            "title",
            "elapsedTime",
            "movingTime",
            "distance",
            "elevationGain",
            "elevationLoss",
            "utcOffset",
            "createdAt",
        )

    private val full =
        ActivityRecord(
            sport = "ride",
            subSport = "gravel",
            startedAt = Instant.parse("2026-10-14T07:12:34Z"),
            utcOffset = -360,
            elapsedTime = 3600,
            movingTime = 3500,
            distance = 30_000,
            elevationGain = 400,
            elevationLoss = 390,
            title = "Morning ride",
            description = "Felt strong",
            avgTemperature = 18_000,
            device = "Edge",
            createdAt = Instant.parse("2026-10-14T08:20:00Z"),
            polyline = "_p~iF~ps|U_ulLnnqC",
            polylineGaps = listOf(1),
            avgSpeed = 8_000,
            maxSpeed = 15_000,
            lapSpeeds = listOf(7_000, 9_000),
            bestEfforts = listOf(BestEffort(distance = 1_000, seconds = 250)),
            avgHeartRate = 140,
            maxHeartRate = 170,
            avgCadence = 85,
            maxCadence = 110,
            avgPower = 200,
            maxPower = 600,
            normalizedPower = 220,
            work = 720_000,
            calories = 800,
            // Copied by nobody: the copy is the invitee's own entry (feed/figure-corrections).
            typedFigures = listOf("distance", "avgHeartRate", "avgPower", "calories", "lengths"),
            recordedDistance = 29_000,
            recordedPoolLength = 2_286,
            // Nor is that its start was corrected (feed/time-correction): the copy takes the right one.
            recordedStart = RecordedStart(at = Instant.parse("2026-10-01T00:00:00Z")),
            gear = listOf(AtUri("at://did:plc:alice/app.activitytracker.gear.item/3kg")),
            depthProfile = listOf(0, 1000),
            heartRateProfile = listOf(120, 150),
            powerProfile = listOf(180, 240),
            setPreview = listOf(CardSet(exercise = "squat", reps = 10, weight = 90_000)),
            setCount = 1,
            setVolume = 900_000,
            lengthTimes = listOf(30, 31),
            lengthRests = listOf(1),
            lengthCount = 2,
            crag = CragPick(site = AtUri("at://did:plc:importer/app.activitytracker.feed.site/3kc")),
            venue = VenuePick(site = AtUri("at://did:plc:importer/app.activitytracker.feed.site/3kv")),
            ticks =
                listOf(
                    Tick(
                        StrongRef(AtUri("at://did:plc:importer/app.activitytracker.feed.route/3kr"), Cid("bafyroute")),
                        result = "redpoint",
                    ),
                ),
        )

    @Test
    fun everySummaryFieldFollowsItsCategory() {
        val invited = invitedRecord(full)
        for (field in DetailCategory.SUMMARY_FIELDS) {
            if (field.name == "startedAt") continue // Always set; checked exactly below.
            assertTrue(field.isSet(full), "${field.name} is set on the fixture")
            val expected = field.category in InviteViews.GRANTED && field.name !in withheld
            assertEquals(expected, field.isSet(invited), "${field.name} (${field.category})")
        }
        assertEquals(full.startedAt, invited.startedAt, "the exact start, which Start time grants")
    }

    @Test
    fun onlyTheGrantedCoreFieldsAreKept() {
        val keys = AtJson.encodeToJsonElement(ActivityRecord.serializer(), invitedRecord(full)).jsonObject.keys - "\$type"
        val categorised = DetailCategory.SUMMARY_FIELDS.associate { it.name to it.category }
        val core = keys.filterNot { it in categorised }.toSet()
        assertEquals(grantedCore, core)
        assertTrue(core.all { it in DetailCategory.CORE_RECORD_FIELDS }, "every kept field outside a category is core: $core")
        assertTrue((keys - core).all { categorised[it] in InviteViews.GRANTED }, "every kept categorised field is granted: $keys")
    }
}
