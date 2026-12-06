package io.github.solcott.activitytracker.tools.lexicon

import com.squareup.kotlinpoet.AnnotationSpec
import com.squareup.kotlinpoet.BOOLEAN
import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.FileSpec
import com.squareup.kotlinpoet.FunSpec
import com.squareup.kotlinpoet.INT
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LIST
import com.squareup.kotlinpoet.LONG
import com.squareup.kotlinpoet.ParameterSpec
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.TypeName
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.WildcardTypeName
import java.io.File

/**
 * Writes the Kotlin mirror of the namespaces the overrides file marks `generated` (dev/lexicon-mirror), in the shape the hand-written
 * mirror has: `@Serializable` data classes with required fields first and optional ones `T? = null`, records and union members carrying
 * `$type`, known values as objects of constants, unions as sealed interfaces with an `Unknown` member, and queries and procedures as
 * objects holding their bodies and an `XrpcQuery` or `XrpcProcedure`. Each top-level type gets a file of its own.
 */
@Suppress("TooManyFunctions") // One function per kind of def and per piece of a type, as KotlinPoet builds them.
class Generator(private val lexicons: LexiconSet, private val overrides: Overrides) {
    private val nodes = linkedMapOf<ClassName, Node>()
    private val problems = mutableListOf<String>()

    /** The files, or an [IllegalStateException] naming every def it can't generate. */
    fun files(): List<FileSpec> {
        nodes.clear()
        problems.clear()
        nested.clear()
        extras.clear()
        unionNames.clear()
        val defs = lexicons.defs.filter { overrides.isGenerated(it.id.nsid) && overrides.forDef(it.id)?.exclude != true }
        defs.forEach(::register)
        defs.forEach(::walk)
        check(problems.isEmpty()) { "Can't generate the lexicon mirror:\n" + problems.joinToString("\n") { "  $it" } }
        nodes.keys
            .filter { name -> name.enclosingClassName()?.let { it !in nodes } == true }
            .forEach { problems += "$it is nested in ${it.enclosingClassName()}, which isn't generated" }
        check(problems.isEmpty()) { "Can't generate the lexicon mirror:\n" + problems.joinToString("\n") { "  $it" } }
        val specs = nodes.keys.associateWith { build(it) }
        check(problems.isEmpty()) { "Can't generate the lexicon mirror:\n" + problems.joinToString("\n") { "  $it" } }
        nodes.keys.filter { it.enclosingClassName() == null }.forEach { top -> nest(top, specs) }
        return nodes.keys
            .filter { it.enclosingClassName() == null }
            .sortedBy { it.canonicalName }
            .map { top ->
                FileSpec.builder(top)
                    .addFileComment(
                        "Generated from lexicons/ by :tools-lexicon (dev/lexicon-mirror). Don't edit: change the lexicon or the overrides.",
                    )
                    .indent("    ")
                    .addType(nested.getValue(top))
                    .apply { extras[top].orEmpty().forEach(::addType) }
                    .build()
            }
    }

    /** Writes [files] to [dir], replacing what was there. */
    fun writeTo(dir: File) {
        val files = files()
        dir.deleteRecursively()
        dir.mkdirs()
        files.forEach { it.writeTo(dir) }
    }

    // What there is to generate.

    private sealed interface Node

    /** An object or record def as a data class; [typed] ones carry `$type` (records and union members). */
    private class DataNode(val id: DefId, val obj: LexType.Obj, val description: String?) : Node {
        var typed = false
        val unions = linkedSetOf<ClassName>()
    }

    private class UnionNode(val refs: List<DefId>, val closed: Boolean, val description: String?) : Node

    private class ConstantsNode(val what: String) : Node {
        val values = linkedSetOf<String>()
        val names = mutableMapOf<String, String>()
        var description: String? = null
    }

    private class MethodNode(val id: DefId, val type: LexType) : Node

    /** Classes no def has but the overrides name, nested in or beside generated ones (a method's bodies). */
    private class BodyNode(val id: DefId, val obj: LexType.Obj, val path: String) : Node

    /** The class each union field (by def and path) is held as, as [field] named it. */
    private val unionNames = mutableMapOf<Pair<DefId, String>, ClassName>()

