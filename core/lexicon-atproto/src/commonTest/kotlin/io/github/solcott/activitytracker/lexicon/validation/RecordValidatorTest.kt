package io.github.solcott.activitytracker.lexicon.validation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** Each lexicon rule the record validator checks, and what it leaves open (data/record-validation). */
class RecordValidatorTest {
    private val schemas =
        LexiconSchemas(
            mapOf(
                POST to
                    RecordSchema(
                        ObjectSchema(
                            properties =
                                mapOf(
                                    "text" to StringSchema(maxLength = 30, maxGraphemes = 5, minGraphemes = 1),
                                    "createdAt" to StringSchema(format = StringFormat.Datetime),
                                    "subject" to StringSchema(format = StringFormat.AtUri),
                                    "author" to StringSchema(format = StringFormat.Did),
                                    "lang" to StringSchema(format = StringFormat.Language),
                                    "kind" to StringSchema(enum = listOf("run", "ride")),
                                    "fixed" to StringSchema(const = "x"),
                                    "count" to IntegerSchema(minimum = 0, maximum = 10),
                                    "level" to IntegerSchema(enum = listOf(1, 2)),
                                    "flag" to BooleanSchema(),
                                    "tags" to ArraySchema(StringSchema(maxLength = 3), minLength = 1, maxLength = 2),
                                    "image" to RefSchema("$POST#image"),
                                    "embed" to UnionSchema(listOf("$POST#image", "$POST#link")),
                                    "closedEmbed" to UnionSchema(listOf("$POST#link"), closed = true),
                                    "reason" to RefSchema("$POST#spam"),
                                    "data" to UnknownSchema,
                                    "raw" to BytesSchema(maxLength = 2),
                                    "note" to StringSchema(),
                                ),
                            required = setOf("text", "createdAt"),
                            nullable = setOf("note"),
                        ),
                    ),
                "$POST#image" to
                    ObjectSchema(
                        properties =
                            mapOf(
                                "image" to BlobSchema(accept = listOf("image/*"), maxSize = 1000),
                                "alt" to StringSchema(maxGraphemes = 3),
                            ),
                        required = setOf("image"),
                    ),
                "$POST#link" to ObjectSchema(mapOf("uri" to StringSchema(format = StringFormat.Uri)), required = setOf("uri")),
                "$POST#spam" to TokenSchema,
            ),
        )

    private fun check(fields: String): RecordViolation? {
        val separator = if (fields.isEmpty()) "" else ", "
        return schemas.validate(POST, json("""{"${'$'}type": "$POST", "text": "hi", "createdAt": "$NOW"$separator$fields}"""))
    }

    private fun assertRule(rule: Rule, path: String, fields: String) = assertEquals(RecordViolation(POST, path, rule), check(fields))

    @Test fun aMinimalRecordIsValid() = assertNull(check(""))

    @Test
    fun aRecordOfAnUnknownCollectionIsRefused() =
        assertEquals(RecordViolation("x.y.z", "", Rule.UnknownCollection), schemas.validate("x.y.z", json("""{"${'$'}type": "x.y.z"}""")))

    @Test
    fun theTypeMustBeTheCollection() =
        assertEquals(
            RecordViolation(POST, "\$type", Rule.RecordType),
            schemas.validate(POST, json("""{"${'$'}type": "app.other", "text": "hi", "createdAt": "$NOW"}""")),
        )

    @Test
    fun requiredFieldsMustBePresent() =
        assertEquals(
            RecordViolation(POST, "createdAt", Rule.Required),
            schemas.validate(POST, json("""{"${'$'}type": "$POST", "text": "hi"}""")),
        )

    @Test
    fun nullOnlyWhereNullable() {
        assertNull(check(""""note": null"""))
        assertRule(Rule.NotNullable, "count", """"count": null""")
    }

