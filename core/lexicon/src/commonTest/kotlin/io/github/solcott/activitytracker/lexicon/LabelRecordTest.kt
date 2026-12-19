package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.CLUB_LABEL_REASON_KEY
import io.github.solcott.activitytracker.lexicon.app.ClubLabelReason
import io.github.solcott.activitytracker.lexicon.app.clubReason
import io.github.solcott.activitytracker.lexicon.app.withClubReason
import io.github.solcott.activitytracker.lexicon.atproto.LabelRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** `com.atproto.label.record` names nothing of ours: our club's reason rides beside the label's fields (dev/module-boundaries). */
class LabelRecordTest {
    private val base = """"${'$'}type":"com.atproto.label.record","uri":"did:plc:dave","val":"!hide","cts":"2026-12-18T00:00:00Z""""

    private fun read(json: String) = AtJson.decodeFromString(LabelRecord.serializer(), json)

    @Test
    fun ourReasonIsReadAndWritten() {
        val reason = ClubLabelReason("org.atgrp.mod.defs#reasonSpam", rule = "No selling")
        val label = LabelRecord("did:plc:dave", "!hide", Instant.parse("2026-12-18T00:00:00Z")).withClubReason(reason)

        val written = AtJson.encodeToJsonElement(LabelRecord.serializer(), label).jsonObject
        assertEquals(reason, read(written.toString()).clubReason)
        assertEquals(setOf("\$type", "uri", "val", "cts", CLUB_LABEL_REASON_KEY), written.keys)
    }

    @Test
    fun anotherAppsFieldIsKeptAndWrittenBack() {
        val label = read("""{$base,"com.example.why":{"text":"spam"}}""")

        assertNull(label.clubReason)
        val written = AtJson.encodeToJsonElement(LabelRecord.serializer(), label).jsonObject
        assertEquals(JsonObject(mapOf("text" to kotlinx.serialization.json.JsonPrimitive("spam"))), written["com.example.why"])
    }

    @Test
    fun aReasonWeCantReadIsNone() {
        val label = read("""{$base,"$CLUB_LABEL_REASON_KEY":"not an object"}""")

        assertEquals("!hide", label.value)
        assertNull(label.clubReason)
    }

    @Test
    fun noReasonLeavesTheLabelAsItIs() {
        val label = LabelRecord("did:plc:dave", "!hide", Instant.parse("2026-12-18T00:00:00Z"))

        assertEquals(label, label.withClubReason(null))
    }
}