    private fun register(def: Def) {
        val id = def.id
        val override = overrides.forDef(id)
        when (val type = def.type) {
            is LexType.Record -> add(className(id, type), DataNode(id, type.record, type.description).also { it.typed = true })
            is LexType.Obj -> add(className(id, type), DataNode(id, type, type.description))
            is LexType.Query,
            is LexType.Procedure -> add(className(id, type), MethodNode(id, type))
            is LexType.Str ->
                (type.knownValues ?: type.enum)?.let { values ->
                    constants(resolve(override?.constants ?: pascal(id.defName), id.nsid), id.toString(), values, override?.names.orEmpty())
                        .also { it.description = it.description ?: type.description }
                }
            else -> Unit
        }
    }

    private fun add(name: ClassName, node: Node) {
        if (nodes.putIfAbsent(name, node) != null) problems += "$name is generated twice; name one of them in the overrides (kotlin)"
    }

    private fun constants(name: ClassName, what: String, values: List<String>, names: Map<String, String>): ConstantsNode {
        val node = nodes.getOrPut(name) { ConstantsNode(what) } as? ConstantsNode
        if (node == null) {
            problems += "$what: $name holds constants but is also another type"
            return ConstantsNode(what)
        }
        node.values += values
        node.names += names
        return node
    }

    /** Registers the unions, field constants and copies the fields of each def call for. */
    private fun walk(def: Def) {
        when (val type = def.type) {
            is LexType.Record -> fields(def.id, type.record, "", className(def.id, type))
            is LexType.Obj -> fields(def.id, type, "", className(def.id, type))
            is LexType.Query -> {
                val owner = className(def.id, type)
                type.parameters?.let { body(def.id, it, "params.", owner.nestedClass("Params")) }
                type.output?.schema?.let { schema(def.id, it, "output", owner.nestedClass("Output")) }
            }
            is LexType.Procedure -> {
                val owner = className(def.id, type)
                type.input?.schema?.let { schema(def.id, it, "input", owner.nestedClass("Input")) }
                type.output?.schema?.let { schema(def.id, it, "output", owner.nestedClass("Output")) }
            }
            else -> Unit
        }
    }

    private fun schema(id: DefId, schema: LexType, path: String, name: ClassName) {
        if (overrides.forDef(id)?.fields?.get(path)?.type != null) return
        when (schema) {
            is LexType.Obj -> body(id, schema, "$path.", name)
            is LexType.Ref -> Unit
            else -> problems += "$id.$path: a ${schema::class.simpleName} body isn't supported"
        }
    }

    private fun body(id: DefId, obj: LexType.Obj, path: String, name: ClassName) {
        if (obj.properties.isEmpty()) return
        add(name, BodyNode(id, obj, path))
        fields(id, obj, path, name)
    }

    private fun fields(id: DefId, obj: LexType.Obj, prefix: String, owner: ClassName) {
        for ((name, property) in obj.properties) {
            if (name in obj.required && name in obj.nullable)
                problems += "$id.$prefix$name: required and nullable, which AtJson can't write: it leaves nulls out, and the key with them"
            field(id, prefix + name, property, owner)
        }
    }

    @Suppress("CyclomaticComplexMethod") // Each kind of field registers what it needs: a union, constants or a copy.
    private fun field(id: DefId, path: String, type: LexType, owner: ClassName) {
        val override = overrides.forDef(id)?.fields?.get(path)
        when (type) {
            is LexType.Array -> field(id, "$path[]", type.items, owner)
            is LexType.Union -> {
                // Named from every class it sits in (`UpdateSubject` + `Input` + `Subject`), so two methods' bodies never share a name.
                val name =
                    override?.union?.let { resolve(it, id.nsid) }
                        ?: ClassName(
                            owner.packageName,
                            owner.simpleNames.joinToString("") + pascal(path.substringAfterLast('.').removeSuffix("[]")),
                        )
                val refs = type.refs.map { DefId.of(it, id.nsid) }
                val existing = nodes[name]
                if (existing == null) add(name, UnionNode(refs, type.closed, type.description))
                else if (existing !is UnionNode || existing.refs != refs) problems += "$id.$path: $name is already another type"
                unionNames[id to path] = name
                for (ref in refs) {
                    val member = memberNode(ref)
                    if (member == null) {
                        problems += "$id.$path: union member $ref isn't an object generated here"
                        continue
                    }
                    member.typed = true
                    member.unions += name
                }
            }
            is LexType.Str ->
                override?.constants?.let { holder ->
                    val values = type.knownValues ?: type.enum
                    if (values == null) problems += "$id.$path: constants for a string with no known values"
                    else
                        constants(resolve(holder, id.nsid), "$id.$path", values, override.names).also {
                            it.description = it.description ?: type.description
                        }
                }
            is LexType.Ref -> copy(id, path, DefId.of(type.ref, id.nsid), override)
            is LexType.Obj -> problems += "$id.$path: an inline object isn't supported; make it a def"
            else -> Unit
        }
    }

