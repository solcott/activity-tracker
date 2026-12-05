package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.FieldChange
import io.github.solcott.activitytracker.data.activity.RecordMerge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/** Saves merged by field (data/outbox): another device's changes to other fields stay, the same field ends as the last sent. */
class RecordMergeTest {
    private fun obj(json: String) = Json.parseToJsonElement(json).jsonObject

    @Test
    fun aDiffNamesOnlyWhatChanged() {
        val base = obj("""{"visibility":"public","details":{"heartRate":"public","map":"public"},"bio":"x"}""")
        val mine = obj("""{"visibility":"public","details":{"heartRate":"self","map":"public"}}""")
        assertEquals(
            listOf(FieldChange(listOf("details", "heartRate"), JsonPrimitive("self")), FieldChange(listOf("bio"), null)),
            RecordMerge.diff(base, mine),
        )
    }

    @Test
    fun twoDevicesChangingDifferentFieldsBothStay() {
        val base = obj("""{"visibility":"public","details":{"heartRate":"public"}}""")
        val phone = RecordMerge.diff(base, obj("""{"visibility":"followers","details":{"heartRate":"public"}}"""))
        val laptop = RecordMerge.diff(base, obj("""{"visibility":"public","details":{"heartRate":"self"}}"""))

        val laptopFirst = RecordMerge.apply(RecordMerge.apply(base, laptop), phone)
        val phoneFirst = RecordMerge.apply(RecordMerge.apply(base, phone), laptop)

        val both = obj("""{"visibility":"followers","details":{"heartRate":"self"}}""")
        assertEquals(both, laptopFirst)
        assertEquals(both, phoneFirst)
    }

    @Test
    fun theSameFieldEndsAsTheLastSent() {
        val base = obj("""{"visibility":"public"}""")
        val phone = RecordMerge.diff(base, obj("""{"visibility":"followers"}"""))
        val laptop = RecordMerge.diff(base, obj("""{"visibility":"self"}"""))
        assertEquals(obj("""{"visibility":"self"}"""), RecordMerge.apply(RecordMerge.apply(base, phone), laptop))
    }

    @Test
    fun aSaveOverNothingMakesTheRecord() {
        val changes = RecordMerge.diff(null, obj("""{"${'$'}type":"x","details":{"map":"self"}}"""))
        assertEquals(obj("""{"${'$'}type":"x","details":{"map":"self"}}"""), RecordMerge.apply(null, changes))
        assertEquals(obj("""{"a":null}"""), RecordMerge.apply(JsonObject(emptyMap()), listOf(FieldChange(listOf("a"), JsonNull))))
    }
}
