package io.github.solcott.activitytracker.tools.lexicon

import java.lang.reflect.Modifier
import kotlin.reflect.KClass
import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.starProjectedType
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.serializerOrNull

/**
 * Compares the lexicons with the Kotlin types that mirror them (dev/lexicon-mirror), through the serial descriptors, which are what goes on
 * the wire. A def finds its type by the overrides file's `kotlin`, else by a field that refers to it (the field's type is the def's), else
 * by name: a record `<Name>Record` (with its namespace's last segment in front when that exists), any other def its name in PascalCase (the
 * same), a query or procedure the object whose `XrpcQuery` or `XrpcProcedure` names its NSID.
 */
@Suppress("TooManyFunctions") // One function per kind of def and per kind of comparison.
class MirrorCheck(
    private val lexicons: LexiconSet,
    private val overrides: Overrides,
    private val classes: KotlinClasses,
    private val json: Json,
) {
    private val findings = sortedSetOf<String>()
    private val mapped = mutableMapOf<DefId, KClass<*>>()
    private val compared = mutableSetOf<DefId>()
    private val used = mutableSetOf<String>()
    private val keepers = UnknownFieldKeepers(lexicons, overrides)

    /** Every difference, each starting with the def (and field) it's about; empty when the mirror matches. */
    fun run(): List<String> {
        lexicons.problems(overrides.externalDefs.keys).forEach(findings::add)
        // A dependency's namespaces are its own module's to check; here they are only what ours refer to.
        val covered = lexicons.defs.filter { overrides.owns(it.id.nsid) }
        covered.forEach { mapExplicitly(it.id) }
        // Records and methods first: they are found without naming conventions, and the types they reach map the defs they refer to.
        covered.filter { it.type is LexType.Record }.forEach { check(it.id) }
        covered.filter { it.type is LexType.Query || it.type is LexType.Procedure }.forEach { checkMethod(it.id, it.type) }
        covered.filter { it.type is LexType.Obj }.forEach { check(it.id) }
        covered.filter { it.type is LexType.Token }.forEach { checkToken(it.id) }
        covered.filter { (it.type as? LexType.Str)?.values != null }.forEach { checkKnownValues(it.id, it.type as LexType.Str) }
        covered.filter { it.type is LexType.Space }.forEach { checkSpace(it.id, it.type as LexType.Space) }
        unvendoredMethods()
        staleOverrides(covered.map { it.id }.toSet())
        return findings.toList()
    }

    /** The Kotlin type each object and record def was found to have, for the generator and for tests. */
    fun mapping(): Map<DefId, KClass<*>> = mapped.toMap()

    private fun mapExplicitly(id: DefId) {
        val override = overrides.forDef(id) ?: return
        val name = override.kotlin ?: return
        val type = classes.find(name, overrides.packageOf(id.nsid))
        if (type == null) finding(id, null, "overrides name Kotlin type $name, which doesn't exist") else mapped[id] = type
        used += "$id:kotlin"
    }

    // Objects and records.

    @Suppress("ReturnCount") // An excluded, unmapped or hand-serialized def stops as soon as it shows.
    private fun check(id: DefId) {
        if (!compared.add(id)) return
        val type = lexicons[id] ?: return
        val override = overrides.forDef(id)
        if (override?.exclude == true) {
            used += "$id:exclude"
            return
        }
        val kotlin = mapped[id] ?: byConvention(id, type)?.also { mapped[id] = it }
        if (kotlin == null) {
            finding(id, null, "no Kotlin type (looked for ${conventionNames(id, type).joinToString(" or ")})")
            return
        }
        if (override?.serializer == true) {
            used += "$id:serializer"
            return
        }
        val serializer = classes.serializerOf(kotlin)
        if (serializer == null) {
            finding(id, null, "${kotlin.qualifiedName} isn't @Serializable")
            return
        }
        when (type) {
            is LexType.Record -> {
                compareObject(id, type.record, serializer.descriptor, typed = true)
                checkRecordType(id, type, serializer)
                checkKeepsUnknown(id, override, kotlin)
            }
            is LexType.Obj -> {
                compareObject(id, type, serializer.descriptor, typed = true)
                checkKeepsUnknown(id, override, kotlin)
            }
            else -> Unit
        }
    }

    /**
     * A record or object that keeps unknown fields, by its override or by its namespace's default ([UnknownFieldKeepers]), must have them,
     * so an edit drops nothing a newer version or another app wrote; one opted out by its override has its reason (dev/lexicon-mirror).
     */
    private fun checkKeepsUnknown(id: DefId, override: DefOverride?, kotlin: KClass<*>) {
        // An override saying what the namespace default already does is stale.
        override?.keepUnknownFields?.takeIf { it != keepers.default(id) }?.let { used += "$id:keepUnknownFields" }
        if (!keepers.keeps(id)) return
        if (kotlin.memberProperties.none { it.name == UNKNOWN_FIELDS }) {
            val why = if (keepers.byDefault(id)) "its namespace keeps unknown fields" else "overridden to keep unknown fields"
            finding(id, null, "$why, but ${kotlin.qualifiedName} has no $UNKNOWN_FIELDS")
        }
    }

    private fun byConvention(id: DefId, type: LexType): KClass<*>? =
        conventionNames(id, type).firstNotNullOfOrNull { classes.find(it, overrides.packageOf(id.nsid)) }

    private fun conventionNames(id: DefId, type: LexType): List<String> {
        val segments = id.nsid.split('.')
        val name = if (id.name == DefId.MAIN) segments.last() else id.name
        return if (type is LexType.Record) {
            listOf(pascal(segments[segments.size - 2]) + pascal(name) + "Record", pascal(name) + "Record")
        } else {
            listOf(pascal(segments.last()) + pascal(name), pascal(name))
        }
    }

    /** Compares an object's properties with a class descriptor's elements; [typed] allows a `$type` element. */
    @Suppress("CyclomaticComplexMethod") // Each field is checked for presence, requiredness, defaults and overrides.
    private fun compareObject(id: DefId, obj: LexType.Obj, descriptor: SerialDescriptor, typed: Boolean, prefix: String = "") {
        if (descriptor.kind != StructureKind.CLASS && descriptor.kind != StructureKind.OBJECT) {
            finding(id, prefix.ifEmpty { null }, "Kotlin type ${descriptor.serialName} isn't a class (${descriptor.kind})")
            return
        }
        val fields = overrides.forDef(id)?.fields.orEmpty()
        val elements = (0 until descriptor.elementsCount).associateBy { descriptor.getElementName(it) }
        for ((name, property) in obj.properties) {
            val path = prefix + name
            val override = fields[path]
            val index = elements[name]
            if (index == null) {
                if (override?.unread == true) used += "$id.$path:unread" else finding(id, path, "the Kotlin type has no field $name")
                continue
            }
            val element = descriptor.getElementDescriptor(index)
            val optional = descriptor.isElementOptional(index)
            if (name in obj.required && name in obj.nullable) {
                // Only an upstream def we read, never write, may declare it: AtJson can't write the null.
                if (override?.lenient == true && element.isNullable) used += "$id.$path:lenient" else finding(id, path, REQUIRED_NULLABLE)
            } else if (name in obj.required) {
                if (element.isNullable) {
                    if (override?.lenient == true) used += "$id.$path:lenient"
                    else finding(id, path, "required in the lexicon, nullable in Kotlin")
                } else if (optional) {
                    if (override?.default == true) used += "$id.$path:default"
                    else finding(id, path, "required in the lexicon, has a default in Kotlin")
                }
            } else if (!element.isNullable && !optional) {
                finding(id, path, "optional in the lexicon, required in Kotlin")
            } else if (!element.isNullable && override?.default == true) {
                used += "$id.$path:default"
            }
            compareValue(id, path, property, element)
        }
        for ((name, index) in elements) {
            if (name in obj.properties) continue
            val path = prefix + name
            when {
                name == TYPE && typed && descriptor.isElementOptional(index) -> Unit
                fields[path]?.kotlinOnly == true -> used += "$id.$path:kotlinOnly"
                else -> finding(id, path, "the Kotlin type has a field $name the lexicon doesn't")
            }
        }
    }

    private fun compareValue(id: DefId, path: String, lex: LexType, descriptor: SerialDescriptor) {
        val override = overrides.forField(id, path)
        val actual = descriptor.serialName.removeSuffix("?")
        override?.type?.let { expected ->
            if (actual == expected) used += "$id.$path:type" else finding(id, path, "overridden as $expected, but Kotlin holds $actual")
            return
        }
        when (lex) {
            is LexType.Str -> {
                expect(id, path, lex.format?.let { overrides.formats[it] } ?: STRING, actual, lex.format)
                override?.constants?.let { fieldConstants(id, path, lex, it, override.names) }
            }
            is LexType.Integer -> {
                if (override?.long == true) {
                    if (actual == LONG) used += "$id.$path:long" else finding(id, path, "overridden as Long, but Kotlin holds $actual")
                } else {
                    expect(id, path, INT, actual, null)
                }
            }
            is LexType.Bool -> expect(id, path, BOOLEAN, actual, null)
            is LexType.Blob -> expect(id, path, overrides.formats["blob"] ?: "blob", actual, "blob")
            is LexType.CidLink -> expect(id, path, overrides.formats["cid-link"] ?: "cid-link", actual, "cid-link")
            is LexType.Unknown -> Unit
            is LexType.Array -> {
                if (descriptor.kind != StructureKind.LIST) {
                    finding(id, path, "an array in the lexicon, $actual in Kotlin")
                } else {
                    compareItems(id, "$path[]", lex.items, descriptor.getElementDescriptor(0))
                }
            }
            is LexType.Obj -> compareObject(id, lex, descriptor, typed = false, prefix = "$path.")
            is LexType.Ref -> compareRef(id, path, DefId.of(lex.ref, id.nsid), descriptor, actual)
            is LexType.Union -> compareUnion(id, path, lex, actual)
            else -> finding(id, path, "a ${lex::class.simpleName} can't be a field")
        }
    }

    /** An array's items, nullable in Kotlin only under a `lenient` override on their path (`x[]`). */
    private fun compareItems(id: DefId, path: String, lex: LexType, descriptor: SerialDescriptor) {
        if (descriptor.isNullable && overrides.lenient(id, path)) used += "$id.$path:lenient"
        compareValue(id, path, lex, descriptor)
    }

    /** A field's own known values, held in the object of constants the overrides name. */
    private fun fieldConstants(id: DefId, path: String, str: LexType.Str, name: String, names: Map<String, String>) {
        val values = (str.knownValues ?: str.enum).orEmpty().toSet()
        val holder =
            classes.find(name, overrides.packageOf(id.nsid))
                ?: return finding(id, path, "overrides name constants $name, which don't exist")
        val held = classes.constantsOf(holder)
        if (values.isEmpty()) return finding(id, path, "overrides name constants $name for a string with no known values")
        used += "$id.$path:constants"
        if (!held.containsAll(values)) finding(id, path, "${holder.qualifiedName} lacks known values ${(values - held).sorted()}")
        if (names.namesSomething(values)) used += "$id.$path:names"
    }

    @Suppress("ReturnCount") // An external ref, a dangling one and a mismatch each stop early.
    private fun compareRef(id: DefId, path: String, target: DefId, descriptor: SerialDescriptor, actual: String) {
        overrides.externalDefs[target]?.let { expected ->
            expect(id, path, expected, actual, target.toString())
            return
        }
        when (val type = lexicons[target]) {
            null -> Unit // A dangling ref, reported by the lexicon problems.
            is LexType.Str -> expect(id, path, type.format?.let { overrides.formats[it] } ?: STRING, actual, target.toString())
            is LexType.Token -> expect(id, path, STRING, actual, target.toString())
            is LexType.Obj,
            is LexType.Record -> {
                val known = mapped[target]
                if (known != null && classes.serialNameOf(known) != actual) {
                    finding(id, path, "refers to $target, held as ${known.qualifiedName}, but Kotlin holds $actual")
                    return
                }
                if (known == null) {
                    mapped[target] =
                        classes.bySerialName(actual)
                            ?: return finding(id, path, "refers to $target, but Kotlin holds $actual, which isn't a lexicon class")
                }
                check(target)
            }
            is LexType.Array -> compareValue(id, path, type, descriptor)
            else -> finding(id, path, "refers to $target, a ${type::class.simpleName}")
        }
    }

    private fun compareUnion(id: DefId, path: String, union: LexType.Union, actual: String) {
        val sealed = classes.bySerialName(actual)
        if (sealed == null || !sealed.isSealed) {
            finding(id, path, "a union in the lexicon, $actual in Kotlin, which isn't a sealed type")
            return
        }
        overrides.forField(id, path)?.union?.let { name ->
            // Used either way: a mismatch is its own finding, not a stale override.
            used += "$id.$path:union"
            if (classes.find(name, overrides.packageOf(id.nsid)) != sealed) {
                finding(id, path, "overridden as union $name, but Kotlin holds ${sealed.qualifiedName}")
            }
        }
        val members = sealed.sealedSubclasses
        val unknown = members.filter { it.simpleName == UNKNOWN }
        if (!union.closed && unknown.isEmpty()) finding(id, path, "an open union, but ${sealed.qualifiedName} has no $UNKNOWN member")
        val targets = union.refs.map { DefId.of(it, id.nsid) }
        val byType = members.filter { it !in unknown }.associateBy { member -> memberType(member, targets) }
        for (target in targets) {
            val member = byType[target.toString()]
            if (member == null) {
                finding(id, path, "union member $target has no member in ${sealed.qualifiedName} that decodes it and writes its \$type")
                continue
            }
            if (target !in mapped) mapped[target] = member
            check(target)
        }
        val expected = targets.map { it.toString() }.toSet()
        byType
            .filterKeys { it !in expected }
            .values
            .forEach { extra ->
                val allowed = overrides.forField(id, "$path|${extra.simpleName}")
                if (allowed?.kotlinOnly == true) used += "$id.$path|${extra.simpleName}:kotlinOnly"
                else finding(id, path, "${extra.qualifiedName} is a member of ${sealed.simpleName} but not of the lexicon's union")
            }
    }

    /** The def a union member writes as its `$type`: its `TYPE` constant, else what it encodes after decoding one of [targets]. */
    @Suppress("ReturnCount") // A TYPE constant answers at once; a serializer that can't decode answers null.
    private fun memberType(member: KClass<*>, targets: List<DefId>): String? {
        classes.typeConstantOf(member)?.let {
            return it
        }
        @Suppress("UNCHECKED_CAST") val serializer = classes.serializerOf(member) as? KSerializer<Any?> ?: return null
        return targets.firstNotNullOfOrNull { target ->
            val sample = Samples(lexicons).member(target) ?: return@firstNotNullOfOrNull null
            val written =
                try {
                    (json.encodeToJsonElement(serializer, json.decodeFromJsonElement(serializer, sample.untyped())) as? JsonObject)?.get(
                        TYPE,
                    )
                } catch (@Suppress("SwallowedException") e: SerializationException) {
                    null // A member that can't decode the sample isn't the def's.
                } catch (@Suppress("SwallowedException") e: IllegalArgumentException) {
                    null
                }
            (written as? JsonPrimitive)?.content?.takeIf { it == target.toString() }
        }
    }

    /** The sample without its `$type`, so what the Kotlin type encodes is its own default, not what it read. */
    private fun JsonObject.untyped(): JsonObject = JsonObject(this - TYPE)

    private fun expect(id: DefId, path: String, expected: String, actual: String, what: String?) {
        if (expected != actual) finding(id, path, "${what ?: "the lexicon type"} should be $expected in Kotlin, not $actual")
    }

    /** A record decodes from the least the lexicon allows and encodes `$type` as its NSID. */
    private fun checkRecordType(id: DefId, record: LexType.Record, serializer: KSerializer<*>) {
        val sample = Samples(lexicons).of(record.record, id.nsid)
        @Suppress("UNCHECKED_CAST") val any = serializer as KSerializer<Any?>
        val value =
            try {
                json.decodeFromJsonElement(any, sample.untyped())
            } catch (e: SerializationException) {
                finding(id, null, "doesn't decode the least the lexicon allows ($sample): ${e.message?.lineSequence()?.first()}")
                return
            } catch (e: IllegalArgumentException) {
                finding(id, null, "doesn't decode the least the lexicon allows ($sample): ${e.message?.lineSequence()?.first()}")
                return
            }
        val type = (json.encodeToJsonElement(any, value) as? JsonObject)?.get(TYPE) as? JsonPrimitive
        if (type?.content != id.nsid) finding(id, null, "encodes \$type as ${type?.content}, not ${id.nsid}")
    }

    // Queries and procedures.

    @Suppress("CyclomaticComplexMethod", "ReturnCount") // Queries and procedures, each with params, input and output or none.
    private fun checkMethod(id: DefId, type: LexType) {
        if (overrides.forDef(id)?.exclude == true) {
            used += "$id:exclude"
            return
        }
        val method = classes.methods[id.nsid]
        if (method == null) {
            finding(id, null, "no XrpcQuery or XrpcProcedure names ${id.nsid}")
            return
        }
        if (id.nsid in classes.duplicateMethods) finding(id, null, "more than one XrpcQuery or XrpcProcedure names ${id.nsid}")
        val (parameters, input, output) =
            when (type) {
                is LexType.Query -> Triple(type.parameters, null, type.output)
                is LexType.Procedure -> Triple(type.parameters, type.input, type.output)
                else -> return
            }
        if (type is LexType.Query && method.input != null) finding(id, null, "a query, but Kotlin has an XrpcProcedure")
        if (type is LexType.Procedure && method.input == null) finding(id, null, "a procedure, but Kotlin has an XrpcQuery")
        if (type is LexType.Query) {
            // Reported, not returned on: the output is still compared.
            val params = method.params
            when {
                params == null -> finding(id, "params", "Kotlin's params serializer can't be read")
                parameters == null || parameters.properties.isEmpty() ->
                    if (params.elementsCount != 0)
                        finding(id, "params", "the lexicon has no params, but Kotlin's ${params.serialName} has fields")
                else -> compareObject(id, parameters, params, typed = false, prefix = "params.")
            }
        }
        if (type is LexType.Procedure) compareBody(id, "input", input, method.input ?: return)
        compareBody(id, "output", output, method.output)
    }

    private fun compareBody(id: DefId, path: String, body: LexType.Body?, descriptor: SerialDescriptor) {
        val override = overrides.forField(id, path)
        val actual = descriptor.serialName.removeSuffix("?")
        if (override?.type != null) {
            if (actual == override.type) used += "$id.$path:type"
            else finding(id, path, "overridden as ${override.type}, but Kotlin holds $actual")
            return
        }
        val schema = body?.schema
        if (schema == null) {
            val empty = descriptor.elementsCount == 0 && (descriptor.kind == StructureKind.OBJECT || actual == UNIT)
            if (!empty) finding(id, path, "the lexicon has no $path schema, but Kotlin has $actual")
            return
        }
        when (schema) {
            is LexType.Obj -> compareObject(id, schema, descriptor, typed = false, prefix = "$path.")
            else -> compareValue(id, path, schema, descriptor)
        }
    }

    /**
     * A method the Kotlin calls or serves in a namespace the mirror covers needs its lexicon here: for `com.atproto` and `app.bsky`, a
     * vendored copy, so the set of copies can't fall behind what the code calls.
     */
    private fun unvendoredMethods() {
        for (nsid in classes.methods.keys + classes.duplicateMethods) {
            if (VENDORED_ONLY.any { nsid.startsWith("$it.") } && overrides.owns(nsid) && lexicons.doc(nsid) == null) {
                findings += "$nsid: Kotlin describes it, but lexicons/ has no lexicon for it (vendor it with updateUpstream, or add ours)"
            }
        }
    }

    // Tokens and known values.

    private fun checkToken(id: DefId) {
        if (overrides.forDef(id)?.exclude == true) {
            used += "$id:exclude"
            return
        }
        if (id.toString() !in classes.constants) finding(id, null, "no Kotlin constant holds \"$id\"")
    }

    private fun checkKnownValues(id: DefId, str: LexType.Str) {
        val override = overrides.forDef(id)
        if (override?.exclude == true) {
            used += "$id:exclude"
            return
        }
        val values = str.values.orEmpty().toSet()
        if (override?.names.orEmpty().namesSomething(values)) used += "$id:names"
        val holder =
            override?.constants?.let { name ->
                used += "$id:constants"
                classes.find(name, overrides.packageOf(id.nsid)) ?: return finding(id, null, "overrides name $name, which doesn't exist")
            } ?: byConvention(id, LexType.Obj(emptyMap()))
        val held = holder?.let { classes.constantsOf(it) }
        when {
            holder == null || held == null ->
                finding(
                    id,
                    null,
                    "no constants object holds its known values (looked for ${conventionNames(id, str).joinToString(" or ")})",
                )
            !held.containsAll(values) -> finding(id, null, "${holder.qualifiedName} lacks known values ${(values - held).sorted()}")
        }
    }

    // Space types.

    /** A space def is mirrored by an object (the overrides' `kotlin`, else `<Name>SpaceType`) holding its NSID, key and collections. */
    private fun checkSpace(id: DefId, space: LexType.Space) {
        if (overrides.forDef(id)?.exclude == true) {
            used += "$id:exclude"
            return
        }
        val name = pascal(if (id.name == DefId.MAIN) id.nsid.substringAfterLast('.') else id.name) + "SpaceType"
        val kotlin = mapped[id] ?: classes.find(name, overrides.packageOf(id.nsid))
        val instance = kotlin?.let { runCatching { it.objectInstance }.getOrNull() }
        if (instance == null) return finding(id, null, "no Kotlin object declares the space type (looked for $name)")
        fun read(getter: String): Any? = runCatching { instance.javaClass.getMethod(getter).invoke(instance) }.getOrNull()
        val static = classes.staticsOf(kotlin)
        if (static["NSID"] != id.nsid) finding(id, null, "${kotlin.qualifiedName}.NSID is ${static["NSID"]}, not ${id.nsid}")
        if (static["KEY"] != space.key) finding(id, null, "${kotlin.qualifiedName}.KEY is ${static["KEY"]}, not ${space.key}")
        val collections = read("getCollections")
        if (collections != space.collections)
            finding(id, null, "${kotlin.qualifiedName}.collections is $collections, not the lexicon's ${space.collections}")
    }

    private fun staleOverrides(covered: Set<DefId>) {
        // A dependency's entries are its own module's to check.
        val owned = overrides.defs.mapKeys { DefId.parse(it.key) to it.key }.filterKeys { (id, _) -> overrides.owns(id.nsid) }
        for ((ids, entry) in owned) {
            val (id, key) = ids
            if (id !in covered) {
                findings += "$key: stale override: no such def"
                continue
            }
            val flags =
                listOfNotNull(
                    "exclude".takeIf { entry.exclude },
                    "kotlin".takeIf { entry.kotlin != null },
                    "serializer".takeIf { entry.serializer },
                    "constants".takeIf { entry.constants != null },
                    "names".takeIf { entry.names.isNotEmpty() },
                    "keepUnknownFields".takeIf { entry.keepUnknownFields != null },
                )
            flags.filter { "$id:$it" !in used }.forEach { findings += "$key: stale override: $it changes nothing" }
            for ((field, f) in entry.fields) {
                val fieldFlags =
                    listOfNotNull(
                        "long".takeIf { f.long },
                        "default".takeIf { f.default },
                        "lenient".takeIf { f.lenient },
                        "type".takeIf { f.type != null },
                        "kotlinOnly".takeIf { f.kotlinOnly },
                        "unread".takeIf { f.unread },
                        "union".takeIf { f.union != null },
                        "constants".takeIf { f.constants != null },
                        "names".takeIf { f.names.isNotEmpty() },
                    )
                fieldFlags.filter { "$id.$field:$it" !in used }.forEach { findings += "$key.$field: stale override: $it changes nothing" }
            }
        }
    }

    /**
     * The overrides' constant names change something: every one names a known value, and at least one differs from the name the generator
     * would give it unasked.
     */
    private fun Map<String, String>.namesSomething(values: Set<String>): Boolean {
        if (isEmpty() || !keys.all { it in values }) return false
        val derived = Generator.constantNames(values.toList(), emptyMap())
        return any { (value, name) -> derived[value] != name }
    }

    /** A string's known values, open or closed. */
    private val LexType.Str.values: List<String>?
        get() = knownValues ?: enum

    private fun finding(id: DefId, field: String?, message: String) {
        findings += if (field == null) "$id: $message" else "$id.$field: $message"
    }

    private companion object {
        /** Namespaces whose lexicons are only ever vendored copies, never ours (dev/lexicon-mirror). */
        private val VENDORED_ONLY = listOf("com.atproto", "app.bsky")

        const val TYPE = "\$type"
        const val REQUIRED_NULLABLE =
            "required and nullable in the lexicon, which AtJson can't write: it leaves nulls out, and the key with them"
        const val UNKNOWN = "Unknown"
        const val UNKNOWN_FIELDS = "unknownFields"
        const val STRING = "kotlin.String"
        const val INT = "kotlin.Int"
        const val LONG = "kotlin.Long"
        const val BOOLEAN = "kotlin.Boolean"
        const val UNIT = "kotlin.Unit"

        fun pascal(name: String): String = name.replaceFirstChar { it.uppercaseChar() }
    }
}