    /** A field `type` naming a class no def has, in a generated package, for a def generated here: the def again under that name. */
    @Suppress("ReturnCount") // Each way a field isn't a copy returns as soon as it shows.
    private fun copy(id: DefId, path: String, target: DefId, override: FieldOverride?) {
        val name = override?.type?.let { resolve(it, id.nsid) } ?: return
        if (name in nodes || !overrides.isGenerated(target.nsid)) return
        if (overrides.packageOf(target.nsid) != name.packageName) return
        val type = lexicons[target] as? LexType.Obj ?: return problems.plusAssign("$id.$path: a copy of $target, which isn't an object")
        add(name, DataNode(target, type, type.description).also { it.typed = memberOfAnyUnion(target) })
    }

    private fun memberOfAnyUnion(id: DefId): Boolean = lexicons.defs.any { def -> def.type.unionRefs(def.id.nsid).contains(id) }

    private fun LexType.unionRefs(nsid: String): List<DefId> =
        when (this) {
            is LexType.Union -> refs.map { DefId.of(it, nsid) }
            is LexType.Array -> items.unionRefs(nsid)
            is LexType.Obj -> properties.values.flatMap { it.unionRefs(nsid) }
            is LexType.Record -> record.unionRefs(nsid)
            is LexType.Query -> listOfNotNull(parameters, output?.schema).flatMap { it.unionRefs(nsid) }
            is LexType.Procedure -> listOfNotNull(parameters, input?.schema, output?.schema).flatMap { it.unionRefs(nsid) }
            else -> emptyList()
        }

    @Suppress("ReturnCount") // A member outside the lexicons or the generated namespaces has no node.
    private fun memberNode(id: DefId): DataNode? {
        val type = lexicons[id] ?: return null
        if (!overrides.isGenerated(id.nsid)) return null
        return nodes[className(id, type)] as? DataNode
    }

    // Names.

    /** The class a def is generated as: the overrides' `kotlin`, else a record `<Name>Record` and anything else `<Name>`. */
    private fun className(id: DefId, type: LexType): ClassName {
        overrides.forDef(id)?.kotlin?.let {
            return resolve(it, id.nsid)
        }
        val base = pascal(id.defName)
        return ClassName(packageOf(id.nsid), if (type is LexType.Record) base + "Record" else base)
    }

    private fun packageOf(nsid: String): String = overrides.packageOf(nsid) ?: error("$nsid has no package in the overrides")

    /**
     * [name] as the overrides write it: qualified (starting with a lower-case package), or simple and nested with dots in [nsid]'s package.
     */
    private fun resolve(name: String, nsid: String): ClassName {
        val parts = name.split('.')
        val first = parts.indexOfFirst { it.first().isUpperCase() }
        return if (first <= 0) ClassName(packageOf(nsid), parts) else ClassName(parts.take(first).joinToString("."), parts.drop(first))
    }

    private val DefId.defName: String
        get() = if (name == DefId.MAIN) nsid.substringAfterLast('.') else name

    // Building.

    private val nested = mutableMapOf<ClassName, TypeSpec>()
    private val extras = mutableMapOf<ClassName, MutableList<TypeSpec>>()

    private fun nest(name: ClassName, specs: Map<ClassName, TypeSpec>): TypeSpec {
        val spec = specs.getValue(name)
        val children = nodes.keys.filter { it.enclosingClassName() == name }.sortedBy { childOrder(it) }
        val built =
            spec
                .toBuilder()
                .apply {
                    children.forEach { addType(nest(it, specs)) }
                    if ((nodes[name] as? UnionNode)?.closed == false) addType(unknownMember(name))
                }
                .build()
        nested[name] = built
        return built
    }

