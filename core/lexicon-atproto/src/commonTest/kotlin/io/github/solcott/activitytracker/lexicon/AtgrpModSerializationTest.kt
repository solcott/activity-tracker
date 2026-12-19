package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.atgrp.LabelerPolicies
import io.github.solcott.activitytracker.lexicon.atgrp.LabelerRecord
import io.github.solcott.activitytracker.lexicon.atgrp.ModEvent
import io.github.solcott.activitytracker.lexicon.atgrp.ModReasonType
import io.github.solcott.activitytracker.lexicon.atgrp.QuerySubjectHistory
import io.github.solcott.activitytracker.lexicon.atgrp.QuerySubjects
import io.github.solcott.activitytracker.lexicon.atgrp.SubmitReport
import io.github.solcott.activitytracker.lexicon.atproto.LabelRecord
import io.github.solcott.activitytracker.lexicon.atproto.LabelSeverity
import io.github.solcott.activitytracker.lexicon.atproto.LabelValueDefinition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.time.Instant
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class AtgrpModSerializationTest {
    private val at = Instant.parse("2026-12-01T10:00:00Z")

    @Test
    fun labelRecordRoundTripsWithItsTypeAndValKey() {
        val label = LabelRecord("at:space/did:plc:club/app.activitytracker.space.clubDiscussion/self/did:plc:bob/x/y", "!hide", at)
        val json = AtJson.encodeToJsonElement(LabelRecord.serializer(), label).jsonObject
        assertEquals("com.atproto.label.record", json["\$type"]?.jsonPrimitive?.content)
        assertEquals("!hide", json["val"]?.jsonPrimitive?.content)
        assertFalse("exp" in json)
        assertEquals(label, AtJson.decodeFromJsonElement(LabelRecord.serializer(), json))
    }

    @Test
    fun labelerRecordKeepsDefinitions() {
        val labeler =
            LabelerRecord(
                LabelerPolicies(
                    listOf("!hide", "off-topic"),
                    labelValueDefinitions = listOf(LabelValueDefinition("off-topic", LabelSeverity.INFORM, "none")),
                ),
                reasonTypes = listOf(ModReasonType.RUDE),
            )
        val text = AtJson.encodeToString(LabelerRecord.serializer(), labeler)
        assertEquals(labeler, AtJson.decodeFromString(LabelerRecord.serializer(), text))
        assertFalse("subjectTypes" in text, text)
    }

    @Test
    fun historyDecodesKnownAndUnknownEvents() {
        val body =
            """
            {"events":[
              {"eventId":"1","createdAt":"2026-11-30T10:00:00Z","subject":"at:space/x","event":{"${'$'}type":"org.atgrp.mod.defs#reportEvent","reasonType":"org.atgrp.mod.defs#reasonRude","reason":"mean"}},
              {"eventId":"2","createdAt":"2026-11-30T11:00:00Z","subject":"at:space/x","event":{"${'$'}type":"org.atgrp.mod.defs#statusEvent","status":"resolved"}},
              {"eventId":"3","createdAt":"2026-11-30T12:00:00Z","subject":"at:space/x","event":{"${'$'}type":"org.atgrp.mod.defs#somethingNew","x":1}}
            ],
            "record":{"uri":"at:space/x","cid":"bafy","value":{"text":"hi"},"createdAt":"2026-11-30T09:00:00Z","takenDown":false}}
            """
                .trimIndent()
        val history = AtJson.decodeFromString(QuerySubjectHistory.Output.serializer(), body)
        assertEquals(ModEvent.Report(ModReasonType.RUDE, reason = "mean"), history.events[0].event)
        assertIs<ModEvent.Status>(history.events[1].event)
        assertIs<ModEvent.Unknown>(history.events[2].event)
        val again = AtJson.encodeToString(QuerySubjectHistory.Output.serializer(), history)
        assertEquals(history, AtJson.decodeFromString(QuerySubjectHistory.Output.serializer(), again))
    }

    @Test
    fun queueAndReportShapes() {
        val queue =
            AtJson.decodeFromString(
                QuerySubjects.Output.serializer(),
                """{"subjects":[{"subject":"did:plc:bob","status":"open","createdAt":"2026-11-30T10:00:00Z",""" +
                    """"updatedAt":"2026-11-30T10:00:00Z","reportCount":2}]}""",
            )
        assertEquals(2, queue.subjects.single().reportCount)
        val input = SubmitReport.Input(Did("did:plc:club"), subject = "did:plc:bob", reasonType = ModReasonType.SPAM)
        val json = AtJson.encodeToJsonElement(SubmitReport.Input.serializer(), input).jsonObject
        assertFalse("rule" in json)
        assertEquals(ModReasonType.SPAM, json["reasonType"]?.jsonPrimitive?.content)
    }
}
