// Generated from lexicons/ by :tools-lexicon (dev/lexicon-mirror). Don't edit: change the lexicon or the overrides.
package com.example.gen

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.OpenUnionSerializer
import kotlin.Int
import kotlin.String
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject

/**
 * A union of `com.example.gen.thing#circle`, `com.example.gen.square`; [Unknown] holds any other member as it came.
 */
@Immutable
@Serializable(with = ShapeSerializer::class)
public sealed interface Shape {
    /**
     * `com.example.gen.thing#circle`
     */
    @Immutable
    @Serializable
    public data class Circle(
        public val radius: Int,
        @SerialName("${'$'}type")
        public val type: String = TYPE,
    ) : Shape {
        public companion object {
            public const val TYPE: String = "com.example.gen.thing#circle"
        }
    }

    /**
     * A member this mirror doesn't know, kept as it came.
     */
    @Immutable
    public data class Unknown(
        public val json: JsonObject,
    ) : Shape
}

internal object ShapeSerializer : OpenUnionSerializer<Shape>("Shape") {
    override fun memberFor(type: String?): KSerializer<out Shape>? = when (type) {
        Shape.Circle.TYPE -> Shape.Circle.serializer()
        Square.TYPE -> Square.serializer()
        else -> null
    }

    override fun unknown(json: JsonObject): Shape = Shape.Unknown(json)

    override fun encode(encoder: JsonEncoder, `value`: Shape) {
        when (value) {
            is Shape.Circle -> encoder.encodeSerializableValue(Shape.Circle.serializer(), value)
            is Square -> encoder.encodeSerializableValue(Square.serializer(), value)
            is Shape.Unknown -> encoder.encodeJsonElement(value.json)
        }
    }
}
