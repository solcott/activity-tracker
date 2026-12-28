package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.CardSet
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject

// The small summaries an activity's picture is drawn from (feed/effort-pictures), from untrusted records: cut to the lexicon's limits,
// nothing negative, and never a reason to lose the activity.

/** The summary fields by serial name, on an activity and (those in a category) on its details. */
private val PICTURE_FIELDS =
    setOf(
        "setPreview",
        "setCount",
        "setVolume",
        "lengthTimes",
        "lengthRests",
        "lengthCount",
        "heartRateProfile",
        "powerProfile",
        "lapSpeeds",
        "depthProfile",
        "skiRuns",
        "cardPreview",
    )

/** [json] as a record, without any picture summary that doesn't decode; one broken elsewhere still throws. */
internal fun <T> decodeKeepingReadablePictures(serializer: KSerializer<T>, json: JsonObject): T =
    try {
        AtJson.decodeFromJsonElement(serializer, json)
    } catch (e: SerializationException) {
        val held = json.filterKeys { it in PICTURE_FIELDS }
        if (held.isEmpty()) throw e
        val rest = JsonObject(json - held.keys)
        AtJson.decodeFromJsonElement(serializer, rest)
        val readable = held.filter { (name, value) ->
            try {
                AtJson.decodeFromJsonElement(serializer, JsonObject(rest + (name to value)))
                true
            } catch (_: SerializationException) {
                false
            }
        }
        AtJson.decodeFromJsonElement(serializer, JsonObject(rest + readable))
    }

internal fun boundedPictures(record: ActivityRecord): ActivityRecord {
    val times = record.lengthTimes?.take(ActivityRecord.MAX_LENGTH_TIMES)?.map { it.coerceAtLeast(0) }
    return record.copy(
        setPreview = record.setPreview?.take(ActivityRecord.MAX_SET_PREVIEW)?.map(::boundedSet),
        setCount = record.setCount?.takeIf { it >= 0 },
        setVolume = record.setVolume?.takeIf { it >= 0 },
        lengthTimes = times,
        lengthRests = record.lengthRests?.filter { it in times.orEmpty().indices }?.distinct()?.sorted(),
        lengthCount = record.lengthCount?.takeIf { it >= 0 },
        heartRateProfile = boundedProfile(record.heartRateProfile),
        powerProfile = boundedProfile(record.powerProfile),
    )
}

internal fun boundedPictures(record: ActivityDetailsRecord): ActivityDetailsRecord =
    record.copy(
        setPreview = record.setPreview?.take(ActivityRecord.MAX_SET_PREVIEW)?.map(::boundedSet),
        setCount = record.setCount?.takeIf { it >= 0 },
        setVolume = record.setVolume?.takeIf { it >= 0 },
        heartRateProfile = boundedProfile(record.heartRateProfile),
        powerProfile = boundedProfile(record.powerProfile),
    )

private fun boundedSet(set: CardSet) =
    CardSet(
        category = set.category?.take(CardSet.MAX_CATEGORY_LENGTH),
        exercise = set.exercise?.take(CardSet.MAX_EXERCISE_LENGTH),
        reps = set.reps?.takeIf { it >= 0 },
        weight = set.weight?.takeIf { it >= 0 },
    )

private fun boundedProfile(values: List<Int>?): List<Int>? =
    values?.take(ActivityRecord.MAX_HEART_RATE_PROFILE)?.map { it.coerceAtLeast(0) }
