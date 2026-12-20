package io.github.solcott.activitytracker.tools.lexicon

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

/** The drift check over small fixture lexicons and the fixture mirror beside this test, one scenario of dev/lexicon-mirror each. */
class MirrorCheckTest {
    private val dir: File = createTempDirectory("lexicons").toFile()

    @AfterTest fun cleanUp() = dir.deleteRecursively().let {}

    private fun lexicon(id: String, defs: String) {
        dir.resolve(id.replace('.', '/') + ".json")
            .apply { parentFile.mkdirs() }
            .writeText("""{"lexicon": 1, "id": "$id", "defs": $defs}""")
    }

    private fun overrides(defs: String = "{}", keep: String = "[]") =
        Overrides.parse(
            """
            {
              "formats": {"did": "$FIXTURE.Did"},
              "packages": {"com.example": "$FIXTURE"},
              "keepUnknownFields": $keep,
              "defs": $defs
            }
            """,
        )

    private fun findings(overrides: Overrides = overrides()): List<String> =
        MirrorCheck(
                LexiconSet.load(dir),
                overrides,
                KotlinClasses.scan(listOf(FIXTURE)),
                Json {
                    encodeDefaults = true
                    explicitNulls = false
                },
            )
            .run()

    private fun thing(extra: String = "") =
        lexicon(
            "com.example.thing",
            """
            {
              "main": {"type": "record", "key": "tid", "record": {"type": "object", "required": ["name", "owner"], "properties": {
                "name": {"type": "string"},
                "owner": {"type": "string", "format": "did"},
                "note": {"type": "string"},
                "size": {"type": "integer"},
                "shape": {"type": "union", "refs": ["#circle"]}$extra
              }}},
              "circle": {"type": "object", "required": ["radius"], "properties": {"radius": {"type": "integer"}}},
              "featured": {"type": "token"}
            }
            """,
        )

    private val sizeIsLong = """{"com.example.thing": {"fields": {"size": {"long": true, "reason": "Bytes."}}}}"""

    @Test
    fun `a dependency's namespace is its own module's to check`() {
        thing()
        lexicon("org.other.missing", """{"main": {"type": "object", "properties": {"x": {"type": "string"}}}}""")
        val dependency =
            Overrides.parse(
                """{"packages": {"org.other": "$FIXTURE"}, "defs": {"org.other.gone": {"exclude": true, "reason": "Stale."}}}""",
            )

        assertEquals(emptyList(), findings(overrides(sizeIsLong).withDependencies(listOf(dependency))))
    }

    @Test
    fun `a matching mirror passes`() {
        thing()

        assertEquals(emptyList(), findings(overrides(sizeIsLong)))
    }

    @Test
    fun `a 64-bit integer passes only when declared`() {
        thing()

        assertEquals(listOf("com.example.thing.size: the lexicon type should be kotlin.Int in Kotlin, not kotlin.Long"), findings())
    }

    @Test
    fun `a field the Kotlin type lacks fails`() {
        thing(""", "colour": {"type": "string"}""")

        assertEquals(listOf("com.example.thing.colour: the Kotlin type has no field colour"), findings(overrides(sizeIsLong)))
    }

    @Test
    fun `a new def without a Kotlin type fails naming it`() {
        thing()
        lexicon("com.example.widget", """{"main": {"type": "object", "properties": {}}}""")

        assertEquals(
            listOf("com.example.widget: no Kotlin type (looked for WidgetWidget or Widget)"),
            findings(overrides(sizeIsLong)),
        )
    }

    @Test
    fun `an excluded def needs no Kotlin type`() {
        thing()
        lexicon("com.example.widget", """{"main": {"type": "object", "properties": {}}}""")

        val excluded =
            """{"com.example.thing": {"fields": {"size": {"long": true, "reason": "Bytes."}}},
            "com.example.widget": {"exclude": true, "reason": "Nothing reads it."}}"""
        assertEquals(emptyList(), findings(overrides(excluded)))
    }

    @Test
    fun `required in the lexicon and nullable in Kotlin fails, as does a format held as text`() {
        lexicon(
            "com.example.tag",
            """{"main": {"type": "object", "required": ["label", "owner"], "properties": {
                "label": {"type": "string"}, "owner": {"type": "string", "format": "did"}}}}""",
        )

        assertEquals(
            listOf(
                "com.example.tag.label: required in the lexicon, nullable in Kotlin",
                "com.example.tag.owner: did should be $FIXTURE.Did in Kotlin, not kotlin.String",
            ),
            findings(),
        )
    }

