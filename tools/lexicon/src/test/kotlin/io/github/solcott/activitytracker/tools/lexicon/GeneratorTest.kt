package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * The generator over the fixture lexicons in `src/test/resources/generator`, against the golden files in `expected/` beside them. After an
 * intended change to the output, rewrite the golden files with `UPDATE_GOLDEN=1 ./gradlew :tools-lexicon:test` and read the diff.
 */
class GeneratorTest {
    private val fixture = File("src/test/resources/generator")
    private val dir: File = createTempDirectory("lexicons").toFile()

    @AfterTest fun cleanUp() = dir.deleteRecursively().let {}

    @Test
    fun `the fixture lexicons generate the golden files`() {
        val out = createTempDirectory("generated").toFile()
        try {
            Generator(LexiconSet.load(fixture.resolve("lexicons")), Overrides.load(fixture.resolve("overrides.json"))).writeTo(out)
            val expected = fixture.resolve("expected")
            if (System.getenv("UPDATE_GOLDEN") == "1") {
                expected.deleteRecursively()
                out.copyRecursively(expected)
            }
            assertEquals(texts(expected), texts(out))
        } finally {
            out.deleteRecursively()
        }
    }

    @Test
    fun `the detekt config lists every top-level generated type`() {
        val generator = Generator(LexiconSet.load(fixture.resolve("lexicons")), Overrides.load(fixture.resolve("overrides.json")))
        val types = generator.detektTypes().lines().filter { it.startsWith("      - ") }.map { it.removePrefix("      - ") }
        val expected = texts(fixture.resolve("expected")).keys.map { it.removeSuffix(".kt").replace('/', '.') }
        assertEquals(expected.sorted(), types)
        assertTrue("  NameGeneratedLexiconArguments:\n    types:\n" in generator.detektTypes())
    }

    private fun texts(root: File): Map<String, String> =
        root.walk().filter { it.isFile }.associate { it.relativeTo(root).invariantSeparatorsPath to it.readText() }.toSortedMap()

    private fun lexicon(id: String, defs: String) {
        dir.resolve(id.replace('.', '/') + ".json")
            .apply { parentFile.mkdirs() }
            .writeText("""{"lexicon": 1, "id": "$id", "defs": $defs}""")
    }

    private fun generate(defs: String = "{}"): String {
        val overrides = Overrides.parse("""{"packages": {"com.example": "com.example"}, "generated": ["com.example"], "defs": $defs}""")
        return Generator(LexiconSet.load(dir), overrides).files().joinToString("\n") { it.toString() }
    }

    /** Each generated top-level type's code by its simple name, with [defs] as overrides and [keep] as `keepUnknownFields`. */
    private fun generateByType(defs: String = "{}", keep: String = "[\"com.example\"]"): Map<String, String> {
        val overrides =
            Overrides.parse(
                """{"packages": {"com.example": "com.example"}, "generated": ["com.example"], "keepUnknownFields": $keep, "defs": $defs}""",
            )
        return Generator(LexiconSet.load(dir), overrides).files().associate { it.name to it.toString() }
    }

    private fun keepsUnknown(code: String?): Boolean = code != null && "unknownFields" in code

    @Test
    fun `records in a listed namespace and the objects they reach keep unknown fields`() {
        lexicon(
            "com.example.run",
            """{"main": {"type": "record", "key": "tid", "record": {"type": "object", "properties": {""" +
                """"lap": {"type": "ref", "ref": "com.example.defs#lap"}, """ +
                """"splits": {"type": "array", "items": {"type": "ref", "ref": "com.example.defs#split"}}, """ +
                """"media": {"type": "union", "refs": ["com.example.defs#photo"]}}}}}""",
        )
        lexicon(
            "com.example.defs",
            """{"lap": {"type": "object", "properties": {"n": {"type": "integer"}, "pace": {"type": "ref", "ref": "#pace"}}}, """ +
                """"pace": {"type": "object", "properties": {"s": {"type": "integer"}}}, """ +
                """"split": {"type": "object", "properties": {"m": {"type": "integer"}}}, """ +
                """"photo": {"type": "object", "properties": {"alt": {"type": "string"}}}, """ +
                """"runView": {"type": "object", "properties": {"uri": {"type": "string"}}}}""",
        )
        val types = generateByType()
        listOf("RunRecord", "Lap", "Pace", "Split", "Photo").forEach { assertTrue(keepsUnknown(types[it]), "$it: ${types.keys}") }
        assertTrue(!keepsUnknown(types["RunView"]), types["RunView"])
    }

