package io.github.solcott.activitytracker.lexicon.validation

import io.github.solcott.activitytracker.lexicon.AtJson
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import no.synth.kmpzlib.Deflater
import no.synth.kmpzlib.ZlibFormat

/** The generated schemas' JSON, read back into the validator's model (data/record-validation). */
class SchemaJsonTest {
    private val post = "com.example.post"

    private val json =
        listOf(
                """{"$post":{"type":"record","record":{"type":"object","properties":{"text":{"type":"string","maxLength":30,"maxGra""",
                """phemes":5},"at":{"type":"string","format":"datetime"},"kind":{"type":"string","enum":["run","ride"]},""" +
                    """"count":{"type":"integer","minimum":0,"maximum":10,"enum":[1,2]},"flag":{"type":"boolean","const":true},""" +
                    """"tags":{"type":"array","items":{"type":"string"},"minLength":1,"maxLength":2},""" +
                    """"raw":{"type":"bytes","maxLength":2},""" +
                    """"link":{"type":"cid-link"},"pic":{"type":"blob","accept":["image/png"],"maxSize":1000},""" +
                    """"embed":{"type":"union","refs":["$post#image"],"closed":true},"image":{"type":"ref","ref":"$post#image"},""" +
                    """"data":{"type":"unknown"},"note":{"type":"string"}},"required":["text"],"nullable":["note"]}},""" +
                    """"$post#image":{"type":"object","properties":{}},"$post#spam":{"type":"token"},"org.gone":{"type":"unchecked"}}""",
            )
            .joinToString("")

    private val schemas = SchemaJson.schemas(json)

    @Test
    fun `the fingerprint changes only with the schemas`() {
        assertEquals(schemas.fingerprint, SchemaJson.schemas(json).fingerprint)
        val wider = SchemaJson.schemas(json.replace("""["image/png"]""", """["image/png","image/webp"]"""))
        assertNotEquals(schemas.fingerprint, wider.fingerprint)
        val other = SchemaJson.schemas("""{"com.example.other":{"type":"token"}}""")
        assertNotEquals((schemas + other).fingerprint, (wider + other).fingerprint, "joined schemas change with either part")
    }

    @Test
    fun `reads every kind of def`() {
        val record = assertIs<RecordSchema>(schemas.defs[post]).record
        assertEquals(setOf("text"), record.required)
        assertEquals(setOf("note"), record.nullable)
        val text = assertIs<StringSchema>(record.properties["text"])
        assertEquals(30 to 5, text.maxLength to text.maxGraphemes)
        assertEquals(StringFormat.Datetime, assertIs<StringSchema>(record.properties["at"]).format)
        assertEquals(listOf("run", "ride"), assertIs<StringSchema>(record.properties["kind"]).enum)
        val count = assertIs<IntegerSchema>(record.properties["count"])
        assertEquals(listOf(0L, 10L, null), listOf(count.minimum, count.maximum, count.const))
        assertEquals(listOf(1L, 2L), count.enum)
        assertEquals(true, assertIs<BooleanSchema>(record.properties["flag"]).const)
        val tags = assertIs<ArraySchema>(record.properties["tags"])
        assertEquals(1 to 2, tags.minLength to tags.maxLength)
        assertIs<StringSchema>(tags.items)
        assertEquals(2, assertIs<BytesSchema>(record.properties["raw"]).maxLength)
        assertIs<CidLinkSchema>(record.properties["link"])
        val pic = assertIs<BlobSchema>(record.properties["pic"])
        assertEquals(listOf("image/png") to 1000L, pic.accept to pic.maxSize)
        val embed = assertIs<UnionSchema>(record.properties["embed"])
        assertTrue(embed.closed)
        assertEquals("$post#image", assertIs<RefSchema>(record.properties["image"]).ref)
        assertIs<UnknownSchema>(record.properties["data"])
        assertIs<TokenSchema>(schemas.defs["$post#spam"])
        assertIs<UncheckedSchema>(schemas.defs["org.gone"])
    }

    @Test
    fun `validates with what it read`() {
        fun record(json: String) = AtJson.parseToJsonElement(json)
        assertNull(schemas.validate(post, record("""{"${'$'}type":"$post","text":"hi","note":null}""")))
        assertEquals(Rule.Required, schemas.validate(post, record("""{"${'$'}type":"$post"}"""))?.rule)
    }

    @Test
    fun `reads the schemas deflated and split as the generator writes them`() {
        val bytes = json.encodeToByteArray()
        val output = ByteArray(bytes.size + 64)
        val deflater = Deflater(9, ZlibFormat.RAW)
        val size = deflater.deflate(bytes, 0, bytes.size, output, 0, output.size, true).bytesProduced
        val text = Base64.encode(output.copyOf(size))
        val read = SchemaJson.deflated(text.take(10), text.drop(10))
        assertEquals(schemas.defs.keys, read.defs.keys)
        assertEquals(Rule.Required, read.validate(post, AtJson.parseToJsonElement("""{"${'$'}type":"$post"}"""))?.rule)
    }
}