    /** Members and bodies in the order they're named, and `Unknown` last. */
    private fun childOrder(name: ClassName): String =
        when (val parent = name.enclosingClassName()?.let { nodes[it] }) {
            is UnionNode ->
                parent.refs.indexOfFirst { ref -> lexicons[ref]?.let { className(ref, it) } == name }.toString().padStart(ORDER_DIGITS, '0')
            is MethodNode -> listOf("Params", "Input", "Output").indexOf(name.simpleName).toString()
            else -> name.simpleName
        }

    private fun build(name: ClassName): TypeSpec =
        when (val node = nodes.getValue(name)) {
            is DataNode ->
                dataClass(name, node.id, node.obj, node.description, if (node.typed) node.id.toString() else null, node.unions, "")
            is BodyNode -> dataClass(name, node.id, node.obj, null, null, emptySet(), node.path)
            is UnionNode -> union(name, node)
            is ConstantsNode -> constantsObject(name, node)
            is MethodNode -> method(name, node)
        }

    @Suppress(
        "CyclomaticComplexMethod",
        "LongParameterList",
    ) // A record, a def, a body or a copy, each field required, optional or defaulted.
    private fun dataClass(
        name: ClassName,
        id: DefId,
        obj: LexType.Obj,
        description: String?,
        type: String?,
        unions: Set<ClassName>,
        prefix: String,
    ): TypeSpec {
        val override = overrides.forDef(id)
        val keepUnknown = override?.keepUnknownFields == true && prefix.isEmpty()
        val builder = TypeSpec.classBuilder(name).addModifiers(KModifier.DATA).addAnnotation(IMMUTABLE)
        kdoc(if (prefix.isEmpty()) "`$id`" else null, description)?.let { builder.addKdoc("%L", it) }
        if (keepUnknown) {
            builder.addAnnotation(AnnotationSpec.builder(OPT_IN).addMember("%T::class", EXPERIMENTAL_SERIALIZATION).build())
            builder.addAnnotation(KEEP_GENERATED_SERIALIZER)
            builder.addAnnotation(AnnotationSpec.builder(SERIALIZABLE).addMember("with = %T::class", serializerName(name)).build())
            extras.getOrPut(top(name)) { mutableListOf() } += keepUnknownSerializer(name)
        } else {
            builder.addAnnotation(SERIALIZABLE)
        }
        unions.forEach { builder.addSuperinterface(it) }
        val constructor = FunSpec.constructorBuilder()
        val ordered = obj.properties.entries.sortedBy { (field, _) -> if (field in obj.required && field !in obj.nullable) 0 else 1 }
        for ((field, lex) in ordered) {
            val path = prefix + field
            val fieldOverride = override?.fields?.get(path)
            val property = fieldOverride?.property ?: camel(field)
            if (property == "self") problems += "$id.$path: a property named self can't reach Swift; name it in the overrides (property)"
            if (field == TYPE_FIELD || property == "type" && type != null) problems += "$id.$path: clashes with \$type"
            val required = field in obj.required && field !in obj.nullable
            val default = fieldOverride?.takeIf { it.default }?.let { defaultOf(id, path, lex) }
            val kotlinType = typeOf(id, path, lex).copy(nullable = !required && default == null || fieldOverride?.lenient == true)
            val parameter = ParameterSpec.builder(property, kotlinType)
            when {
                default != null -> parameter.defaultValue(default)
                kotlinType.isNullable -> parameter.defaultValue("null")
            }
            constructor.addParameter(parameter.build())
            val spec = PropertySpec.builder(property, kotlinType).initializer(property)
            if (property != field) spec.addAnnotation(serialName(field))
            sanitize(lex.description)?.let { spec.addKdoc("%L", it) }
            builder.addProperty(spec.build())
        }
        if (type != null) {
            constructor.addParameter(ParameterSpec.builder("type", STRING).defaultValue("TYPE").build())
            builder.addProperty(PropertySpec.builder("type", STRING).initializer("type").addAnnotation(serialName(TYPE_FIELD)).build())
        }
        if (keepUnknown) {
            constructor.addParameter(
                ParameterSpec.builder("unknownFields", JSON_OBJECT).defaultValue("%T(emptyMap())", JSON_OBJECT).build(),
            )
            builder.addProperty(
                PropertySpec.builder("unknownFields", JSON_OBJECT)
                    .initializer("unknownFields")
                    .addAnnotation(TRANSIENT)
                    .addKdoc("Fields this mirror doesn't know, written back as they came.")
                    .build(),
            )
        }
        builder.primaryConstructor(constructor.build())
        val companion = TypeSpec.companionObjectBuilder()
        if (type != null) companion.addProperty(constant("TYPE", type))
        if (prefix.isEmpty()) limits(obj).forEach(companion::addProperty)
        builder.addType(companion.build())
        return builder.build()
    }

