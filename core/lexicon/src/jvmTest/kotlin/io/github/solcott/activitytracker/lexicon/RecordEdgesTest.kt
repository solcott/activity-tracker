package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.validation.Rule
import io.github.solcott.activitytracker.tools.lexicon.DefId
import io.github.solcott.activitytracker.tools.lexicon.LexType
import io.github.solcott.activitytracker.tools.lexicon.LexiconSet
import io.github.solcott.activitytracker.tools.lexicon.Samples
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The record validator against every collection the app writes (data/record-validation): the least record each lexicon allows passes, and
 * so does each top-level field at its limits, while one value past each limit fails with that limit's rule. The records the app's
 * repositories build are checked by every data test, since each write they queue goes through the same check before it's sent.
 */
class RecordEdgesTest {
    private val lexicons = LexiconSet.load(File("../../lexicons"))
    private val samples = Samples(lexicons)
    private val schemas = RecordSchemas.schemas

    private fun record(collection: String): LexType.Record? = lexicons[DefId(collection, DefId.MAIN)] as? LexType.Record

    @Test
    fun everyWrittenCollectionHasALexiconRecord() {
        val missing = Nsid.writtenCollections.filter { record(it) == null }
        assertTrue(missing.isEmpty(), "written collections with no record lexicon to check: ${missing.joinToString()}")
    }

    @Test
    fun theLeastRecordOfEachWrittenCollectionPasses() {
        val refused =
            Nsid.writtenCollections.mapNotNull { collection ->
                val record = record(collection) ?: return@mapNotNull null
                schemas.validate(collection, samples.of(record.record, collection))?.toString()
            }
        assertTrue(refused.isEmpty(), "least records refused:\n${refused.joinToString("\n")}")
    }

    @Test
    fun eachTopLevelLimitPassesAtItAndFailsPastItWithItsRule() {
        val wrong = mutableListOf<String>()
        var checked = 0
        for (collection in Nsid.writtenCollections) {
            val obj = record(collection)?.record ?: continue
            val least = samples.of(obj, collection)
            for ((name, type) in obj.properties) {
                for (edge in edges(type)) {
                    checked++
                    val got = schemas.validate(collection, JsonObject(least + (name to edge.value)))
                    val ok = if (edge.rule == null) got == null else got?.rule == edge.rule && got.path == name
                    if (!ok) wrong += "$collection.$name ${edge.label}: expected ${edge.rule ?: "valid"}, got ${got ?: "valid"}"
                }
            }
            for (name in obj.required - obj.nullable) {
                checked++
                val got = schemas.validate(collection, JsonObject(least - name))
                if (got?.rule != Rule.Required) wrong += "$collection without $name: expected Required, got ${got ?: "valid"}"
            }
        }
        assertTrue(checked > 100, "only $checked edges checked")
        assertTrue(wrong.isEmpty(), wrong.joinToString("\n"))
    }

    /** A field value and the rule it must break, or null when it must pass. */
    private data class Edge(val label: String, val value: JsonElement, val rule: Rule?)

    private fun edges(type: LexType): List<Edge> =
        when (type) {
            is LexType.Str -> stringEdges(type)
            is LexType.Integer -> integerEdges(type)
            is LexType.Array -> arrayEdges(type)
            else -> emptyList()
        }

    @Suppress("ReturnCount") // A limit the type doesn't state has no edge.
    private fun stringEdges(type: LexType.Str): List<Edge> {
        if (type.format != null || type.const != null) return emptyList()
        type.enum?.let { values ->
            return values.map { Edge("= $it", JsonPrimitive(it), null) } + Edge("= unknown", JsonPrimitive("not-a-value"), Rule.Enum)
        }
        val bytes = type.maxLength
        val graphemes = type.maxGraphemes
        return buildList {
            if (graphemes != null) {
                // Multi-code-point graphemes, where the byte limit leaves room for them: a count of code points or chars would refuse it.
                val at =
                    if (bytes == null || COMBINED.toByteArray().size * graphemes <= bytes) COMBINED.repeat(graphemes)
                    else "a".repeat(graphemes)
                add(Edge("at $graphemes graphemes", JsonPrimitive(at), null))
                if (bytes == null || graphemes + 1 <= bytes) {
                    add(Edge("past $graphemes graphemes", JsonPrimitive("a".repeat(graphemes + 1)), Rule.MaxGraphemes(graphemes)))
                }
            }
            if (bytes != null) {
                atBytes(bytes, graphemes)?.let { add(Edge("at $bytes bytes", JsonPrimitive(it), null)) }
                add(Edge("past $bytes bytes", JsonPrimitive("a".repeat(bytes + 1)), Rule.MaxLength(bytes)))
            }
        }
    }

    /** A string of exactly [bytes] UTF-8 bytes in at most [graphemes] graphemes: an `e` carrying as many accents as it takes. */
    @Suppress("ReturnCount") // A limit the type doesn't state has no edge.
    private fun atBytes(bytes: Int, graphemes: Int?): String? {
        val limit = graphemes ?: return "a".repeat(bytes)
        if (bytes <= limit) return "a".repeat(bytes)
        if (limit < 2) return null
        // "e" then accents (2 bytes each) make one grapheme of 1 + 2k bytes; a leading "a" evens an even length.
        val prefix = if (bytes % 2 == 0) "a" else ""
        return prefix + "e" + ACCENT.repeat((bytes - prefix.length - 1) / 2)
    }

    private fun integerEdges(type: LexType.Integer): List<Edge> {
        if (type.enum != null || type.const != null) return emptyList()
        return buildList {
            type.minimum?.let {
                add(Edge("at minimum", JsonPrimitive(it), null))
                add(Edge("below minimum", JsonPrimitive(it - 1), Rule.Minimum(it)))
            }
            type.maximum?.let {
                add(Edge("at maximum", JsonPrimitive(it), null))
                add(Edge("past maximum", JsonPrimitive(it + 1), Rule.Maximum(it)))
            }
        }
    }

    @Suppress("ReturnCount", "ComplexCondition") // A limit the type doesn't state has no edge.
    private fun arrayEdges(type: LexType.Array): List<Edge> {
        val max = type.maxLength ?: return emptyList()
        val item: JsonElement =
            when (val items = type.items) {
                is LexType.Str ->
                    if (items.format != null || items.enum != null || items.const != null || (items.minLength ?: 0) > 1) return emptyList()
                    else JsonPrimitive(items.knownValues?.first() ?: "a")
                is LexType.Integer ->
                    if (items.enum != null || items.const != null) return emptyList() else JsonPrimitive(items.minimum ?: 0)
                else -> return emptyList()
            }
        return listOf(
            Edge("at $max items", JsonArray(List(max) { item }), null),
            Edge("past $max items", JsonArray(List(max + 1) { item }), Rule.MaxLength(max)),
        )
    }

    private companion object {
        const val ACCENT = "\u0301"
        /** One grapheme of two code points and three bytes. */
        const val COMBINED = "e$ACCENT"
    }
}
