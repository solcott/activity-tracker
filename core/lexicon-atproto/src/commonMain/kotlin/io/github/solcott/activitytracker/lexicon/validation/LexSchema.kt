package io.github.solcott.activitytracker.lexicon.validation

/**
 * A lexicon def as the record validator reads it (data/record-validation): only what a record's data is checked against. The lexicon
 * generator writes each lexicon module's defs as these, from the JSON under `lexicons/`, so the validator can't drift from the JSON
 * (dev/lexicon-mirror). Refs and union members are full def names: `nsid` for a lexicon's `main`, `nsid#name` otherwise.
 */
sealed interface LexSchema

/** A `string`: its [format], lengths in UTF-8 bytes and in grapheme clusters, and a closed [enum] or a [const]. */
@Suppress("LongParameterList") // Each constraint a lexicon string may carry.
class StringSchema(
    val format: StringFormat? = null,
    val minLength: Int? = null,
    val maxLength: Int? = null,
    val minGraphemes: Int? = null,
    val maxGraphemes: Int? = null,
    val enum: List<String>? = null,
    val const: String? = null,
) : LexSchema

class IntegerSchema(
    val minimum: Long? = null,
    val maximum: Long? = null,
    val enum: List<Long>? = null,
    val const: Long? = null,
) : LexSchema

class BooleanSchema(val const: Boolean? = null) : LexSchema

/** `bytes`, written `{"$bytes": base64}`; the lengths count decoded bytes. */
class BytesSchema(val minLength: Int? = null, val maxLength: Int? = null) : LexSchema

/** A `cid-link`, written `{"$link": cid}`. */
data object CidLinkSchema : LexSchema

/** A `blob` ref: the MIME types it [accept]s (a type, a type with any subtype, or any) and its [maxSize] in bytes. */
class BlobSchema(val accept: List<String>? = null, val maxSize: Long? = null) : LexSchema

class ArraySchema(val items: LexSchema, val minLength: Int? = null, val maxLength: Int? = null) : LexSchema

class ObjectSchema(
    val properties: Map<String, LexSchema>,
    val required: Set<String> = emptySet(),
    val nullable: Set<String> = emptySet(),
) : LexSchema

/** A record def: the object its records hold. */
class RecordSchema(val record: ObjectSchema) : LexSchema

class RefSchema(val ref: String) : LexSchema

/** A `union` of the defs [refs] names; an open one (not [closed]) accepts members it doesn't list. */
class UnionSchema(val refs: List<String>, val closed: Boolean = false) : LexSchema

/** `unknown`: any object but bytes, a CID link or a blob, unchecked. */
data object UnknownSchema : LexSchema

/** A `token`: a ref to it holds the token's own name. */
data object TokenSchema : LexSchema

/** A def outside `lexicons/` that a lexicon refers to (an overrides file's `external`): not checked. */
data object UncheckedSchema : LexSchema

/** The lexicon string formats. */
enum class StringFormat(val lexiconName: String) {
    AtIdentifier("at-identifier"),
    AtUri("at-uri"),
    Cid("cid"),
    Datetime("datetime"),
    Did("did"),
    Handle("handle"),
    Language("language"),
    Nsid("nsid"),
    RecordKey("record-key"),
    /** A space's URI, `at:space/{authority}/{type}/{key}`: the Spaces protocol's format. */
    SpaceRef("space-ref"),
    Tid("tid"),
    Uri("uri"),
}