/** The XRPC descriptor of one method, read from its `XrpcQuery` or `XrpcProcedure` by reflection. */
class MethodDescriptor(val nsid: String, val params: SerialDescriptor?, val input: SerialDescriptor?, val output: SerialDescriptor)

/** The classes of the mirror's packages, found on the classpath, with what the check asks of them. */
class KotlinClasses(val all: List<KClass<*>>) {
    private val bySerial: Map<String, KClass<*>> by lazy {
        all.mapNotNull { type -> serialNameOf(type)?.let { it to type } }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.first() }
    }

    fun serializerOf(type: KClass<*>): KSerializer<*>? =
        if (type.typeParameters.isNotEmpty()) null else runCatching { serializerOrNull(type.starProjectedType) }.getOrNull()

    fun serialNameOf(type: KClass<*>): String? = serializerOf(type)?.descriptor?.serialName

    fun bySerialName(name: String): KClass<*>? = bySerial[name]

    /** The class [name] names: qualified, or simple (nested with dots) within [pkg]. */
    fun find(name: String, pkg: String?): KClass<*>? =
        all.firstOrNull { it.qualifiedName == name } ?: pkg?.let { p -> all.firstOrNull { it.qualifiedName == "$p.$name" } }

    /** The value of a class's `TYPE` constant, which a union member names its def with. */
    fun typeConstantOf(type: KClass<*>): String? = runCatching {
        type.java.getField("TYPE").takeIf { Modifier.isStatic(it.modifiers) }?.get(null) as? String
    }
        .getOrNull()

    /** Every String constant a class declares. */
    fun constantsOf(type: KClass<*>): Set<String> = staticsOf(type).values.toSet()

    /** Every String constant a class declares, by name. */
    fun staticsOf(type: KClass<*>): Map<String, String> =
        type.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && Modifier.isFinal(it.modifiers) && it.type == String::class.java }
            .mapNotNull { field ->
                runCatching {
                    field.isAccessible = true
                    (field.get(null) as? String)?.let { field.name to it }
                }
                    .getOrNull()
            }
            .toMap()

    val constants: Set<String> by lazy { all.flatMap { constantsOf(it) }.toSet() }

    /** Each XRPC method by NSID, from every object's properties typed `XrpcQuery` or `XrpcProcedure`. */
    val methods: Map<String, MethodDescriptor> by lazy {
        methodInstances.associate { method ->
            fun serializer(name: String): SerialDescriptor? = runCatching {
                (method.javaClass.getMethod(name).invoke(method) as KSerializer<*>).descriptor
            }
                .getOrNull()
            val nsid = nsidOf(method)
            nsid to
                MethodDescriptor(
                    nsid,
                    serializer("getParams"),
                    serializer("getInput"),
                    serializer("getOutput") ?: error("$nsid has no output serializer"),
                )
        }
    }

    /** NSIDs more than one `XrpcQuery` or `XrpcProcedure` names, of which [methods] holds only one. */
    val duplicateMethods: Set<String> by lazy { methodInstances.groupBy(::nsidOf).filterValues { it.size > 1 }.keys }

    /** Every `XrpcQuery` and `XrpcProcedure` the objects' properties hold, each instance once. */
    private val methodInstances: List<Any> by lazy {
        val found =
            all.mapNotNull { runCatching { it.objectInstance }.getOrNull() }
                .flatMap { instance ->
                    instance.javaClass.methods
                        .filter { it.parameterCount == 0 && it.returnType.simpleName in METHOD_TYPES }
                        .mapNotNull { it.invoke(instance) }
                }
        found.filterIndexed { index, method -> found.indexOfFirst { it === method } == index }
    }

    private fun nsidOf(method: Any): String = method.javaClass.getMethod("getNsid").invoke(method) as String

    companion object {
        private val METHOD_TYPES = setOf("XrpcQuery", "XrpcProcedure")

        /** Every class in [packages] (not their subpackages) on [loader]'s classpath, nested ones included. */
        fun scan(packages: Collection<String>, loader: ClassLoader = Thread.currentThread().contextClassLoader): KotlinClasses =
            KotlinClasses(
                packages
                    .flatMap { pkg -> ClasspathScan.classNames(pkg, loader) }
                    .distinct()
                    .sorted()
                    .mapNotNull { name -> runCatching { Class.forName(name, false, loader).kotlin.also { it.qualifiedName } }.getOrNull() }
                    .filter { runCatching { it.qualifiedName != null }.getOrDefault(false) },
            )
    }
}
