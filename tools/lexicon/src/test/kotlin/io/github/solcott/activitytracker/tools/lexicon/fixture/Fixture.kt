package io.github.solcott.activitytracker.tools.lexicon.fixture

import kotlin.jvm.JvmInline
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// A small mirror of the fixture lexicons in MirrorCheckTest, with one deliberate difference per scenario it checks.

@Serializable @JvmInline value class Did(val value: String)

class XrpcQuery<P, O>(val nsid: String, val params: KSerializer<P>, val output: KSerializer<O>)

class XrpcProcedure<I, O>(val nsid: String, val input: KSerializer<I>, val output: KSerializer<O>)

@Serializable data object NoParams

@Serializable
data class ThingRecord(
    val name: String,
    val owner: Did,
    val note: String? = null,
    val size: Long? = null,
    val shape: Shape? = null,
    @SerialName("\$type") val type: String = "com.example.thing",
)

/** Holds its DID as text and lets its required `label` be null. */
@Serializable data class Tag(val label: String? = null, val owner: String)

/** Writes the wrong `$type`. */
@Serializable data class WrongTypeRecord(val name: String, @SerialName("\$type") val type: String = "com.example.other")

/** Lacks the lexicon's `count`. */
@Serializable data class Counter(val name: String)

@Serializable(with = ShapeSerializer::class)
sealed interface Shape {
    @Serializable data class Circle(val radius: Int, @SerialName("\$type") val type: String = "com.example.thing#circle") : Shape

    data class Unknown(val json: JsonObject) : Shape
}

object ShapeSerializer : KSerializer<Shape> {
    override val descriptor: SerialDescriptor = SerialDescriptor("Shape", JsonObject.serializer().descriptor)

    override fun deserialize(decoder: Decoder): Shape {
        val json = (decoder as JsonDecoder).decodeJsonElement() as JsonObject
        return when ((json["\$type"] as? JsonPrimitive)?.content) {
            "com.example.thing#circle" -> decoder.json.decodeFromJsonElement(Shape.Circle.serializer(), json)
            else -> Shape.Unknown(json)
        }
    }

    override fun serialize(encoder: Encoder, value: Shape) =
        when (value) {
            is Shape.Circle -> encoder.encodeSerializableValue(Shape.Circle.serializer(), value)
            is Shape.Unknown -> (encoder as? JsonEncoder ?: throw SerializationException("JSON only")).encodeJsonElement(value.json)
        }
}

@Serializable data class Paint(val color: String)

/** Read only, like an upstream def whose required field may be null. */
@Serializable data class Shade(val tone: String?)

object Colors {
    const val RED = "red"
    const val GREEN = "green"
}

object Tokens {
    const val FEATURED = "com.example.thing#featured"
}

object GetThing {
    @Serializable data class Params(val name: String)

    @Serializable data class Output(val thing: ThingRecord)

    val method = XrpcQuery("com.example.getThing", Params.serializer(), Output.serializer())
}

object ListThings {
    @Serializable data class Params(val limit: Int? = null)

    @Serializable data class Output(val things: List<ThingRecord>)

    val method = XrpcQuery("com.example.listThings", Params.serializer(), Output.serializer())
}

object PutThing {
    @Serializable data class Input(val name: String)

    @Serializable data class Output(val ok: Boolean)

    val method = XrpcProcedure("com.example.putThings", Input.serializer(), Output.serializer())
}

/** Two methods naming one NSID. */
object TwiceOne {
    val method = XrpcProcedure("com.example.twice", PutThing.Input.serializer(), PutThing.Output.serializer())
}

object TwiceTwo {
    val method = XrpcProcedure("com.example.twice", PutThing.Input.serializer(), PutThing.Output.serializer())
}

/** A query whose params serializer can't describe itself, and whose output lacks the lexicon's `ok`. */
object BrokenParams {
    object Unreadable : KSerializer<Unit> {
        override val descriptor: SerialDescriptor
            get() = error("no descriptor")

        override fun deserialize(decoder: Decoder) = Unit

        override fun serialize(encoder: Encoder, value: Unit) = Unit
    }

    @Serializable data class Output(val name: String)

    val method = XrpcQuery("com.example.brokenParams", Unreadable, Output.serializer())
}

/** A record whose required union is closed: an unknown member doesn't decode. */
@Serializable data class PickedRecord(val pick: Pick, @SerialName("\$type") val type: String = "com.example.picked")

@Serializable(with = PickSerializer::class)
sealed interface Pick {
    @Serializable
    data class Dot(val size: Int, @SerialName("\$type") val type: String = TYPE) : Pick {
        companion object {
            const val TYPE = "com.example.picked#dot"
        }
    }
}

object PickSerializer : KSerializer<Pick> {
    override val descriptor: SerialDescriptor = SerialDescriptor("Pick", JsonObject.serializer().descriptor)

    override fun deserialize(decoder: Decoder): Pick {
        val json = (decoder as JsonDecoder).decodeJsonElement() as JsonObject
        val type = (json["\$type"] as? JsonPrimitive)?.content
        if (type != Pick.Dot.TYPE) throw SerializationException("Pick has no member $type")
        return decoder.json.decodeFromJsonElement(Pick.Dot.serializer(), json)
    }

    override fun serialize(encoder: Encoder, value: Pick) =
        when (value) {
            is Pick.Dot -> encoder.encodeSerializableValue(Pick.Dot.serializer(), value)
        }
}

/** The `com.example.hangar` space type. */
object HangarSpaceType {
    const val NSID = "com.example.hangar"
    const val KEY = "any"
    val collections: List<String> = listOf("com.example.thing", "com.example.tag")
}

/** Reads a missing `items` as none. */
@Serializable data class Bag(val items: List<String> = emptyList())

/** Holds a `null` for a missing sample, which the lexicon can't declare. */
@Serializable data class Samples(val values: List<Int?>)