    @Test
    fun `records outside the listed namespaces keep only what their override says`() {
        lexicon(
            "com.example.run",
            """{"main": {"type": "record", "key": "tid", "record": {"type": "object", "properties": {"a": {"type": "string"}}}}}""",
        )
        assertTrue(!keepsUnknown(generateByType(keep = "[]")["RunRecord"]))
        val kept = generateByType("""{"com.example.run": {"keepUnknownFields": true, "reason": "Other apps add fields."}}""", "[]")
        assertTrue(keepsUnknown(kept["RunRecord"]))
    }

    @Test
    fun `a record opted out keeps nothing`() {
        lexicon(
            "com.example.run",
            """{"main": {"type": "record", "key": "tid", "record": {"type": "object", "properties": {"a": {"type": "string"}}}}}""",
        )
        val types = generateByType("""{"com.example.run": {"keepUnknownFields": false, "reason": "Only ever created, never edited."}}""")
        assertTrue(!keepsUnknown(types["RunRecord"]))
    }

    @Test
    fun `an opt-out needs a reason`() {
        assertFailsWith<IllegalArgumentException> {
            Overrides.parse("""{"keepUnknownFields": ["com.example"], "defs": {"com.example.run": {"keepUnknownFields": false}}}""")
        }
    }

    @Test
    fun `a def a hand-written union lists writes its type`() {
        lexicon("com.example.view", """{"main": {"type": "object", "properties": {"a": {"type": "string"}}}}""")
        lexicon(
            "org.other.list",
            """{"main": {"type": "object", "properties": {"items": {"type": "array", "items": """ +
                """{"type": "union", "refs": ["com.example.view"]}}}}}""",
        )
        val code = generate()
        assertTrue("public val type: String = TYPE" in code && "const val TYPE: String = \"com.example.view\"" in code, code)
    }

    @Test
    fun `a def no union lists writes no type`() {
        lexicon("com.example.view", """{"main": {"type": "object", "properties": {"a": {"type": "string"}}}}""")
        val code = generate()
        assertTrue("TYPE" !in code, code)
    }

    @Test
    fun `a property named self needs another name`() {
        lexicon("com.example.thing", """{"main": {"type": "object", "properties": {"self": {"type": "string"}}}}""")
        val error = assertFailsWith<IllegalStateException> { generate() }
        assertTrue("com.example.thing.self: a property named self can't reach Swift" in error.message.orEmpty(), error.message)
    }

    @Test
    fun `a property renamed keeps its serial name`() {
        lexicon("com.example.thing", """{"main": {"type": "object", "properties": {"self": {"type": "string"}}}}""")
        val code = generate("""{"com.example.thing": {"fields": {"self": {"property": "link", "reason": "Swift."}}}}""")
        assertTrue("@SerialName(\"self\")" in code && "val link: String?" in code, code)
    }

    @Test
    fun `an unread field has no property, even a union of defs not generated here`() {
        lexicon(
            "com.example.thing",
            """{"main": {"type": "object", "properties": {"a": {"type": "string"}, "labels": {"type": "union", """ +
                """"refs": ["com.atproto.label.defs#selfLabels"]}}}}""",
        )
        val code = generate("""{"com.example.thing": {"fields": {"labels": {"unread": true, "reason": "Not read."}}}}""")
        assertTrue("val a: String?" in code && "labels" !in code.lowercase(), code)
    }

    @Test
    fun `a new optional field is nullable and defaults to null`() {
        lexicon(
            "com.example.thing",
            """{"main": {"type": "object", "required": ["a"], "properties": {"a": {"type": "string"}, "b": {"type": "boolean"}}}}""",
        )
        val code = generate()
        assertTrue("public val b: Boolean? = null" in code, code)
    }

    @Test
    fun `a lenient override on an array's items makes only them nullable`() {
        lexicon(
            "com.example.thing",
            """{"main": {"type": "object", "required": ["a", "b"], "properties": {
              "a": {"type": "array", "items": {"type": "integer"}},
              "b": {"type": "array", "items": {"type": "integer"}}
            }}}""",
        )
        val code = generate("""{"com.example.thing": {"fields": {"a[]": {"lenient": true, "reason": "Gaps in a blob."}}}}""")
        assertTrue("public val a: List<Int?>," in code, code)
        assertTrue("public val b: List<Int>," in code, code)
    }