    @Test
    fun `a record writing the wrong type fails`() {
        lexicon(
            "com.example.wrongType",
            """
            {"main": {"type": "record", "key": "tid", "record": {"type": "object", "required": ["name"], "properties": {
              "name": {"type": "string"}
            }}}}
            """,
        )

        assertEquals(listOf("com.example.wrongType: encodes \$type as com.example.other, not com.example.wrongType"), findings())
    }

    @Test
    fun `a query param the descriptor lacks fails`() {
        thing()
        lexicon(
            "com.example.getThing",
            """{"main": {"type": "query",
                "parameters": {"type": "params", "required": ["name"], "properties": {"name": {"type": "string"}, "cursor": {"type": "string"}}},
                "output": {"encoding": "application/json", "schema": {"type": "object", "required": ["thing"], "properties": {
                  "thing": {"type": "ref", "ref": "com.example.thing"}}}}}}""",
        )

        assertEquals(listOf("com.example.getThing.params.cursor: the Kotlin type has no field cursor"), findings(overrides(sizeIsLong)))
    }

    @Test
    fun `a procedure whose descriptor names another NSID has none`() {
        lexicon(
            "com.example.putThing",
            """{"main": {"type": "procedure",
                "input": {"encoding": "application/json", "schema": {"type": "object", "required": ["name"], "properties": {
                  "name": {"type": "string"}
                }}},
                "output": {"encoding": "application/json", "schema": {"type": "object", "required": ["ok"], "properties": {
                  "ok": {"type": "boolean"}
                }}}}}""",
        )

        assertEquals(listOf("com.example.putThing: no XrpcQuery or XrpcProcedure names com.example.putThing"), findings())
    }

    @Test
    fun `a union member without a Kotlin member fails`() {
        lexicon(
            "com.example.thing",
            """
            {
              "main": {"type": "record", "key": "tid", "record": {"type": "object", "required": ["name", "owner"], "properties": {
                "name": {"type": "string"}, "owner": {"type": "string", "format": "did"}, "note": {"type": "string"},
                "size": {"type": "integer"}, "shape": {"type": "union", "refs": ["#circle", "#square"]}
              }}},
              "circle": {"type": "object", "required": ["radius"], "properties": {"radius": {"type": "integer"}}},
              "square": {"type": "object", "required": ["side"], "properties": {"side": {"type": "integer"}}}
            }
            """,
        )

        assertTrue(
            findings(overrides(sizeIsLong)).any {
                it.startsWith("com.example.thing.shape: union member com.example.thing#square has no member")
            },
        )
    }

    @Test
    fun `a stale override fails`() {
        thing()

        val stale =
            """{"com.example.thing": {"fields": {"size": {"long": true, "reason": "Bytes."},
            "name": {"long": true, "reason": "Not an integer at all."}}},
            "com.example.gone": {"exclude": true, "reason": "Removed."}}"""
        assertEquals(
            listOf(
                "com.example.gone: stale override: no such def",
                "com.example.thing.name: stale override: long changes nothing",
            ),
            findings(overrides(stale)).filter { "stale" in it },
        )
    }

    @Test
    fun `a record in a namespace that keeps unknown fields must have them, and so must what it holds`() {
        thing()
        val keep = """["com.example"]"""
        assertEquals(
            listOf(
                "com.example.thing#circle: its namespace keeps unknown fields, but $FIXTURE.Shape.Circle has no unknownFields",
                "com.example.thing: its namespace keeps unknown fields, but $FIXTURE.ThingRecord has no unknownFields",
            ),
            findings(overrides(sizeIsLong, keep)).filter { "unknown fields" in it },
        )
        val optedOut =
            """{"com.example.thing": {"keepUnknownFields": false, "fields": {"size": {"long": true, "reason": "Bytes."}},
            "reason": "Only ever created."},
            "com.example.thing#circle": {"keepUnknownFields": false, "reason": "Only ever created."}}"""
        assertEquals(emptyList(), findings(overrides(optedOut, keep)))
    }

    @Test
    fun `an override keeping unknown fields where the namespace already does is stale`() {
        thing()
        val redundant =
            """{"com.example.thing": {"keepUnknownFields": false, "fields": {"size": {"long": true, "reason": "Bytes."}},
            "reason": "Only ever created."}}"""
        assertEquals(
            listOf("com.example.thing: stale override: keepUnknownFields changes nothing"),
            findings(overrides(redundant)).filter { "stale" in it },
        )
    }

    @Test
    fun `a token and known values need constants`() {
        thing()
        lexicon("com.example.colors", """{"main": {"type": "string", "knownValues": ["red", "green", "blue"]}}""")

        assertEquals(
            listOf("com.example.colors: $FIXTURE.Colors lacks known values [blue]"),
            findings(overrides(sizeIsLong)),
        )
    }

