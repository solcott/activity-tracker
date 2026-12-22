package io.github.solcott.activitytracker.tools.lexicon

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

class LexiconGuidelinesTest {
    private val image = """{"type": "blob", "accept": ["image/webp"]}"""
    private val alt = """"alt": {"type": "string"}"""

    private fun doc(id: String, defs: String) =
        LexiconParser.parse(Json.parseToJsonElement("""{"lexicon": 1, "id": "$id", "defs": {$defs}}""").jsonObject, "$id.json")

    private fun record(properties: String) = """"main": {"type": "record", "record": {"type": "object", "properties": {$properties}}}"""

    private fun findings(defs: String, fields: String = "", id: String = "com.example.thing"): List<String> {
        val overrides = Overrides.parse("""{"packages": {"com.example": "x"}, "defs": {"com.example.thing": {"fields": {$fields}}}}""")
        return LexiconGuidelines(LexiconSet(listOf(doc(id, defs))), overrides).run()
    }

    private val closed = """{"type": "union", "refs": ["#a"], "closed": true}"""

    @Test
    fun `a closed union of ours is reported by def and field`() {
        val found =
            findings(""""part": {"type": "object", "properties": {"shape": $closed, "list": {"type": "array", "items": $closed}}}""")
        assertEquals(listOf("com.example.thing#part.list[]", "com.example.thing#part.shape"), found.map { it.substringBefore(": ") })
    }

    @Test
    fun `a closed union in a method's body is reported`() {
        val body = """{"encoding": "application/json", "schema": {"type": "object", "properties": {"shape": $closed}}}"""
        val found = findings(""""main": {"type": "procedure", "input": $body}""")
        assertEquals(listOf("com.example.thing.input.shape"), found.map { it.substringBefore(": ") })
    }

    @Test
    fun `an open union and an upstream closed one pass`() {
        assertEquals(emptyList(), findings(record(""""shape": {"type": "union", "refs": ["#a"]}""")))
        val upstream = findings(record(""""shape": $closed, "photo": $image"""), id = "org.other.thing")
        assertEquals(emptyList(), upstream)
    }

    @Test
    fun `an image without alt text is reported, alone, in a list and with no accept`() {
        val fields = """"photo": $image, "photos": {"type": "array", "items": $image}, "any": {"type": "blob"}"""
        val found = findings(record(fields))
        assertEquals(listOf("any", "photo", "photos").map { "com.example.thing.$it" }, found.map { it.substringBefore(": ") })
    }

    @Test
    fun `an image with alt text, a ref to one and a file that isn't an image pass`() {
        val shared = """"image": {"type": "object", "properties": {"image": $image, $alt}}"""
        val file = """{"type": "blob", "accept": ["application/json"]}"""
        assertEquals(emptyList(), findings(record(""""photo": {"type": "ref", "ref": "#image"}, "data": $file""") + ", " + shared))
    }

    @Test
    fun `a decorative image passes with its reason and is refused without one`() {
        val avatar = record(""""avatar": $image""")
        assertEquals(emptyList(), findings(avatar, """"avatar": {"decorative": true, "reason": "Beside the name."}"""))
        assertFailsWith<IllegalArgumentException> { findings(avatar, """"avatar": {"decorative": true}""") }
    }

    @Test
    fun `an exemption for a field that is gone or has alt text is stale`() {
        val exempt = """"avatar": {"decorative": true, "reason": "Beside the name."}"""
        val stale = listOf("com.example.thing.avatar: stale override: decorative names no image without alt")
        assertEquals(stale, findings(record(""""name": {"type": "string"}"""), exempt))
        assertEquals(stale, findings(record(""""avatar": $image, $alt"""), exempt))
    }
}