    @Test
    fun `a required nullable field is refused`() {
        lexicon(
            "com.example.thing",
            """{"main": {"type": "object", "required": ["a"], "nullable": ["a"], "properties": {"a": {"type": "string"}}}}""",
        )
        val error = assertFailsWith<IllegalStateException> { generate() }
        assertTrue("com.example.thing.a: required and nullable, which AtJson can't write" in error.message.orEmpty(), error.message)
    }

    @Test
    fun `two defs of one name are refused`() {
        lexicon("com.example.one", """{"thing": {"type": "object", "properties": {}}}""")
        lexicon("com.example.two", """{"thing": {"type": "object", "properties": {}}}""")
        val error = assertFailsWith<IllegalStateException> { generate() }
        assertTrue("com.example.Thing is generated twice" in error.message.orEmpty(), error.message)
    }

    @Test
    fun `a union member outside the generated namespaces is refused`() {
        lexicon(
            "com.example.thing",
            """{"main": {"type": "object", "properties": {"u": {"type": "union", "refs": ["org.other.thing"]}}}}""",
        )
        lexicon("org.other.thing", """{"main": {"type": "object", "properties": {}}}""")
        val error = assertFailsWith<IllegalStateException> { generate() }
        assertTrue("union member org.other.thing isn't an object generated here" in error.message.orEmpty(), error.message)
    }

    @Test
    fun `a ref into a hand-written namespace of the same package names its class`() {
        lexicon(
            "com.example.gen.getThings",
            """{"main": {"type": "query", "output": {"encoding": "application/json", "schema": {"type": "object",
              "required": ["things"], "properties": {"things": {"type": "array",
              "items": {"type": "ref", "ref": "com.example.hand.defs#thingView"}}}}}}}""",
        )
        lexicon("com.example.hand.defs", """{"thingView": {"type": "object", "properties": {"name": {"type": "string"}}}}""")
        val overrides = Overrides.parse("""{"packages": {"com.example": "com.example"}, "generated": ["com.example.gen"], "defs": {}}""")
        val generator = Generator(LexiconSet.load(dir), overrides)
        val code = generator.files().joinToString("\n") { it.toString() }
        assertTrue("val things: List<ThingView>" in code, code)
        assertTrue("class ThingView" !in code, "the hand-written def isn't generated: $code")
        assertTrue("const val NSID: String = \"com.example.gen.getThings\"" in code && "XrpcQuery(NSID," in code, code)
    }

    @Test
    fun `a dependency's generated namespace is named in the detekt config but written only by its own module`() {
        lexicon("com.example.up.thing", """{"main": {"type": "object", "properties": {"name": {"type": "string"}}}}""")
        lexicon(
            "org.ours.box",
            """{"main": {"type": "object", "properties": {"thing": {"type": "ref", "ref": "com.example.up.thing"}}}}""",
        )
        val upstream = Overrides.parse("""{"packages": {"com.example": "up"}, "generated": ["com.example"]}""")
        val ours = Overrides.parse("""{"packages": {"org.ours": "ours"}, "generated": ["org.ours"]}""").withDependencies(listOf(upstream))
        val out = createTempDirectory("generated").toFile()
        val detekt = dir.resolve("detekt.yml")
        try {
            Generator(LexiconSet.load(dir), ours).writeTo(out, detekt)

            assertEquals(listOf("ours/Box.kt"), texts(out).keys.toList())
            val box = out.resolve("ours/Box.kt").readText()
            assertTrue("import up.Thing" in box && "val thing: Thing?" in box, box)
            assertTrue("      - up.Thing" in detekt.readText() && "      - ours.Box" in detekt.readText(), detekt.readText())
        } finally {
            out.deleteRecursively()
        }
    }

    @Test
    fun `two methods' body unions of one field name get names of their own`() {
        val union = """{"type": "union", "refs": ["com.example.thing#a"]}"""
        val input = """{"encoding": "application/json", "schema": {"type": "object", "properties": {"subject": $union}}}"""
        lexicon("com.example.one", """{"main": {"type": "procedure", "input": $input}}""")
        lexicon("com.example.two", """{"main": {"type": "procedure", "input": $input}}""")
        lexicon("com.example.thing", """{"a": {"type": "object", "properties": {}}}""")
        val code = generate()
        assertTrue("sealed interface OneInputSubject" in code && "sealed interface TwoInputSubject" in code, code)
        assertTrue("val subject: OneInputSubject?" in code && "val subject: TwoInputSubject?" in code, code)
    }

