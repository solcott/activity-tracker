package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.ActivityDefaultsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.BestEffort
import io.github.solcott.activitytracker.lexicon.app.CardPreview
import io.github.solcott.activitytracker.lexicon.app.DefaultVisibilities
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.DetailVisibilities
import io.github.solcott.activitytracker.lexicon.app.SkiRun
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.resolved
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The records of per-category detail visibility: `actor.activityDefaults` with its category defaults, and `feed.activityDetails`. */
class DetailRecordsSerializationTest {
    @Test
    fun activityDefaultsRoundTripAndResolve() {
        val record = ActivityDefaultsRecord(visibility = Visibility.MUTUALS, details = DetailVisibilities(heartRate = Visibility.SELF))
        val json = AtJson.encodeToJsonElement(ActivityDefaultsRecord.serializer(), record).jsonObject
        assertEquals(Nsid.ACTOR_ACTIVITY_DEFAULTS, json["\$type"]?.jsonPrimitive?.content)
        assertEquals("mutuals", json["visibility"]?.jsonPrimitive?.content)
        assertEquals("self", json["details"]?.jsonObject?.get("heartRate")?.jsonPrimitive?.content)
        assertEquals(record, AtJson.decodeFromJsonElement(ActivityDefaultsRecord.serializer(), json))
        val (activity, categories) = record.resolved()
        assertEquals(Visibility.MUTUALS, activity)
        assertEquals(Visibility.SELF, categories[DetailCategory.HEART_RATE])
        assertEquals(Visibility.MUTUALS, categories[DetailCategory.POWER])
        assertEquals(Visibility.SELF, categories[DetailCategory.GEAR], "gear never set starts at Only me")
        assertEquals(
            Visibility.PUBLIC,
            ActivityDefaultsRecord(details = DetailVisibilities(gear = Visibility.PUBLIC)).resolved().details[DetailCategory.GEAR],
        )

        val empty = AtJson.decodeFromString(ActivityDefaultsRecord.serializer(), """{"${'$'}type":"${Nsid.ACTOR_ACTIVITY_DEFAULTS}"}""")
        assertEquals(
            DefaultVisibilities(
                Visibility.PUBLIC,
                DetailCategory.all.associateWith { if (it == DetailCategory.GEAR) Visibility.SELF else Visibility.PUBLIC },
            ),
            empty.resolved(),
        )
        val wide = ActivityDefaultsRecord(visibility = Visibility.FOLLOWERS, details = DetailVisibilities(calories = Visibility.PUBLIC))
        assertEquals(Visibility.FOLLOWERS, wide.resolved().details[DetailCategory.CALORIES])
        assertEquals(Visibility.SELF, ActivityDefaultsRecord(visibility = "friends").resolved().activity)
    }

    @Test
    fun oldChartsDefaultIgnored() {
        val old =
            AtJson.decodeFromString(
                ActivityDefaultsRecord.serializer(),
                """{"${'$'}type":"${Nsid.ACTOR_ACTIVITY_DEFAULTS}","visibility":"public","chartsVisibility":"self"}""",
            )
        assertEquals(
            DefaultVisibilities(
                Visibility.PUBLIC,
                DetailCategory.all.associateWith { if (it == DetailCategory.GEAR) Visibility.SELF else Visibility.PUBLIC },
            ),
            old.resolved(),
        )
    }

    @Test
    fun activityDetailsRoundTrip() {
        val record =
            ActivityDetailsRecord(
                activity = AtUri("at://did:plc:alice/${Nsid.FEED_ACTIVITY}/3k"),
                createdAt = Instant.parse("2026-01-02T03:04:05Z"),
                startedAt = Instant.parse("2026-01-02T06:12:00Z"),
                polyline = "_p~iF~ps|U",
                avgHeartRate = 150,
                maxHeartRate = 181,
                avgPower = 220,
                work = 900,
                calories = 700,
                lapSpeeds = listOf(3_300, 3_400),
                depthProfile = listOf(0, 1_200, 0),
                bestEfforts = listOf(BestEffort(distance = 1_000, seconds = 230)),
            )
        val json = AtJson.encodeToJsonElement(ActivityDetailsRecord.serializer(), record).jsonObject
        assertEquals(Nsid.FEED_ACTIVITY_DETAILS, json["\$type"]?.jsonPrimitive?.content)
        assertNull(json["avgSpeed"])
        assertEquals(record, AtJson.decodeFromJsonElement(ActivityDetailsRecord.serializer(), json))
    }

    @Test
    fun feedCardPreviewsRoundTripOnTheActivity() {
        val record =
            ActivityRecord(
                sport = Sport.SKI,
                startedAt = Instant.parse("2026-01-02T06:12:00Z"),
                elapsedTime = 18_000,
                createdAt = Instant.parse("2026-01-02T12:00:00Z"),
                skiRuns = listOf(SkiRun(elapsed = 102, descent = 412)),
                cardPreview = CardPreview.RUNS,
            )
        val json = AtJson.encodeToJsonElement(ActivityRecord.serializer(), record).jsonObject
        assertEquals(CardPreview.RUNS, json["cardPreview"]?.jsonPrimitive?.content)
        assertNull(json["lapSpeeds"])
        assertEquals(record, AtJson.decodeFromJsonElement(ActivityRecord.serializer(), json))
    }
}