    private fun keepUnknownSerializer(name: ClassName): TypeSpec =
        TypeSpec.objectBuilder(serializerName(name))
            .addModifiers(KModifier.INTERNAL)
            .superclass(KEEP_UNKNOWN_FIELDS_SERIALIZER.parameterizedBy(name))
            .addSuperclassConstructorParameter("%T.generatedSerializer()", name)
            .addFunction(
                FunSpec.builder("unknownOf")
                    .addModifiers(KModifier.OVERRIDE)
                    .addParameter("value", name)
                    .returns(JSON_OBJECT)
                    .addStatement("return value.unknownFields")
                    .build(),
            )
            .addFunction(
                FunSpec.builder("withUnknown")
                    .addModifiers(KModifier.OVERRIDE)
                    .addParameter("value", name)
                    .addParameter("unknown", JSON_OBJECT)
                    .returns(name)
                    .addStatement("return value.copy(unknownFields = unknown)")
                    .build(),
            )
            .build()

    @Suppress("LongMethod") // The sealed interface and its serializer, which must agree member by member.
    private fun union(name: ClassName, node: UnionNode): TypeSpec {
        val builder =
            TypeSpec.interfaceBuilder(name)
                .addModifiers(KModifier.SEALED)
                .addAnnotation(IMMUTABLE)
                .addAnnotation(AnnotationSpec.builder(SERIALIZABLE).addMember("with = %T::class", serializerName(name)).build())
        builder.addKdoc(
            "%L",
            listOfNotNull(
                    sanitize(node.description),
                    "A union of ${node.refs.joinToString { "`$it`" }}" +
                        if (node.closed) ", closed." else "; [Unknown] holds any other member as it came.",
                )
                .joinToString("\n\n"),
        )
        val members = node.refs.mapNotNull { ref -> lexicons[ref]?.let { className(ref, it) } }
        val memberFor = CodeBlock.builder().beginControlFlow("return when (type)")
        members.forEach { memberFor.addStatement("%T.TYPE -> %T.serializer()", it, it) }
        memberFor.addStatement("else -> null").endControlFlow()
        val encode = CodeBlock.builder().beginControlFlow("when (value)")
        members.forEach { encode.addStatement("is %T -> encoder.encodeSerializableValue(%T.serializer(), value)", it, it) }
        if (!node.closed) encode.addStatement("is %T -> encoder.encodeJsonElement(value.json)", name.nestedClass("Unknown"))
        encode.endControlFlow()
        val serializer =
            TypeSpec.objectBuilder(serializerName(name))
                .addModifiers(KModifier.INTERNAL)
                .superclass(OPEN_UNION_SERIALIZER.parameterizedBy(name))
                .addSuperclassConstructorParameter("%S", name.simpleNames.joinToString("."))
                .addFunction(
                    FunSpec.builder("memberFor")
                        .addModifiers(KModifier.OVERRIDE)
                        .addParameter("type", STRING.copy(nullable = true))
                        .returns(K_SERIALIZER.parameterizedBy(WildcardTypeName.producerOf(name)).copy(nullable = true))
                        .addCode(memberFor.build())
                        .build(),
                )
                .addFunction(
                    FunSpec.builder("unknown")
                        .addModifiers(KModifier.OVERRIDE)
                        .addParameter("json", JSON_OBJECT)
                        .returns(name)
                        .apply {
                            if (node.closed)
                                addStatement(
                                    "throw %T(%S + json[%S])",
                                    SERIALIZATION_EXCEPTION,
                                    "${name.simpleName} has no member ",
                                    TYPE_FIELD,
                                )
                            else addStatement("return %T(json)", name.nestedClass("Unknown"))
                        }
                        .build(),
                )
                .addFunction(
                    FunSpec.builder("encode")
                        .addModifiers(KModifier.OVERRIDE)
                        .addParameter("encoder", JSON_ENCODER)
                        .addParameter("value", name)
                        .addCode(encode.build())
                        .build(),
                )
                .build()
        extras.getOrPut(top(name)) { mutableListOf() } += serializer
        return builder.build()
    }