    @Test
    fun `a record with a field named type holds its type under the property the overrides name`() {
        lexicon(
            "com.example.item",
            """{"main": {"type": "record", "key": "tid", "record": {"type": "object", "required": ["type"],
              "properties": {"type": {"type": "string"}}}}}""",
        )
        val code =
            generate("""{"com.example.item": {"fields": {"${'$'}type": {"property": "recordType", "reason": "type is a field."}}}}""")
        assertTrue("public val type: String," in code, code)
        assertTrue("public val recordType: String = TYPE" in code, code)
        val clash = assertFailsWith<IllegalStateException> { generate() }
        assertTrue("com.example.item.type: clashes with \$type" in clash.message.orEmpty(), clash.message)
    }

    @Test
    fun `a query with no params uses NoParams`() {
        lexicon(
            "com.example.getRole",
            """{"main": {"type": "query", "parameters": {"type": "params", "properties": {}}, "output": {"encoding": "application/json",
              "schema": {"type": "object", "properties": {"role": {"type": "string"}}}}}}""",
        )
        val code = generate()
        assertTrue("class Params" !in code, code)
        assertTrue("XrpcQuery(NSID, NoParamsSerializer, Output.serializer())" in code, code)
    }

    @Test
    fun `a nested def named at the top level and a ref to a nested hand-written class`() {
        lexicon(
            "com.example.gen.searchPlaces",
            """{"main": {"type": "query", "output": {"encoding": "application/json", "schema": {"type": "object",
              "required": ["places"], "properties": {"places": {"type": "array", "items": {"type": "ref", "ref": "#placeView"}}}}}},
              "placeView": {"type": "object", "properties": {"photo": {"type": "ref", "ref": "com.example.hand.media#image"}}}}""",
        )
        lexicon("com.example.hand.media", """{"image": {"type": "object", "properties": {"alt": {"type": "string"}}}}""")
        val overrides =
            Overrides.parse(
                """{"packages": {"com.example": "com.example"}, "generated": ["com.example.gen"], "defs": {
                  "com.example.gen.searchPlaces#placeView": {"kotlin": "PlaceView", "reason": "Top level."},
                  "com.example.hand.media#image": {"kotlin": "Media.Image", "reason": "Nested in its union."}}}""",
            )
        val files = Generator(LexiconSet.load(dir), overrides).files()
        val code = files.joinToString("\n") { it.toString() }
        assertTrue(files.any { it.name == "PlaceView" }, files.map { it.name }.toString())
        assertTrue("val places: List<PlaceView>" in code && "val photo: Media.Image? = null" in code, code)
        assertTrue("class Image" !in code, code)
    }

    @Test
    fun `constant names drop a shared first word and take overrides`() {
        assertEquals(
            mapOf("a#reasonSpam" to "SPAM", "a#reasonRude" to "RUDE"),
            Generator.constantNames(listOf("a#reasonSpam", "a#reasonRude"), emptyMap()),
        )
        assertEquals(
            mapOf("open" to "OPEN", "x#notgoing" to "NOT_GOING"),
            Generator.constantNames(listOf("open", "x#notgoing"), mapOf("x#notgoing" to "NOT_GOING")),
        )
        assertEquals(mapOf("fsq_place_id" to "FSQ_PLACE_ID"), Generator.constantNames(listOf("fsq_place_id"), emptyMap()))
    }

    @Test
    fun `a space type with no key is refused`() {
        lexicon("com.example.box", """{"main": {"type": "space", "collections": ["com.example.thing"]}}""")
        val error = assertFailsWith<IllegalStateException> { generate() }
        assertTrue("com.example.box: a space type with no key" in error.message.orEmpty(), error.message)
    }

    @Test
    fun `a defaulted array is empty, not null`() {
        lexicon(
            "com.example.thing",
            """{"main": {"type": "object", "properties": {"tags": {"type": "array", "items": {"type": "string"}}}}}""",
        )
        val code = generate("""{"com.example.thing": {"fields": {"tags": {"default": true, "reason": "Read as none."}}}}""")
        assertTrue("public val tags: List<String> = emptyList()" in code, code)
    }
}
