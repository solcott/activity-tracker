package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.SelfRecordChange
import io.github.solcott.activitytracker.lexicon.AtJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** A queued change to a one-record setting, merged into the record as stored when it's sent (data/outbox). */
class SelfRecordChangeTest {
    private fun json(text: String): JsonObject = AtJson.parseToJsonElement(text).jsonObject

    private fun change(before: String?, after: String) = SelfRecordChange.of("c", "self", before?.let(::json), json(after))

    @Test
    fun aFieldRemovedInsideAnObjectIsRemovedFromTheStoredRecord() {
        val cleared = requireNotNull(change("""{"brackets":{"age":"40-49","gender":"f"}}""", """{"brackets":{"age":"40-49"}}"""))
        val stored = json("""{"brackets":{"age":"40-49","gender":"f","weight":"60-69"}}""")
        assertEquals(json("""{"brackets":{"age":"40-49","weight":"60-69"}}"""), cleared.applyTo(stored))
    }

    @Test
    fun aFieldTheBaseNeverHeldIsSetAndAnotherDevicesFieldsAreKept() {
        val set = requireNotNull(change("""{"details":{"power":"self"}}""", """{"details":{"power":"self","heartRate":"followers"}}"""))
        val stored = json("""{"details":{"power":"mutuals","calories":"self"}}""")
        assertEquals(json("""{"details":{"power":"mutuals","calories":"self","heartRate":"followers"}}"""), set.applyTo(stored))
    }

    @Test
    fun aTopLevelFieldRemovedIsRemoved() {
        val removed = requireNotNull(change("""{"visibility":"public","hidden":true}""", """{"visibility":"public"}"""))
        assertEquals(json("""{"visibility":"public"}"""), removed.applyTo(json("""{"visibility":"public","hidden":true}""")))
    }

    @Test
    fun aListChangesOnlyByTheMembersAddedAndRemoved() {
        val hid = requireNotNull(change("""{"clubs":["a","b"]}""", """{"clubs":["a","c"]}"""))
        assertEquals(json("""{"clubs":["a","d","c"]}"""), hid.applyTo(json("""{"clubs":["a","b","d"]}""")))
        val emptied = requireNotNull(change("""{"clubs":["a"]}""", """{"clubs":[]}"""))
        assertEquals(json("{}"), emptied.applyTo(json("""{"clubs":["a"]}""")))
    }

    @Test
    fun whenSavedGoesWithAnyChangeAndNothingChangedQueuesNothing() {
        assertNull(change("""{"a":1,"updatedAt":"t1"}""", """{"a":1,"updatedAt":"t1"}"""))
        val changed = requireNotNull(change("""{"a":1,"updatedAt":"t1"}""", """{"a":2,"updatedAt":"t1"}"""))
        assertEquals(json("""{"a":2,"b":3,"updatedAt":"t1"}"""), changed.applyTo(json("""{"a":1,"b":3,"updatedAt":"t0"}""")))
    }

    @Test
    fun aFirstSaveWritesTheWholeRecordAndADeleteRemovesIt() {
        val first = requireNotNull(change(null, """{"details":{"power":"self"},"clubs":["a"]}"""))
        assertEquals(json("""{"details":{"power":"self"},"clubs":["a"]}"""), first.applyTo(null))
        assertNull(SelfRecordChange.deleting("c", "self").applyTo(json("""{"a":1}""")))
    }
}