    private fun unknownMember(union: ClassName): TypeSpec =
        TypeSpec.classBuilder("Unknown")
            .addModifiers(KModifier.DATA)
            .addAnnotation(IMMUTABLE)
            .addKdoc("A member this mirror doesn't know, kept as it came.")
            .addSuperinterface(union)
            .primaryConstructor(FunSpec.constructorBuilder().addParameter("json", JSON_OBJECT).build())
            .addProperty(PropertySpec.builder("json", JSON_OBJECT).initializer("json").build())
            .build()

    private fun constantsObject(name: ClassName, node: ConstantsNode): TypeSpec {
        val builder = TypeSpec.objectBuilder(name)
        builder.addKdoc(
            "%L",
            listOfNotNull("Known values of `${node.what}`, an open string.", sanitize(node.description)).joinToString("\n\n"),
        )
        val names = constantNames(node.values.toList(), node.names)
        if (names.values.toSet().size != names.size)
            problems += "${node.what}: two known values make the same constant name ($names); name them in the overrides (names)"
        names.forEach { (value, constant) -> builder.addProperty(constant(constant, value)) }
        builder.addProperty(
            PropertySpec.builder("all", LIST.parameterizedBy(STRING))
                .addKdoc("Every known value, in the lexicon's order.")
                .initializer("listOf(%L)", names.values.joinToString())
                .build(),
        )
        return builder.build()
    }

    private fun method(name: ClassName, node: MethodNode): TypeSpec {
        val id = node.id
        val builder = TypeSpec.objectBuilder(name)
        builder.addKdoc("%L", listOfNotNull("`$id`", sanitize(node.type.description)).joinToString(": "))
        builder.addProperty(constant("NSID", id.nsid))
        val fields = overrides.forDef(id)?.fields.orEmpty()
        fun body(path: String, body: LexType.Body?, nestedName: String, none: TypeName): TypeName {
            fields[path]?.type?.let {
                return resolve(it, id.nsid)
            }
            return when (val schema = body?.schema) {
                is LexType.Obj -> if (schema.properties.isEmpty()) none else name.nestedClass(nestedName)
                is LexType.Ref -> typeOf(id, path, schema)
                else -> none
            }
        }
        fun serializer(type: TypeName): CodeBlock =
            if (type == NO_PARAMS_TYPE) CodeBlock.of("%M", NO_PARAMS) else CodeBlock.of("%T.serializer()", type)
        val (descriptor, first, output) =
            when (val type = node.type) {
                is LexType.Query -> {
                    type.parameters?.let { limits(it).forEach(builder::addProperty) }
                    errors(type.errors).forEach(builder::addProperty)
                    val params = if (type.parameters?.properties.isNullOrEmpty()) NO_PARAMS_TYPE else name.nestedClass("Params")
                    MethodTypes(XRPC_QUERY, params, body("output", type.output, "Output", NO_OUTPUT))
                }
                is LexType.Procedure -> {
                    (type.input?.schema as? LexType.Obj)?.let { limits(it).forEach(builder::addProperty) }
                    errors(type.errors).forEach(builder::addProperty)
                    MethodTypes(
                        XRPC_PROCEDURE,
                        body("input", type.input, "Input", NO_PARAMS_TYPE),
                        body("output", type.output, "Output", NO_OUTPUT),
                    )
                }
                else -> error("$id isn't a method")
            }
        builder.addProperty(
            PropertySpec.builder("method", descriptor.parameterizedBy(first, output))
                .initializer("%T(NSID, %L, %L)", descriptor, serializer(first), serializer(output))
                .build(),
        )
        return builder.build()
    }

    private data class MethodTypes(val descriptor: ClassName, val first: TypeName, val output: TypeName)

    private fun errors(names: List<String>): List<PropertySpec> = names.distinct().map { constant(screaming(words(it)), it) }

