package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The record validator's schemas the generator writes (data/record-validation). */
class SchemaWriterTest {
    private val dir: File = createTempDirectory("lexicons").toFile()

    @AfterTest fun cleanUp() = dir.deleteRecursively().let {}

    private fun lexicon(id: String, defs: String) {
        dir.resolve(id.replace('.', '/') + ".json")
            .apply { parentFile.mkdirs() }
            .writeText("""{"lexicon": 1, "id": "$id", "defs": $defs}""")
    }

    /** Overrides owning `com.example`, with `org.up` a dependency's, as `:core-lexicon` reads ours with the upstream module's. */
    private fun writer(schemas: String? = "com.example.Schemas"): SchemaWriter {
        val own =
            Overrides.parse(
                """{"packages": {"com.example": "com.example"}${schemas?.let { """, "schemas": "$it"""" }.orEmpty()}}""",
            )
        val upstream = Overrides.parse("""{"packages": {"org.up": "org.up"}, "external": {"org.up.gone": "kotlin.String"}}""")
        return SchemaWriter(LexiconSet.load(dir), own.withDependencies(listOf(upstream)))
    }

    private fun setUp() {
        lexicon(
            "com.example.post",
            """{"main": {"type": "record", "key": "tid", "record": {"type": "object", "required": ["text"], "properties": {
                "text": {"type": "string", "maxGraphemes": 300, "maxLength": 3000},
                "embed": {"type": "union", "refs": ["org.up.ref", "#image"]},
                "rating": {"type": "integer", "enum": [1, 2, 3]}}}},
              "image": {"type": "object", "properties": {"blob": {"type": "blob", "accept": ["image/*"], "maxSize": 1000}}},
              "unused": {"type": "object", "properties": {}}}""",
        )
        lexicon(
            "org.up.ref",
            """{"main": {"type": "object", """ +
                """"properties": {"uri": {"type": "string", "format": "at-uri"}, """ +
                """"back": {"type": "ref", "ref": "com.example.defs#used"}}}}""",
        )
        lexicon("org.up.only", """{"main": {"type": "record", "key": "tid", "record": {"type": "object", "properties": {}}}}""")
        lexicon("com.example.defs", """{"used": {"type": "string", "format": "did"}, "unreached": {"type": "string"}}""")
    }

    @Test
    fun `writes the owned defs a record reaches, through other modules' defs`() {
        setUp()
        val (reached, _) = writer().reached()
        assertEquals(
            listOf("com.example.defs#used", "com.example.post", "com.example.post#image", "org.up.only", "org.up.ref"),
            reached.map { it.toString() },
        )
        val defs = writer().defs()
        assertEquals(listOf("com.example.defs#used", "com.example.post", "com.example.post#image"), defs.keys.toList())
        assertEquals("""{"type":"string","format":"did"}""", defs.getValue("com.example.defs#used").toString())
        assertEquals(
            """{"type":"record","record":{"type":"object","properties":{"text":{"type":"string","maxLength":3000,"maxGraphemes":300},""" +
                """"embed":{"type":"union","refs":["org.up.ref","com.example.post#image"]},"rating":{"type":"integer","enum":[1,2,3]}},""" +
                """"required":["text"]}}""",
            defs.getValue("com.example.post").toString(),
        )
        assertEquals(
            """{"type":"object","properties":{"blob":{"type":"blob","accept":["image/*"],"maxSize":1000}}}""",
            defs.getValue("com.example.post#image").toString(),
        )
    }

    @Test
    fun `the file holds the defs deflated for SchemaJson`() {
        setUp()
        val code = writer().file().toString()
        assertTrue("SchemaJson.deflated(" in code, code)
        assertTrue("com.example.post" !in code, "the JSON is deflated: $code")
        assertTrue("RecordSchema(" !in code, code)
    }

    @Test
    fun `long schemas are split under the JVM's limit on one constant`() {
        lexicon(
            "com.example.big",
            """{"main": {"type": "record", "key": "tid", "record": {"type": "object", "properties": {""" +
                // Names deflate can't shorten much, so the text passes one constant.
                Random(1).let { random ->
                    (0 until 2_000).joinToString(",") {
                        """"f${random.nextLong()}": {"type": "string", "maxLength": ${random.nextInt()}}"""
                    }
                } +
                "}}}}",
        )
        val code = writer().file().toString()
        assertTrue(Regex(""""[^"\n]{16001,}""").find(code) == null, "a string longer than one chunk")
        assertTrue(Regex(""""[^"\n]{16000}"""").find(code) != null, "no full chunk: the test wrote too little")
    }

    @Test
    fun `an external def a record reaches is unchecked in the module that owns it`() {
        lexicon(
            "org.up.rec",
            """{"main": {"type": "record", "key": "tid", "record": {"type": "object", """ +
                """"properties": {"x": {"type": "ref", "ref": "org.up.gone"}}}}}""",
        )
        val upstream =
            Overrides.parse(
                """{"packages": {"org.up": "org.up"}, "external": {"org.up.gone": "kotlin.String"}, "schemas": "org.up.Schemas"}""",
            )
        assertEquals("""{"type":"unchecked"}""", SchemaWriter(LexiconSet.load(dir), upstream).defs().getValue("org.up.gone").toString())
    }

    @Test
    fun `a format the validator doesn't know is a problem`() {
        lexicon(
            "com.example.odd",
            """{"main": {"type": "record", "key": "tid", "record": {"type": "object", """ +
                """"properties": {"x": {"type": "string", "format": "colour"}}}}}""",
        )
        val writer = writer()
        writer.file()
        assertEquals(listOf("string format colour: the record validator doesn't know it"), writer.problems)
    }

    @Test
    fun `overrides without schemas write none`() {
        setUp()
        assertNull(writer(schemas = null).file())
    }
}
