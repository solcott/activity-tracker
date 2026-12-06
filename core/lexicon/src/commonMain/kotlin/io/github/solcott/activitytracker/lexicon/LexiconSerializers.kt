package io.github.solcott.activitytracker.lexicon

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/* The serializers the mirror's unions and keep-unknown-fields records share, hand-written and generated alike (dev/lexicon-mirror). */

/**
 * An open lexicon union, picked by `$type`. Each known member is a `@Serializable` class that writes its own `$type`; anything else decodes
 * through [unknown] and re-encodes as the same JSON. JSON only, which is all lexicon data uses (`AtJson`).
 */
internal abstract class OpenUnionSerializer<T : Any>(name: String) : KSerializer<T> {
    override val descriptor: SerialDescriptor = SerialDescriptor(name, JsonObject.serializer().descriptor)

    /** The known member whose `$type` is [type], or null. */
    protected abstract fun memberFor(type: String?): KSerializer<out T>?

    protected abstract fun unknown(json: JsonObject): T

    protected abstract fun encode(encoder: JsonEncoder, value: T)

    override fun deserialize(decoder: Decoder): T {
        val json = decoder as? JsonDecoder ?: throw SerializationException("$descriptor decodes only from JSON")
        val element = json.decodeJsonElement() as? JsonObject ?: throw SerializationException("$descriptor must be an object")
        val type = (element["\$type"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        val member = memberFor(type) ?: return unknown(element)
        return json.json.decodeFromJsonElement(member, element)
    }

    override fun serialize(encoder: Encoder, value: T) =
        encode(encoder as? JsonEncoder ?: throw SerializationException("$descriptor encodes only to JSON"), value)
}

/**
 * A record that keeps the fields its class doesn't declare: decoding puts them in the value ([withUnknown]) and encoding writes them back
 * beside the known ones, which win a clash. [known] is the class's generated serializer.
 */
internal abstract class KeepUnknownFieldsSerializer<T : Any>(private val known: KSerializer<T>) : KSerializer<T> {
    override val descriptor: SerialDescriptor = known.descriptor

    private val names: Set<String> by lazy { (0 until descriptor.elementsCount).mapTo(mutableSetOf()) { descriptor.getElementName(it) } }

    protected abstract fun unknownOf(value: T): JsonObject

    protected abstract fun withUnknown(value: T, unknown: JsonObject): T

    override fun deserialize(decoder: Decoder): T {
        val json = decoder as? JsonDecoder ?: throw SerializationException("$descriptor decodes only from JSON")
        val element = json.decodeJsonElement() as? JsonObject ?: throw SerializationException("$descriptor must be an object")
        val value = json.json.decodeFromJsonElement(known, element)
        val unknown = element.filterKeys { it !in names }
        return if (unknown.isEmpty()) value else withUnknown(value, JsonObject(unknown))
    }

    override fun serialize(encoder: Encoder, value: T) {
        val json = encoder as? JsonEncoder ?: throw SerializationException("$descriptor encodes only to JSON")
        val written = json.json.encodeToJsonElement(known, value).jsonObject
        json.encodeJsonElement(JsonObject(unknownOf(value) + written))
    }
}