    /**
     * `MAX_*` constants for each field's limits: a string's graphemes and length, an integer's maximum, an array's items, a blob's size.
     */
    private fun limits(obj: LexType.Obj): List<PropertySpec> =
        obj.properties.flatMap { (field, type) ->
            val name = screaming(words(field))
            when (type) {
                is LexType.Str ->
                    listOfNotNull(
                        type.maxGraphemes?.let { constant("MAX_${name}_GRAPHEMES", it.toLong()) },
                        type.maxLength?.let { constant("MAX_${name}_LENGTH", it.toLong()) },
                    )
                is LexType.Integer -> listOfNotNull(type.maximum?.let { constant("MAX_$name", it) })
                is LexType.Array -> listOfNotNull(type.maxLength?.let { constant("MAX_$name", it.toLong()) })
                is LexType.Blob -> listOfNotNull(type.maxSize?.let { constant("MAX_${name}_SIZE", it) })
                else -> emptyList()
            }
        }

    private fun constant(name: String, value: String): PropertySpec =
        PropertySpec.builder(name, STRING).addModifiers(KModifier.CONST).initializer("%S", value).build()

    private fun constant(name: String, value: Long): PropertySpec =
        if (value in Int.MIN_VALUE..Int.MAX_VALUE)
            PropertySpec.builder(name, INT).addModifiers(KModifier.CONST).initializer("%L", value).build()
        else PropertySpec.builder(name, LONG).addModifiers(KModifier.CONST).initializer("%LL", value).build()

    // Types and defaults.

    private fun typeOf(id: DefId, path: String, lex: LexType): TypeName {
        overrides.forDef(id)?.fields?.get(path)?.type?.let {
            return resolve(it, id.nsid)
        }
        return when (lex) {
            is LexType.Str -> format(lex.format)
            is LexType.Integer -> if (overrides.forDef(id)?.fields?.get(path)?.long == true) LONG else INT
            is LexType.Bool -> BOOLEAN
            is LexType.Blob -> overrides.formats["blob"]?.let(ClassName::bestGuess) ?: JSON_OBJECT
            is LexType.Unknown -> JSON_ELEMENT
            is LexType.Array -> LIST.parameterizedBy(typeOf(id, "$path[]", lex.items))
            is LexType.Union ->
                unionNames[id to path]
                    ?: run {
                        problems += "$id.$path: a union no field registered"
                        JSON_OBJECT
                    }
            is LexType.Ref -> refType(id, path, DefId.of(lex.ref, id.nsid))
            else -> {
                problems += "$id.$path: a ${lex::class.simpleName} can't be a field"
                STRING
            }
        }
    }

    private fun refType(id: DefId, path: String, target: DefId): TypeName {
        overrides.externalDefs[target]?.let {
            return ClassName.bestGuess(it)
        }
        return when (val type = lexicons[target]) {
            is LexType.Obj,
            is LexType.Record ->
                if (overrides.packageOf(target.nsid) != null) className(target, type)
                else {
                    problems += "$id.$path: refers to $target, which has no Kotlin package"
                    JSON_OBJECT
                }
            is LexType.Str -> format(type.format)
            is LexType.Token -> STRING
            is LexType.Array -> typeOf(target, "", type)
            else -> {
                problems += "$id.$path: refers to $target, which can't be generated as a field type"
                JSON_OBJECT
            }
        }
    }

    private fun format(format: String?): ClassName = format?.let { overrides.formats[it] }?.let(ClassName::bestGuess) ?: STRING

    /** A field's lexicon default as Kotlin, through the field's or its def's constants when one holds it. */
    @Suppress("CyclomaticComplexMethod", "ReturnCount") // A default from the field or its def, through constants when one holds it.
    private fun defaultOf(id: DefId, path: String, lex: LexType): CodeBlock? {
        val target = (lex as? LexType.Ref)?.let { DefId.of(it.ref, id.nsid) }
        val resolved = target?.let { lexicons[it] } ?: lex
        val value: Any? =
            when (resolved) {
                is LexType.Str -> resolved.default
                is LexType.Integer -> resolved.default
                is LexType.Bool -> resolved.default
                else -> null
            }
        if (value == null) {
            problems += "$id.$path: overridden with a default the lexicon doesn't give"
            return null
        }
        if (value !is String) return CodeBlock.of("%L", value)
        val holder =
            overrides.forDef(id)?.fields?.get(path)?.constants?.let { resolve(it, id.nsid) }
                ?: target?.let { t ->
                    (lexicons[t] as? LexType.Str)?.let { resolve(overrides.forDef(t)?.constants ?: pascal(t.defName), t.nsid) }
                }
        val node = holder?.let { nodes[it] as? ConstantsNode }
        val constant = node?.let { constantNames(it.values.toList(), it.names)[value] }
        return if (holder != null && constant != null) CodeBlock.of("%T.%N", holder, constant) else CodeBlock.of("%S", value)
    }