    @Test
    fun `a union override must name the sealed type Kotlin holds`() {
        thing()
        fun shapeAs(name: String) =
            overrides(
                """{"com.example.thing": {"fields": {"size": {"long": true, "reason": "Bytes."},
                "shape": {"union": "$name", "reason": "Named for what it holds."}}}}""",
            )

        assertEquals(emptyList(), findings(shapeAs("Shape")))
        assertEquals(
            listOf("com.example.thing.shape: overridden as union Colors, but Kotlin holds $FIXTURE.Shape"),
            findings(shapeAs("Colors")),
        )
    }

    @Test
    fun `field constants must hold the field's known values`() {
        lexicon(
            "com.example.paint",
            """
            {"main": {"type": "object", "required": ["color"], "properties": {
              "color": {"type": "string", "knownValues": ["red", "blue"]}
            }}}
            """,
        )
        val overrides = overrides("""{"com.example.paint": {"fields": {"color": {"constants": "Colors", "reason": "Shared."}}}}""")

        assertEquals(listOf("com.example.paint.color: $FIXTURE.Colors lacks known values [blue]"), findings(overrides))
    }

    @Test
    fun `a closed enum needs constants too`() {
        thing()
        lexicon("com.example.colors", """{"main": {"type": "string", "enum": ["red", "green", "blue"]}}""")

        assertEquals(listOf("com.example.colors: $FIXTURE.Colors lacks known values [blue]"), findings(overrides(sizeIsLong)))
    }

    @Test
    fun `constant names the generator would give anyway are stale`() {
        thing()
        lexicon("com.example.colors", """{"main": {"type": "string", "knownValues": ["red", "green"]}}""")
        fun named(name: String) =
            overrides(
                """{"com.example.thing": {"fields": {"size": {"long": true, "reason": "Bytes."}}},
                "com.example.colors": {"names": {"red": "$name"}, "reason": "Named."}}""",
            )

        assertEquals(listOf("com.example.colors: stale override: names changes nothing"), findings(named("RED")))
        assertEquals(emptyList(), findings(named("CRIMSON")))
    }

    @Test
    fun `two methods naming one NSID fail`() {
        lexicon(
            "com.example.twice",
            """{"main": {"type": "procedure",
              "input": {"encoding": "application/json", "schema": $NAME_BODY},
              "output": {"encoding": "application/json", "schema": $OK_BODY}}}""",
        )

        assertEquals(listOf("com.example.twice: more than one XrpcQuery or XrpcProcedure names com.example.twice"), findings())
    }

    @Test
    fun `a query whose params can't be read still has its output checked`() {
        lexicon(
            "com.example.brokenParams",
            """{"main": {"type": "query",
              "output": {"encoding": "application/json", "schema": $OK_BODY}}}""",
        )

        assertEquals(
            listOf(
                "com.example.brokenParams.output.name: the Kotlin type has a field name the lexicon doesn't",
                "com.example.brokenParams.output.ok: the Kotlin type has no field ok",
                "com.example.brokenParams.params: Kotlin's params serializer can't be read",
            ),
            findings(),
        )
    }

    @Test
    fun `a required closed union is sampled with its first member`() {
        lexicon(
            "com.example.picked",
            """
            {
              "main": {"type": "record", "key": "tid", "record": {"type": "object", "required": ["pick"], "properties": {
                "pick": {"type": "union", "refs": ["#dot"], "closed": true}
              }}},
              "dot": {"type": "object", "required": ["size"], "properties": {"size": {"type": "integer"}}}
            }
            """,
        )

        assertEquals(emptyList(), findings())
    }

    @Test
    fun `a required nullable field fails`() {
        lexicon(
            "com.example.paint",
            """
            {"main": {"type": "object", "required": ["color"], "nullable": ["color"], "properties": {
              "color": {"type": "string"}
            }}}
            """,
        )

        assertEquals(
            listOf(
                "com.example.paint.color: required and nullable in the lexicon, which AtJson can't write: " +
                    "it leaves nulls out, and the key with them",
            ),
            findings(),
        )
    }

