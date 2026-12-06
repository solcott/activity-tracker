// Generated from lexicons/ by :tools-lexicon (dev/lexicon-mirror). Don't edit: change the lexicon or the overrides.
package com.example.gen

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import kotlin.Int
import kotlin.String
import kotlinx.serialization.Serializable

/**
 * `com.example.gen.getThing`: Get a thing.
 */
public object GetThing {
    public const val NSID: String = "com.example.gen.getThing"

    public const val MAX_LIMIT: Int = 100

    public const val THING_NOT_FOUND: String = "ThingNotFound"

    public val method: XrpcQuery<Params, Output> =
            XrpcQuery(NSID, Params.serializer(), Output.serializer())

    @Immutable
    @Serializable
    public data class Params(
        public val uri: AtUri,
        public val limit: Int? = null,
    ) {
        public companion object
    }

    @Immutable
    @Serializable
    public data class Output(
        public val thing: ThingRecord,
    ) {
        public companion object
    }
}
