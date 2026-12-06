package io.github.solcott.activitytracker.tools.lexicon

import com.squareup.kotlinpoet.ClassName
import com.squareup.kotlinpoet.CodeBlock
import com.squareup.kotlinpoet.INT
import com.squareup.kotlinpoet.KModifier
import com.squareup.kotlinpoet.LIST
import com.squareup.kotlinpoet.LONG
import com.squareup.kotlinpoet.ParameterizedTypeName.Companion.parameterizedBy
import com.squareup.kotlinpoet.PropertySpec
import com.squareup.kotlinpoet.STRING
import com.squareup.kotlinpoet.TypeSpec
import com.squareup.kotlinpoet.joinToCode

/**
 * A space type's declaration: its NSID, its key and the collections it declares, in the lexicon's order. A space type with no key is added
 * to [problems].
 */
internal fun spaceType(name: ClassName, id: DefId, space: LexType.Space, problems: MutableList<String>): TypeSpec {
    val builder = TypeSpec.objectBuilder(name)
    builder.addKdoc("%L", listOfNotNull("`$id`", sanitize(space.title), sanitize(space.description)).joinToString(": "))
    builder.addProperty(constant("NSID", id.nsid))
    space.key?.let { builder.addProperty(constant("KEY", it)) } ?: run { problems += "$id: a space type with no key" }
    builder.addProperty(
        PropertySpec.builder("collections", LIST.parameterizedBy(STRING))
            .addKdoc("Every record collection the space type declares, in the lexicon's order.")
            .initializer("listOf(%L)", space.collections.map { CodeBlock.of("%S", it) }.joinToCode())
            .build(),
    )
    return builder.build()
}

/** A `const val` holding [value]. */
internal fun constant(name: String, value: String): PropertySpec =
    PropertySpec.builder(name, STRING).addModifiers(KModifier.CONST).initializer("%S", value).build()

/** A `const val` holding [value], an `Int` when it fits. */
internal fun constant(name: String, value: Long): PropertySpec =
    if (value in Int.MIN_VALUE..Int.MAX_VALUE)
        PropertySpec.builder(name, INT).addModifiers(KModifier.CONST).initializer("%L", value).build()
    else PropertySpec.builder(name, LONG).addModifiers(KModifier.CONST).initializer("%LL", value).build()

/** [text] trimmed and safe inside a KDoc comment; null when blank. */
internal fun sanitize(text: String?): String? = text?.replace("*/", "*&#47;")?.trim()?.takeIf { it.isNotEmpty() }
