// Generated from lexicons/ by :tools-lexicon (dev/lexicon-mirror). Don't edit: change the lexicon or the overrides.
package com.example.gen

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.OpenUnionSerializer
import kotlin.String
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject

/**
 * A union of `com.example.gen.square`, closed.
 */
@Immutable
@Serializable(with = PickSerializer::class)
public sealed interface Pick

internal object PickSerializer : OpenUnionSerializer<Pick>("Pick") {
    override fun memberFor(type: String?): KSerializer<out Pick>? = when (type) {
        Square.TYPE -> Square.serializer()
        else -> null
    }

    override fun unknown(json: JsonObject): Pick = throw SerializationException("Pick has no member " + json["${'$'}type"])

    override fun encode(encoder: JsonEncoder, `value`: Pick) {
        when (value) {
            is Square -> encoder.encodeSerializableValue(Square.serializer(), value)
        }
    }
}