    @Test
    fun valuesHaveTheirTypes() {
        assertRule(Rule.Type("string"), "note", """"note": 3""")
        assertRule(Rule.Type("integer"), "count", """"count": "3"""")
        assertRule(Rule.Type("integer"), "count", """"count": 3.5""")
        assertRule(Rule.Type("boolean"), "flag", """"flag": "true"""")
        assertRule(Rule.Type("array"), "tags", """"tags": "a"""")
        assertRule(Rule.Type("object"), "image", """"image": []""")
        assertRule(Rule.Type("object"), "data", """"data": 1""")
    }

    @Test
    fun lengthsCountUtf8Bytes() {
        // Five three-byte characters are 15 bytes; two family emoji (ZWJ sequences) are 50 bytes in two graphemes.
        assertNull(schemas.validate(POST, record(text = "\u20ac\u20ac\u20ac\u20ac\u20ac")))
        assertEquals(RecordViolation(POST, "text", Rule.MaxGraphemes(5)), schemas.validate(POST, record(text = "abcdef")))
        assertEquals(
            RecordViolation(POST, "text", Rule.MaxLength(30)),
            schemas.validate(
                POST,
                record(
                    text =
                        "\uD83D\uDC69\u200D\uD83D\uDC69\u200D\uD83D\uDC67\u200D\uD83D\uDC67" +
                            "\uD83D\uDC69\u200D\uD83D\uDC69\u200D\uD83D\uDC67\u200D\uD83D\uDC67",
                ),
            ),
        )
    }

    @Test
    fun graphemesCountWhatAReaderSees() {
        // Five clusters, each a letter and a combining accent: ten UTF-16 units but five graphemes.
        assertNull(schemas.validate(POST, record(text = "e\u0301e\u0301e\u0301e\u0301e\u0301")))
        assertEquals(RecordViolation(POST, "text", Rule.MinGraphemes(1)), schemas.validate(POST, record(text = "")))
    }

    @Test
    fun formatsAreChecked() {
        assertRule(Rule.Format(StringFormat.AtUri), "subject", """"subject": "https://example.com"""")
        assertNull(check(""""subject": "at://did:plc:abc/app.example.post/3jzfcijpj2z2a""""))
        assertRule(Rule.Format(StringFormat.Did), "author", """"author": "plc:abc"""")
        assertRule(Rule.Format(StringFormat.Language), "lang", """"lang": "English"""")
        assertEquals(
            RecordViolation(POST, "createdAt", Rule.Format(StringFormat.Datetime)),
            schemas.validate(POST, record(createdAt = "2026-12-19")),
        )
        assertEquals(
            RecordViolation(POST, "createdAt", Rule.Format(StringFormat.Datetime)),
            schemas.validate(POST, record(createdAt = "2026-02-30T10:00:00Z")),
        )
        assertEquals(
            RecordViolation(POST, "createdAt", Rule.Format(StringFormat.Datetime)),
            schemas.validate(POST, record(createdAt = "2026-12-19T10:00:00-00:00")),
        )
        assertNull(schemas.validate(POST, record(createdAt = "2026-12-19T10:00:00.123+07:00")))
    }

    @Test
    fun closedEnumsAndConsts() {
        assertNull(check(""""kind": "run""""))
        assertRule(Rule.Enum, "kind", """"kind": "swim"""")
        assertRule(Rule.Const, "fixed", """"fixed": "y"""")
        assertRule(Rule.Enum, "level", """"level": 3""")
    }

    @Test
    fun integerBounds() {
        assertNull(check(""""count": 10"""))
        assertRule(Rule.Minimum(0), "count", """"count": -1""")
        assertRule(Rule.Maximum(10), "count", """"count": 11""")
    }

    @Test
    fun arrayLengthsAndItems() {
        assertRule(Rule.MinLength(1), "tags", """"tags": []""")
        assertRule(Rule.MaxLength(2), "tags", """"tags": ["a", "b", "c"]""")
        assertRule(Rule.MaxLength(3), "tags[1]", """"tags": ["a", "long"]""")
        assertRule(Rule.NotNullable, "tags[0]", """"tags": [null]""")
    }

    @Test
    fun blobsAcceptAndSize() {
        val blob = { mime: String, size: Int ->
            """"image": {"image": {"${'$'}type": "blob", "ref": {"${'$'}link": "$CID"}, "mimeType": "$mime", "size": $size}}"""
        }
        assertNull(check(blob("image/jpeg", 1000)))
        assertRule(Rule.Accept(listOf("image/*")), "image.image", blob("video/mp4", 10))
        assertRule(Rule.MaxSize(1000), "image.image", blob("image/png", 1001))
        assertNull(check(""""image": {"image": {"cid": "$CID", "mimeType": "image/png"}}"""))
        assertRule(Rule.Type("blob"), "image.image", """"image": {"image": "photo.jpg"}""")
    }

    @Test
    fun refsAreCheckedAgainstTheirDef() {
        assertRule(Rule.Required, "image.image", """"image": {"alt": "x"}""")
        assertRule(Rule.Const, "reason", """"reason": "spam"""")
        assertNull(check(""""reason": "$POST#spam""""))
    }

    @Test
    fun unionMembersAreCheckedByType() {
        assertRule(Rule.Format(StringFormat.Uri), "embed.uri", """"embed": {"${'$'}type": "$POST#link", "uri": "nope"}""")
        assertRule(Rule.Required, "embed.${'$'}type", """"embed": {"uri": "https://example.com"}""")
        assertRule(Rule.ClosedUnion, "closedEmbed.${'$'}type", """"closedEmbed": {"${'$'}type": "$POST#image", "image": {}}""")
    }

    @Test
    fun whatTheLexiconLeavesOpenPasses() {
        // A field it doesn't declare, from a newer app.
        assertNull(check(""""newField": {"a": 1}"""))
        // An open union's member it doesn't list, unchecked.
        assertNull(check(""""embed": {"${'$'}type": "app.other.embed", "anything": 1}"""))
        assertNull(check(""""data": {"x": [1, 2]}"""))
    }

    @Test
    fun bytesCountDecodedBytes() {
        assertNull(check(""""raw": {"${'$'}bytes": "AAE"}"""))
        assertRule(Rule.MaxLength(2), "raw", """"raw": {"${'$'}bytes": "AAEC"}""")
        assertRule(Rule.Type("bytes"), "raw", """"raw": "AAE"""")
    }

    @Test
    fun aViolationNeverHoldsTheValue() {
        val text = "secret words here"
        val violation = schemas.validate(POST, record(text = text))
        assertEquals(false, violation.toString().contains("secret"))
    }

    private fun record(text: String = "hi", createdAt: String = NOW): JsonElement =
        Json.parseToJsonElement(
            """{"${'$'}type": "$POST", "text": ${Json.encodeToString(String.serializer(), text)}, "createdAt": "$createdAt"}""",
        )

    private fun json(text: String): JsonElement = Json.parseToJsonElement(text)

    private companion object {
        const val POST = "app.example.post"
        const val NOW = "2026-12-19T10:00:00Z"
        const val CID = "bafkreibme22gw2h7y2h7tg2fhqotaqjucnbc24deqo72b6mkl2egezxhvy"
    }
}