    @Test
    fun `a required nullable field read leniently passes, and only into a nullable property`() {
        lexicon(
            "com.example.shade",
            """
            {"main": {"type": "object", "required": ["tone"], "nullable": ["tone"], "properties": {
              "tone": {"type": "string"}
            }}}
            """,
        )
        lexicon(
            "com.example.paint",
            """
            {"main": {"type": "object", "required": ["color"], "nullable": ["color"], "properties": {
              "color": {"type": "string"}
            }}}
            """,
        )
        val lenient = """{"lenient": true, "reason": "Only read."}"""

        assertEquals(
            listOf(
                "com.example.paint.color: required and nullable in the lexicon, which AtJson can't write: " +
                    "it leaves nulls out, and the key with them",
                "com.example.paint.color: stale override: lenient changes nothing",
            ),
            findings(
                overrides(
                    """{"com.example.shade": {"fields": {"tone": $lenient}}, "com.example.paint": {"fields": {"color": $lenient}}}""",
                ),
            ),
        )
    }

    @Test
    fun `a com_atproto method needs its vendored lexicon`() {
        val packages = """{"com.atproto.example": "$FIXTURE.vendored"}"""
        val overrides = Overrides.parse("""{"formats": {"did": "$FIXTURE.Did"}, "packages": $packages, "defs": {}}""")

        fun check() =
            MirrorCheck(LexiconSet.load(dir), overrides, KotlinClasses.scan(listOf("$FIXTURE.vendored")), Json { explicitNulls = false })
                .run()

        assertEquals(
            listOf(
                "com.atproto.example.describeThing: Kotlin describes it, but lexicons/ has no lexicon for it " +
                    "(vendor it with updateUpstream, or add ours)",
            ),
            check(),
        )

        lexicon(
            "com.atproto.example.describeThing",
            """
            {"main": {"type": "query",
              "parameters": {"type": "params", "required": ["name"], "properties": {"name": {"type": "string"}}},
              "output": {"encoding": "application/json", "schema": $OK_BODY}}}
            """,
        )
        assertEquals(emptyList(), check())
    }

    private companion object {
        const val NAME_BODY = """{"type": "object", "required": ["name"], "properties": {"name": {"type": "string"}}}"""
        const val OK_BODY = """{"type": "object", "required": ["ok"], "properties": {"ok": {"type": "boolean"}}}"""
        const val FIXTURE = "io.github.solcott.activitytracker.tools.lexicon.fixture"
    }

    @Test
    fun `a space type must declare the lexicon's key and collections in order`() {
        fun hangar(key: String, vararg collections: String) =
            lexicon(
                "com.example.hangar",
                """{"main": {"type": "space", "key": "$key", "collections": ${Json.encodeToString(collections.toList())}}}""",
            )

        hangar("any", "com.example.thing", "com.example.tag")
        assertEquals(emptyList(), findings())

        hangar("literal:self", "com.example.tag", "com.example.thing")
        assertEquals(
            listOf(
                "com.example.hangar: $FIXTURE.HangarSpaceType.KEY is any, not literal:self",
                "com.example.hangar: $FIXTURE.HangarSpaceType.collections is [com.example.thing, com.example.tag], " +
                    "not the lexicon's [com.example.tag, com.example.thing]",
            ),
            findings(),
        )
    }

    @Test
    fun `a space type without its object fails`() {
        lexicon("com.example.dock", """{"main": {"type": "space", "key": "any", "collections": []}}""")

        assertEquals(listOf("com.example.dock: no Kotlin object declares the space type (looked for DockSpaceType)"), findings())
    }

    @Test
    fun `a default override on an optional list defaulted to empty is not stale`() {
        lexicon(
            "com.example.bag",
            """{"main": {"type": "object", "properties": {"items": {"type": "array", "items": {"type": "string"}}}}}""",
        )

        assertEquals(
            emptyList(),
            findings(overrides("""{"com.example.bag": {"fields": {"items": {"default": true, "reason": "None."}}}}""")),
        )
    }

    @Test
    fun `a lenient override on an array's items holds only for nullable items`() {
        lexicon(
            "com.example.samples",
            """
            {"main": {"type": "object", "required": ["values"], "properties": {
              "values": {"type": "array", "items": {"type": "integer"}}
            }}}
            """,
        )
        val lenient = overrides("""{"com.example.samples": {"fields": {"values[]": {"lenient": true, "reason": "Gaps."}}}}""")

        assertEquals(emptyList(), findings(lenient))
        lexicon(
            "com.example.bag",
            """{"main": {"type": "object", "properties": {"items": {"type": "array", "items": {"type": "string"}}}}}""",
        )
        assertEquals(
            listOf("com.example.bag.items[]: stale override: lenient changes nothing"),
            findings(
                overrides(
                    """
                    {
                      "com.example.samples": {"fields": {"values[]": {"lenient": true, "reason": "Gaps."}}},
                      "com.example.bag": {"fields": {
                        "items": {"default": true, "reason": "None."},
                        "items[]": {"lenient": true, "reason": "No."}
                      }}
                    }
                    """,
                ),
            ),
        )
    }
}
