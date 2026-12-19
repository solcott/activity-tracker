package io.github.solcott.activitytracker.atproto

import io.github.solcott.activitytracker.lexicon.XrpcQuery
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/* An app's lexicons for the client's tests, made up: :core-atproto knows no app's (dev/module-boundaries). */

/** A space type. */
internal const val TEST_SPACE_TYPE = "com.example.space.athlete"

/** A paged query. */
internal object GetTimeline {
    const val NSID = "com.example.feed.getTimeline"

    val method: XrpcQuery<Params, Output> = XrpcQuery(NSID, Params.serializer(), Output.serializer())

    @Serializable data class Params(val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val feed: List<JsonObject> = emptyList(), val cursor: String? = null)
}

/** A query with a required parameter. */
internal object GetProfile {
    const val NSID = "com.example.actor.getProfile"

    val method: XrpcQuery<Params, JsonObject> = XrpcQuery(NSID, Params.serializer(), JsonObject.serializer())

    @Serializable data class Params(val actor: String)
}
