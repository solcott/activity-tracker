// Generated from lexicons/ by :tools-lexicon (dev/lexicon-mirror). Don't edit: change the lexicon or the overrides.
package com.example.gen

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.XrpcProcedure
import kotlin.Int
import kotlin.String
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * `com.example.gen.putThing`
 */
public object PutThing {
    public const val NSID: String = "com.example.gen.putThing"

    public const val MAX_NAME_GRAPHEMES: Int = 64

    public val method: XrpcProcedure<Input, JsonObject> =
            XrpcProcedure(NSID, Input.serializer(), JsonObject.serializer())

    @Immutable
    @Serializable
    public data class Input(
        public val name: String,
    ) {
        public companion object
    }
}
