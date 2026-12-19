package io.github.solcott.activitytracker.tools.lexicon

import io.github.solcott.activitytracker.tools.lexicon.LexiconChange.Kind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LexiconChangesTest {
    private fun record(properties: String, required: String = "\"name\"", extra: String = "") =
        """
        {"lexicon": 1, "id": "community.lexicon.calendar.event", "description": "An event.",
         "defs": {"main": {"type": "record", "key": "tid", "record": {"type": "object", "required": [$required],
           "properties": {"name": {"type": "string", "maxGraphemes": 100}$properties}}}$extra}}
        """

    private fun verdict(old: String, new: String) = LexiconChange.verdict(LexiconChange.between(old, new))

    @Test
    fun `the same file says nothing`() {
        assertNull(verdict(record(""), record("")))
    }

    @Test
    fun `a new optional field is additive`() {
        val changes = LexiconChange.between(record(""), record(""", "place": {"type": "ref", "ref": "#place"}"""))
        assertEquals(Kind.ADDITIVE, LexiconChange.verdict(changes))
        assertEquals("main.record.place: new field", changes.single().toString())
    }

    @Test
    fun `a new required field is breaking, reported once`() {
        val changes = LexiconChange.between(record(""), record(""", "starts": {"type": "string"}""", """"name", "starts""""))
        assertEquals(Kind.BREAKING, LexiconChange.verdict(changes))
        assertEquals(1, changes.size, changes.toString())
    }

    @Test
    fun `an optional field made required is breaking`() {
        val field = """, "mode": {"type": "string"}"""
        assertEquals(Kind.BREAKING, verdict(record(field), record(field, """"name", "mode"""")))
    }

    @Test
    fun `only descriptions changing is wording`() {
        assertEquals(Kind.WORDING, verdict(record(""), record("").replace("An event.", "A calendar event.")))
    }

    @Test
    fun `a removed field, a retyped one and a changed record key are breaking`() {
        val field = """, "mode": {"type": "string"}"""
        assertEquals(Kind.BREAKING, verdict(record(field), record("")))
        assertEquals(Kind.BREAKING, verdict(record(field), record(""", "mode": {"type": "integer"}""")))
        assertEquals(Kind.BREAKING, verdict(record(""), record("").replace("\"tid\"", "\"any\"")))
    }

    @Test
    fun `a loosened limit is additive and a tightened one breaking`() {
        assertEquals(Kind.ADDITIVE, verdict(record(""), record("").replace("100", "300")))
        assertEquals(Kind.BREAKING, verdict(record(""), record("").replace("100", "50")))
    }

    @Test
    fun `known values and open union members are additive, enum values and closed union members breaking`() {
        fun field(json: String) = """, "f": $json"""
        assertEquals(
            Kind.ADDITIVE,
            verdict(
                record(field("""{"type": "string", "knownValues": ["a"]}""")),
                record(field("""{"type": "string", "knownValues": ["a", "b"]}""")),
            ),
        )
        assertEquals(
            Kind.ADDITIVE,
            verdict(record(field("""{"type": "union", "refs": ["#a"]}""")), record(field("""{"type": "union", "refs": ["#a", "#b"]}"""))),
        )
        assertEquals(
            Kind.BREAKING,
            verdict(record(field("""{"type": "string", "enum": ["a"]}""")), record(field("""{"type": "string", "enum": ["a", "b"]}"""))),
        )
        assertEquals(
            Kind.BREAKING,
            verdict(
                record(field("""{"type": "union", "closed": true, "refs": ["#a"]}""")),
                record(field("""{"type": "union", "closed": true, "refs": ["#a", "#b"]}""")),
            ),
        )
    }

    @Test
    fun `a new def is additive and the worst change decides`() {
        val def = """, "place": {"type": "object", "properties": {}}"""
        assertEquals(Kind.ADDITIVE, verdict(record(""), record("", extra = def)))
        val changes = LexiconChange.between(record(""), record("", extra = def).replace("100", "50").replace("An event.", "Events."))
        assertEquals(Kind.BREAKING, LexiconChange.verdict(changes))
        assertTrue(changes.map { it.kind }.containsAll(Kind.entries), changes.toString())
    }
}
