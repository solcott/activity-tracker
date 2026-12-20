package io.github.solcott.activitytracker.lexicon

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * The JSON configuration for all lexicon data. `encodeDefaults` is required so records always carry their `$type`; `explicitNulls = false`
 * keeps optional fields out of the payload.
 */
val AtJson: Json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
    isLenient = true
}

/**
 * [element] decoded by [deserializer], or null when it doesn't decode: any client can write an athlete's records, so a record read back may
 * not be ours. Only a decoding failure is null; anything else (a cancellation, a bug) still throws.
 */
fun <T> Json.decodeOrNull(deserializer: DeserializationStrategy<T>, element: JsonElement): T? = decodingOrNull {
    decodeFromJsonElement(deserializer, element)
}

/** [value] encoded by [serializer] as the JSON object a record is: throws when it encodes to anything else. */
fun <T> Json.encodeToJsonObject(serializer: SerializationStrategy<T>, value: T): JsonObject =
    encodeToJsonElement(serializer, value).jsonObject

/** [string] decoded by [deserializer], or null when it isn't JSON or doesn't decode (see the [JsonElement] overload). */
fun <T> Json.decodeOrNull(deserializer: DeserializationStrategy<T>, string: String): T? = decodingOrNull {
    decodeFromString(deserializer, string)
}

// SerializationException is an IllegalArgumentException; both are named so a reader sees what a bad record throws: a malformed or
// mistyped value, or a model's own `require` on what it was given.
@Suppress("SwallowedException")
private inline fun <T> decodingOrNull(decode: () -> T): T? =
    try {
        decode()
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

/**
 * [built], a record or object rebuilt rather than copied from what's stored, with every field [stored] holds that [serializer]'s types
 * don't know carried over, in [built]'s nested objects too, so a rebuild drops nothing another version or another app wrote (data/outbox).
 * Lists and unions aren't matched item by item: an item rebuilt from new data has no stored counterpart to take fields from. Fields [built]
 * already holds win. [stored] null, or not decoding as [serializer]'s type, leaves [built] as it is.
 */
fun <T> Json.keepingUnknown(serializer: KSerializer<T>, built: T, stored: JsonObject?): T {
    stored ?: return built
    val merged = keepUnknown(serializer.descriptor, encodeToJsonObject(serializer, built), stored)
    return decodeOrNull(serializer, merged) ?: built
}

/** [keepingUnknown] with [stored] as a decoded value of the same type. */
fun <T> Json.keepingUnknown(serializer: KSerializer<T>, built: T, stored: T?): T =
    keepingUnknown(serializer, built, stored?.let { encodeToJsonObject(serializer, it) })

private fun keepUnknown(descriptor: SerialDescriptor, built: JsonObject, stored: JsonObject): JsonObject {
    val known = (0 until descriptor.elementsCount).associateBy(descriptor::getElementName)
    val nested = built.mapValues { (name, value) ->
        val index = known[name] ?: return@mapValues value
        val element = descriptor.getElementDescriptor(index)
        val there = stored[name]
        if (element.kind == StructureKind.CLASS && value is JsonObject && there is JsonObject) keepUnknown(element, value, there) else value
    }
    return JsonObject(stored.filterKeys { it !in known && it !in built } + nested)
}