    private fun serialName(name: String) = AnnotationSpec.builder(SERIAL_NAME).addMember("%S", name).build()

    private fun serializerName(name: ClassName): ClassName = ClassName(name.packageName, name.simpleNames.joinToString("") + "Serializer")

    private fun top(name: ClassName): ClassName = generateSequence(name) { it.enclosingClassName() }.last()

    private fun kdoc(head: String?, description: String?): String? =
        listOfNotNull(head, sanitize(description)).takeIf { it.isNotEmpty() }?.joinToString(": ")

    private fun sanitize(text: String?): String? = text?.replace("*/", "*&#47;")?.trim()?.takeIf { it.isNotEmpty() }

    companion object {
        private const val TYPE_FIELD = "\$type"
        private const val ORDER_DIGITS = 3
        private val IMMUTABLE = ClassName("androidx.compose.runtime", "Immutable")
        private val SERIALIZABLE = ClassName("kotlinx.serialization", "Serializable")
        private val SERIAL_NAME = ClassName("kotlinx.serialization", "SerialName")
        private val TRANSIENT = ClassName("kotlinx.serialization", "Transient")
        private val KEEP_GENERATED_SERIALIZER = ClassName("kotlinx.serialization", "KeepGeneratedSerializer")
        private val EXPERIMENTAL_SERIALIZATION = ClassName("kotlinx.serialization", "ExperimentalSerializationApi")
        private val SERIALIZATION_EXCEPTION = ClassName("kotlinx.serialization", "SerializationException")
        private val K_SERIALIZER = ClassName("kotlinx.serialization", "KSerializer")
        private val OPT_IN = ClassName("kotlin", "OptIn")
        private val JSON_OBJECT = ClassName("kotlinx.serialization.json", "JsonObject")
        private val JSON_ELEMENT = ClassName("kotlinx.serialization.json", "JsonElement")
        private val JSON_ENCODER = ClassName("kotlinx.serialization.json", "JsonEncoder")
        private const val LEXICON = "io.github.solcott.activitytracker.lexicon"
        private val OPEN_UNION_SERIALIZER = ClassName(LEXICON, "OpenUnionSerializer")
        private val KEEP_UNKNOWN_FIELDS_SERIALIZER = ClassName(LEXICON, "KeepUnknownFieldsSerializer")
        private val XRPC_QUERY = ClassName(LEXICON, "XrpcQuery")
        private val XRPC_PROCEDURE = ClassName(LEXICON, "XrpcProcedure")
        private val NO_OUTPUT = ClassName(LEXICON, "NoOutput")
        private val NO_PARAMS_TYPE = ClassName(LEXICON, "NoParams")
        private val NO_PARAMS = com.squareup.kotlinpoet.MemberName(LEXICON, "NoParamsSerializer")

        internal fun pascal(name: String): String = words(name).joinToString("") { it.replaceFirstChar(Char::uppercaseChar) }

        internal fun camel(name: String): String = pascal(name).replaceFirstChar(Char::lowercaseChar)

        /** The words of a camelCase, snake_case or kebab-case name, lower-cased. */
        internal fun words(name: String): List<String> =
            name
                .split(Regex("[^A-Za-z0-9]+"))
                .flatMap { part -> part.split(Regex("(?<=[a-z0-9])(?=[A-Z])")) }
                .filter { it.isNotEmpty() }
                .map { it.lowercase() }

        internal fun screaming(words: List<String>): String = words.joinToString("_") { it.uppercase() }

        /**
         * Each value's constant name: its words after any `#`, in capitals, less a first word every value shares (`reasonSpam` → `SPAM`),
         * unless [names] gives it.
         */
        internal fun constantNames(values: List<String>, names: Map<String, String>): Map<String, String> {
            val split = values.associateWith { words(it.substringAfterLast('#')) }
            val shared = split.values.map { it.firstOrNull() }.distinct().singleOrNull()
            val drop = values.size > 1 && shared != null && split.values.all { it.size > 1 }
            return split.mapValues { (value, words) ->
                names[value]
                    ?: screaming(if (drop) words.drop(1) else words).let { if (it.firstOrNull()?.isLetter() == true) it else "V_$it" }
            }
        }
    }
}
