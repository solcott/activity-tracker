package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.AtprotoNsid
import io.github.solcott.activitytracker.lexicon.Did
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** `app.bsky.graph.block`, as the AppView reads it from an athlete's repo. Clients never write it. */
@Serializable
data class BskyBlockRecord(
    val subject: Did,
    val createdAt: Instant,
    @SerialName($$"$type") val type: String = AtprotoNsid.BSKY_GRAPH_BLOCK,
)
